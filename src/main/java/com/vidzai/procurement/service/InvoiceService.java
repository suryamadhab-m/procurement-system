package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.BillableOrderResponse;
import com.vidzai.procurement.dto.InvoiceCreate;
import com.vidzai.procurement.dto.InvoicePaymentRequest;
import com.vidzai.procurement.dto.InvoiceResponse;
import com.vidzai.procurement.entity.Invoice;
import com.vidzai.procurement.entity.InvoiceStatus;
import com.vidzai.procurement.entity.PaymentMethod;
import com.vidzai.procurement.entity.PoItem;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.InvoiceRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Invoices and payments (Milestone 5).
 * Supplier: submits an invoice after goods are delivered. The amount may not be more than the value of the
 *           goods received (received qty × unit price + GST) minus what was already invoiced.
 * Finance:  checks it (three-way match: PO, goods received, invoice), approves or rejects it, then records
 *           the payment (NEFT / RTGS / IMPS / cheque, reference, date). Admin can do the same.
 * Due date = invoice date + the PO's payment terms (NET_30 = 30 days). No real money moves in the app.
 */
@Service
public class InvoiceService {

    /** Orders with goods received, so they can be invoiced. */
    private static final Set<PoStatus> BILLABLE = EnumSet.of(
            PoStatus.PARTIALLY_DELIVERED, PoStatus.DELIVERED, PoStatus.CLOSED);
    private static final Pattern NET_DAYS = Pattern.compile("(\\d+)");
    private static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    private final InvoiceRepository invoiceRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    private final GoodsReturnService goodsReturnService;   // returned goods are not billable

    public InvoiceService(InvoiceRepository invoiceRepository,
                          PurchaseOrderRepository purchaseOrderRepository,
                          SupplierUserRepository supplierUserRepository,
                          UserAccessService userAccessService,
                          NotificationService notificationService,
                          AuditLogService auditLogService,
                          GoodsReturnService goodsReturnService) {
        this.goodsReturnService = goodsReturnService;
        this.invoiceRepository = invoiceRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    // ---------- supplier side ----------

    @Transactional(readOnly = true)
    public List<InvoiceResponse> myInvoices(Long userId) {
        Supplier supplier = ownSupplier(userId);
        return invoiceRepository.findBySupplier_IdOrderByCreatedAtDesc(supplier.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    /** Delivered orders that still have something left to invoice. */
    @Transactional(readOnly = true)
    public List<BillableOrderResponse> billableOrders(Long userId) {
        Supplier supplier = ownSupplier(userId);
        return purchaseOrderRepository.findBySupplier_IdOrderByCreatedAtDesc(supplier.getId()).stream()
                .filter(po -> BILLABLE.contains(po.getStatus()))
                .map(po -> {
                    BigDecimal received = receivedValue(po);
                    BigDecimal invoiced = invoicedSoFar(po.getId());
                    return new BillableOrderResponse(po.getId(), po.getPoNumber(), po.getStatus().name(),
                            po.getGrandTotal(), received, invoiced, received.subtract(invoiced).max(BigDecimal.ZERO));
                })
                .filter(row -> row.remaining().compareTo(TOLERANCE) >= 0)
                .toList();
    }

    @Transactional
    public InvoiceResponse submit(Long userId, InvoiceCreate body) {
        Supplier supplier = ownSupplier(userId);
        PurchaseOrder po = purchaseOrderRepository.findByIdAndSupplier_Id(body.poId(), supplier.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
        if (!BILLABLE.contains(po.getStatus())) {
            throw new InvalidRequestStateException("You can invoice only after goods are delivered (PO is " + po.getStatus() + ")");
        }
        String number = body.invoiceNumber().trim();
        if (invoiceRepository.existsBySupplier_IdAndInvoiceNumberIgnoreCase(supplier.getId(), number)) {
            throw new DuplicateResourceException("You already submitted invoice " + number);
        }
        BigDecimal amount = body.amount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = receivedValue(po).subtract(invoicedSoFar(po.getId()));
        if (amount.compareTo(remaining.add(TOLERANCE)) > 0) {
            throw new BadRequestException("Invoice amount ₹" + amount + " is more than the value of goods received"
                    + " and not yet invoiced (₹" + remaining.max(BigDecimal.ZERO) + ")");
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(number);
        invoice.setPurchaseOrder(po);
        invoice.setSupplier(supplier);
        invoice.setSubmittedBy(userId);
        invoice.setInvoiceDate(body.invoiceDate());
        invoice.setAmount(amount);
        invoice.setDueDate(body.invoiceDate().plusDays(paymentDays(po.getPaymentTerms())));
        Invoice saved = invoiceRepository.save(invoice);

        auditLogService.log("INVOICE", saved.getId(), "SUBMITTED", userId,
                "Invoice " + number + " for " + po.getPoNumber() + ": ₹" + amount);
        notificationService.notifyRole("FINANCE", "INVOICE_SUBMITTED", "New invoice to check",
                supplier.getLegalName() + " submitted invoice " + number + " for " + po.getPoNumber()
                        + " (₹" + amount + "), due " + saved.getDueDate() + ".", null);
        return toResponse(saved);
    }

    // ---------- Finance side ----------

    @Transactional(readOnly = true)
    public List<InvoiceResponse> list(Long userId, String statusText) {
        userAccessService.requireAnyRole(userId, "FINANCE", "ADMIN", "PROCUREMENT_OFFICER");
        List<Invoice> invoices = statusText == null || statusText.isBlank()
                ? invoiceRepository.findAllByOrderByCreatedAtDesc()
                : invoiceRepository.findByStatusOrderByCreatedAtDesc(parseStatus(statusText));
        return invoices.stream().map(this::toResponse).toList();
    }

    @Transactional
    public InvoiceResponse approve(Long userId, Long id, String note) {
        userAccessService.requireAnyRole(userId, "FINANCE", "ADMIN");
        Invoice invoice = find(id);
        requireStatus(invoice, InvoiceStatus.SUBMITTED);

        // Three-way match: this invoice plus earlier approved/paid ones must not exceed the goods received
        PurchaseOrder po = invoice.getPurchaseOrder();
        BigDecimal approvedBefore = invoiceRepository.findByPurchaseOrder_Id(po.getId()).stream()
                .filter(other -> !other.getId().equals(invoice.getId()))
                .filter(other -> other.getStatus() == InvoiceStatus.APPROVED || other.getStatus() == InvoiceStatus.PAID)
                .map(Invoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (approvedBefore.add(invoice.getAmount()).compareTo(receivedValue(po).add(TOLERANCE)) > 0) {
            throw new InvalidRequestStateException("Invoice does not match: approved invoices would exceed the value of goods received for "
                    + po.getPoNumber());
        }

        invoice.setStatus(InvoiceStatus.APPROVED);
        invoice.setReviewedBy(userId);
        invoice.setReviewedAt(LocalDateTime.now());
        invoice.setReviewNote(trimToNull(note));
        auditLogService.log("INVOICE", invoice.getId(), "APPROVED", userId,
                "Matched with " + po.getPoNumber() + " and goods received; approved for payment");
        notifySupplier(invoice, "INVOICE_APPROVED", "Invoice approved",
                "Invoice " + invoice.getInvoiceNumber() + " was approved and will be paid by " + invoice.getDueDate() + ".");
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse reject(Long userId, Long id, String note) {
        userAccessService.requireAnyRole(userId, "FINANCE", "ADMIN");
        if (note == null || note.isBlank()) {
            throw new BadRequestException("Please give a reason for rejecting the invoice");
        }
        Invoice invoice = find(id);
        requireStatus(invoice, InvoiceStatus.SUBMITTED);
        invoice.setStatus(InvoiceStatus.REJECTED);
        invoice.setReviewedBy(userId);
        invoice.setReviewedAt(LocalDateTime.now());
        invoice.setReviewNote(note.trim());
        auditLogService.log("INVOICE", invoice.getId(), "REJECTED", userId, note.trim());
        notifySupplier(invoice, "INVOICE_REJECTED", "Invoice rejected",
                "Invoice " + invoice.getInvoiceNumber() + " was rejected. Reason: " + note.trim());
        return toResponse(invoice);
    }

    @Transactional
    public InvoiceResponse pay(Long userId, Long id, InvoicePaymentRequest body) {
        userAccessService.requireAnyRole(userId, "FINANCE", "ADMIN");
        Invoice invoice = find(id);
        requireStatus(invoice, InvoiceStatus.APPROVED);
        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(body.method().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Payment method must be NEFT, RTGS, IMPS or CHEQUE");
        }

        invoice.setStatus(InvoiceStatus.PAID);
        invoice.setPaymentMethod(method);
        invoice.setPaymentReference(body.reference().trim());
        invoice.setPaidOn(body.paidOn());
        invoice.setPaidBy(userId);
        auditLogService.log("INVOICE", invoice.getId(), "PAID", userId,
                "Paid ₹" + invoice.getAmount() + " by " + method + ", reference " + invoice.getPaymentReference());
        notifySupplier(invoice, "PAYMENT_MADE", "Payment made",
                "₹" + invoice.getAmount() + " for invoice " + invoice.getInvoiceNumber() + " was paid by " + method
                        + " on " + body.paidOn() + " (reference " + invoice.getPaymentReference() + ").");
        return toResponse(invoice);
    }

    /** Menu badge for Finance/Admin: invoices to check or to pay. */
    @Transactional(readOnly = true)
    public long toProcessCount() {
        return invoiceRepository.countByStatusIn(EnumSet.of(InvoiceStatus.SUBMITTED, InvoiceStatus.APPROVED));
    }

    // ---------- helpers ----------

    /**
     * Value of goods received so far, with GST: Σ (received − returned) qty × unit price × (1 + tax %).
     * Returned goods stay out until the return is settled with a replacement; a credit note keeps them out.
     */
    BigDecimal receivedValue(PurchaseOrder po) {
        BigDecimal total = BigDecimal.ZERO;
        for (PoItem item : po.getItems()) {
            BigDecimal received = item.getReceivedQuantity() == null ? BigDecimal.ZERO : item.getReceivedQuantity();
            received = received.subtract(goodsReturnService.heldQuantity(item)).max(BigDecimal.ZERO);
            BigDecimal tax = item.getTaxPercent() == null ? BigDecimal.ZERO : item.getTaxPercent();
            BigDecimal net = received.multiply(item.getUnitPrice());
            total = total.add(net.add(net.multiply(tax).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** Invoiced so far for a PO (rejected invoices don't count). */
    private BigDecimal invoicedSoFar(Long poId) {
        return invoiceRepository.findByPurchaseOrder_Id(poId).stream()
                .filter(invoice -> invoice.getStatus() != InvoiceStatus.REJECTED)
                .map(Invoice::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** NET_30 → 30 days; anything without a number → 30 days. */
    static long paymentDays(String paymentTerms) {
        if (paymentTerms != null) {
            Matcher matcher = NET_DAYS.matcher(paymentTerms);
            if (matcher.find()) {
                return Long.parseLong(matcher.group(1));
            }
        }
        return 30;
    }

    private InvoiceResponse toResponse(Invoice invoice) {
        return InvoiceResponse.from(invoice, receivedValue(invoice.getPurchaseOrder()));
    }

    private Supplier ownSupplier(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        SupplierUser link = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));
        return link.getSupplier();
    }

    private Invoice find(Long id) {
        return invoiceRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
    }

    private void requireStatus(Invoice invoice, InvoiceStatus expected) {
        if (invoice.getStatus() != expected) {
            throw new InvalidRequestStateException("Invoice is " + invoice.getStatus() + ", expected " + expected);
        }
    }

    private void notifySupplier(Invoice invoice, String type, String title, String message) {
        supplierUserRepository.findBySupplier_Id(invoice.getSupplier().getId())
                .forEach(link -> notificationService.notifyUser(link.getUserId(), type, title, message, null));
    }

    private InvoiceStatus parseStatus(String statusText) {
        try {
            return InvoiceStatus.valueOf(statusText.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown invoice status: " + statusText);
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
