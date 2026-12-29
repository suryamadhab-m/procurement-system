package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.CreatePurchaseOrderRequest;
import com.vidzai.procurement.dto.PoItemRequest;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.QuoteSubmit;
import com.vidzai.procurement.dto.RfqCreate;
import com.vidzai.procurement.dto.RfqResponse;
import com.vidzai.procurement.dto.SupplierQuoteResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.QuoteStatus;
import com.vidzai.procurement.entity.RequisitionItem;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Rfq;
import com.vidzai.procurement.entity.RfqQuote;
import com.vidzai.procurement.entity.RfqQuoteLine;
import com.vidzai.procurement.entity.RfqStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.RfqQuoteRepository;
import com.vidzai.procurement.repository.RfqRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Request for quotation. For an approved requisition without a PO (typically when no catalog supplier had
 * the items in stock), Procurement invites 2–5 active suppliers to quote by a due date. Each supplier sees only
 * its own quote (sealed). Procurement compares the quotes side by side and awards one: the PO is created with
 * the quoted prices and sent to that supplier; the others are told they lost.
 */
@Service
public class RfqService {

    static final BigDecimal GST_PERCENT = new BigDecimal("18.00");

    private final RfqRepository rfqRepository;
    private final RfqQuoteRepository quoteRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final PurchaseOrderService purchaseOrderService;
    private final PurchaseOrderLifecycleService lifecycleService;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public RfqService(RfqRepository rfqRepository,
                      RfqQuoteRepository quoteRepository,
                      PurchaseRequisitionRepository requisitionRepository,
                      PurchaseOrderRepository purchaseOrderRepository,
                      SupplierRepository supplierRepository,
                      SupplierUserRepository supplierUserRepository,
                      PurchaseOrderService purchaseOrderService,
                      PurchaseOrderLifecycleService lifecycleService,
                      UserAccessService userAccessService,
                      NotificationService notificationService,
                      AuditLogService auditLogService) {
        this.rfqRepository = rfqRepository;
        this.quoteRepository = quoteRepository;
        this.requisitionRepository = requisitionRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierRepository = supplierRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.purchaseOrderService = purchaseOrderService;
        this.lifecycleService = lifecycleService;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    // ---------- procurement side ----------

    @Transactional
    public RfqResponse create(Long userId, RfqCreate request) {
        User user = userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");
        PurchaseRequisition pr = requisitionRepository.findById(request.requisitionId())
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found"));
        if (pr.getStatus() != RequisitionStatus.APPROVED
                || purchaseOrderRepository.existsByRequisition_IdAndStatusNot(pr.getId(), PoStatus.CANCELLED)) {
            throw new InvalidRequestStateException("Quotations can be requested only for an approved requisition without a PO ("
                    + pr.getPrNumber() + " is " + pr.getStatus() + ")");
        }
        if (rfqRepository.existsByRequisition_IdAndStatus(pr.getId(), RfqStatus.OPEN)) {
            throw new InvalidRequestStateException(pr.getPrNumber() + " already has an open RFQ");
        }
        if (request.dueDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("The last date for quotes cannot be in the past");
        }
        LinkedHashSet<Long> supplierIds = new LinkedHashSet<>(request.supplierIds());
        if (supplierIds.size() < 2) {
            throw new BadRequestException("Invite at least 2 different suppliers");
        }

        Rfq rfq = new Rfq();
        rfq.setRfqNumber(nextNumber());
        rfq.setRequisition(pr);
        rfq.setDueDate(request.dueDate());
        rfq.setNote(blankToNull(request.note()));
        rfq.setCreatedBy(user);
        for (Long supplierId : supplierIds) {
            Supplier supplier = supplierRepository.findById(supplierId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier " + supplierId + " not found"));
            if (supplier.getStatus() != SupplierStatus.ACTIVE) {
                throw new BadRequestException(supplier.getLegalName() + " is not active");
            }
            RfqQuote quote = new RfqQuote();
            quote.setSupplier(supplier);
            rfq.addQuote(quote);
        }
        Rfq saved = rfqRepository.save(rfq);

        auditLogService.log("REQUISITION", pr.getId(), "RFQ_CREATED", userId,
                saved.getRfqNumber() + " sent to " + saved.getQuotes().size() + " suppliers, due " + saved.getDueDate());
        for (RfqQuote quote : saved.getQuotes()) {
            notifySupplier(quote.getSupplier(), "RFQ_INVITED", "Quotation requested: " + saved.getRfqNumber(),
                    "Please quote for \"" + pr.getTitle() + "\" (" + pr.getItems().size() + " item(s)) by "
                            + saved.getDueDate() + ". Open Quotations in your portal.");
        }
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RfqResponse> list(Long userId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "FINANCE", "ADMIN");
        return rfqRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public RfqResponse get(Long userId, Long rfqId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "FINANCE", "ADMIN");
        return toResponse(findRfq(rfqId));
    }

    /** Awards one submitted quote: creates the PO with the quoted prices and sends it to that supplier. */
    @Transactional
    public RfqResponse award(Long userId, Long rfqId, Long quoteId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");
        Rfq rfq = findRfq(rfqId);
        requireOpen(rfq);
        RfqQuote winner = rfq.getQuotes().stream().filter(q -> q.getId().equals(quoteId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found on " + rfq.getRfqNumber()));
        if (winner.getStatus() != QuoteStatus.SUBMITTED) {
            throw new InvalidRequestStateException("Only a submitted quote can be awarded");
        }

        PurchaseRequisition pr = rfq.getRequisition();
        CreatePurchaseOrderRequest request = new CreatePurchaseOrderRequest();
        request.setRequisitionId(pr.getId());
        request.setSupplierId(winner.getSupplier().getId());
        request.setExpectedDeliveryDate(LocalDate.now().plusDays(winner.getDeliveryDays()));
        List<PoItemRequest> items = new ArrayList<>();
        for (RfqQuoteLine line : winner.getLines()) {
            PoItemRequest item = new PoItemRequest();
            item.setRequisitionItemId(line.getRequisitionItem().getId());
            item.setQuantity(line.getRequisitionItem().getQuantity());
            item.setUnitPrice(line.getUnitPrice());
            item.setTaxPercent(GST_PERCENT);
            items.add(item);
        }
        request.setItems(items);

        long submitted = rfq.getQuotes().stream().filter(q -> q.getStatus() == QuoteStatus.SUBMITTED).count();
        PurchaseOrderResponse created = purchaseOrderService.create(request, userId);
        purchaseOrderRepository.findById(created.getId()).ifPresent(po -> po.setSelectionNote(
                "Awarded from " + rfq.getRfqNumber() + " (" + submitted + " quote(s) compared)"));
        lifecycleService.sendPo(created.getId(), userId);

        winner.setStatus(QuoteStatus.AWARDED);
        for (RfqQuote quote : rfq.getQuotes()) {
            if (quote == winner) {
                continue;
            }
            if (quote.getStatus() == QuoteStatus.SUBMITTED || quote.getStatus() == QuoteStatus.INVITED) {
                QuoteStatus before = quote.getStatus();
                quote.setStatus(QuoteStatus.LOST);
                if (before == QuoteStatus.SUBMITTED) {
                    notifySupplier(quote.getSupplier(), "RFQ_LOST", "Not selected: " + rfq.getRfqNumber(),
                            "Thank you for quoting on " + rfq.getRfqNumber() + ". Another quotation was selected this time.");
                }
            }
        }
        rfq.setStatus(RfqStatus.AWARDED);
        rfq.setPurchaseOrder(purchaseOrderRepository.getReferenceById(created.getId()));
        rfq.setAwardedAt(LocalDateTime.now());

        auditLogService.log("REQUISITION", pr.getId(), "RFQ_AWARDED", userId, rfq.getRfqNumber() + " awarded to "
                + winner.getSupplier().getLegalName() + " (Rs " + winner.getTotalAmount() + "), " + created.getPoNumber());
        notifySupplier(winner.getSupplier(), "RFQ_AWARDED", "You won " + rfq.getRfqNumber(),
                "Your quotation was selected. Purchase order " + created.getPoNumber() + " has been sent to you.");
        return toResponse(rfq);
    }

    @Transactional
    public RfqResponse cancel(Long userId, Long rfqId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");
        Rfq rfq = findRfq(rfqId);
        requireOpen(rfq);
        rfq.setStatus(RfqStatus.CANCELLED);
        auditLogService.log("REQUISITION", rfq.getRequisition().getId(), "RFQ_CANCELLED", userId, rfq.getRfqNumber());
        rfq.getQuotes().forEach(quote -> notifySupplier(quote.getSupplier(), "RFQ_CANCELLED",
                rfq.getRfqNumber() + " cancelled", "The company cancelled quotation request " + rfq.getRfqNumber() + "."));
        return toResponse(rfq);
    }

    // ---------- supplier side ----------

    @Transactional(readOnly = true)
    public List<SupplierQuoteResponse> myQuotes(Long userId) {
        Supplier supplier = ownSupplier(userId);
        return quoteRepository.findBySupplier_IdOrderByIdDesc(supplier.getId()).stream()
                .map(this::toSupplierResponse).toList();
    }

    @Transactional
    public SupplierQuoteResponse submit(Long userId, Long quoteId, QuoteSubmit request) {
        RfqQuote quote = ownQuote(userId, quoteId);
        requireCanQuote(quote);

        Map<Long, RequisitionItem> items = new HashMap<>();
        quote.getRfq().getRequisition().getItems().forEach(item -> items.put(item.getId(), item));
        Map<Long, BigDecimal> prices = new HashMap<>();
        for (QuoteSubmit.Line line : request.lines()) {
            if (!items.containsKey(line.requisitionItemId())) {
                throw new BadRequestException("Item " + line.requisitionItemId() + " is not on this RFQ");
            }
            prices.put(line.requisitionItemId(), line.unitPrice());
        }
        if (!prices.keySet().containsAll(items.keySet())) {
            throw new BadRequestException("Enter a price for every item");
        }

        // Update the existing price lines in place (a revised quote), add the missing ones
        Map<Long, RfqQuoteLine> existing = new HashMap<>();
        quote.getLines().forEach(line -> existing.put(line.getRequisitionItem().getId(), line));
        BigDecimal net = BigDecimal.ZERO;
        for (RequisitionItem item : quote.getRfq().getRequisition().getItems()) {
            RfqQuoteLine line = existing.get(item.getId());
            if (line == null) {
                line = new RfqQuoteLine();
                line.setQuote(quote);
                line.setRequisitionItem(item);
                quote.getLines().add(line);
            }
            line.setUnitPrice(prices.get(item.getId()).setScale(2, RoundingMode.HALF_UP));
            net = net.add(line.getUnitPrice().multiply(item.getQuantity()));
        }
        BigDecimal total = net.add(net.multiply(GST_PERCENT).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP))
                .setScale(2, RoundingMode.HALF_UP);
        boolean revised = quote.getStatus() == QuoteStatus.SUBMITTED;
        quote.setTotalAmount(total);
        quote.setDeliveryDays(request.deliveryDays());
        quote.setNote(blankToNull(request.note()));
        quote.setStatus(QuoteStatus.SUBMITTED);
        quote.setSubmittedAt(LocalDateTime.now());

        Rfq rfq = quote.getRfq();
        auditLogService.log("REQUISITION", rfq.getRequisition().getId(), revised ? "RFQ_QUOTE_REVISED" : "RFQ_QUOTE_SUBMITTED",
                userId, rfq.getRfqNumber() + ": " + quote.getSupplier().getLegalName() + " Rs " + total
                        + ", " + quote.getDeliveryDays() + " days");
        notificationService.notifyRole("PROCUREMENT_OFFICER", "RFQ_QUOTE_RECEIVED",
                (revised ? "Revised quote on " : "Quote received on ") + rfq.getRfqNumber(),
                quote.getSupplier().getLegalName() + " quoted Rs " + total + " incl. GST, delivery in "
                        + quote.getDeliveryDays() + " days.", rfq.getRequisition().getId());
        return toSupplierResponse(quote);
    }

    @Transactional
    public SupplierQuoteResponse decline(Long userId, Long quoteId, String note) {
        RfqQuote quote = ownQuote(userId, quoteId);
        requireCanQuote(quote);
        quote.setStatus(QuoteStatus.DECLINED);
        quote.setNote(blankToNull(note));
        quote.getLines().clear();
        quote.setTotalAmount(null);
        Rfq rfq = quote.getRfq();
        auditLogService.log("REQUISITION", rfq.getRequisition().getId(), "RFQ_DECLINED", userId,
                rfq.getRfqNumber() + ": " + quote.getSupplier().getLegalName());
        notificationService.notifyRole("PROCUREMENT_OFFICER", "RFQ_QUOTE_DECLINED", "Declined: " + rfq.getRfqNumber(),
                quote.getSupplier().getLegalName() + " will not quote" + (quote.getNote() != null ? ": " + quote.getNote() : "."),
                rfq.getRequisition().getId());
        return toSupplierResponse(quote);
    }

    /** Menu badge: supplier → requests not answered yet; Procurement/Admin → open RFQs that have quotes to compare. */
    @Transactional(readOnly = true)
    public long badgeFor(User user) {
        if (user.hasRole("SUPPLIER")) {
            return supplierUserRepository.findByUserId(user.getId())
                    .map(link -> quoteRepository.countBySupplier_IdAndStatus(link.getSupplier().getId(), QuoteStatus.INVITED))
                    .orElse(0L);
        }
        if (user.hasRole("PROCUREMENT_OFFICER") || user.hasRole("ADMIN")) {
            return rfqRepository.findAllByOrderByCreatedAtDesc().stream()
                    .filter(rfq -> rfq.getStatus() == RfqStatus.OPEN)
                    .filter(rfq -> rfq.getQuotes().stream().anyMatch(q -> q.getStatus() == QuoteStatus.SUBMITTED))
                    .count();
        }
        return 0;
    }

    // ---------- helpers ----------

    private RfqResponse toResponse(Rfq rfq) {
        PurchaseRequisition pr = rfq.getRequisition();
        List<RfqQuote> submitted = rfq.getQuotes().stream()
                .filter(q -> q.getTotalAmount() != null
                        && (q.getStatus() == QuoteStatus.SUBMITTED || q.getStatus() == QuoteStatus.AWARDED
                        || q.getStatus() == QuoteStatus.LOST))
                .toList();
        BigDecimal lowest = submitted.stream().map(RfqQuote::getTotalAmount).min(Comparator.naturalOrder()).orElse(null);
        Integer fastest = submitted.stream().map(RfqQuote::getDeliveryDays).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);

        List<RfqResponse.Item> items = pr.getItems().stream()
                .map(i -> new RfqResponse.Item(i.getId(), i.getItemName(), i.getSpecification(), i.getQuantity(), i.getUnit(),
                        i.getEstimatedUnitPrice()))
                .toList();
        List<RfqResponse.Quote> quotes = rfq.getQuotes().stream().map(q -> {
            Map<Long, BigDecimal> prices = new HashMap<>();
            q.getLines().forEach(line -> prices.put(line.getRequisitionItem().getId(), line.getUnitPrice()));
            boolean counted = submitted.contains(q);
            return new RfqResponse.Quote(q.getId(), q.getSupplier().getId(), q.getSupplier().getSupplierCode(),
                    q.getSupplier().getLegalName(), q.getSupplier().getRating(), q.getStatus().name(), q.getDeliveryDays(),
                    q.getNote(), q.getTotalAmount(), q.getSubmittedAt(), prices,
                    counted && lowest != null && q.getTotalAmount().compareTo(lowest) == 0,
                    counted && fastest != null && fastest.equals(q.getDeliveryDays()));
        }).toList();

        return new RfqResponse(rfq.getId(), rfq.getRfqNumber(), pr.getId(), pr.getPrNumber(), pr.getTitle(),
                pr.getDepartment() != null ? pr.getDepartment().getName() : null, rfq.getNote(), rfq.getDueDate(),
                rfq.getStatus().name(), rfq.getCreatedBy().getFullName(), rfq.getCreatedAt(),
                rfq.getPurchaseOrder() != null ? rfq.getPurchaseOrder().getId() : null,
                rfq.getPurchaseOrder() != null ? rfq.getPurchaseOrder().getPoNumber() : null,
                rfq.getQuotes().size(), submitted.size(), items, quotes);
    }

    private SupplierQuoteResponse toSupplierResponse(RfqQuote quote) {
        Rfq rfq = quote.getRfq();
        Map<Long, BigDecimal> prices = new HashMap<>();
        quote.getLines().forEach(line -> prices.put(line.getRequisitionItem().getId(), line.getUnitPrice()));
        List<SupplierQuoteResponse.Item> items = rfq.getRequisition().getItems().stream()
                .map(i -> new SupplierQuoteResponse.Item(i.getId(), i.getItemName(), i.getSpecification(), i.getQuantity(),
                        i.getUnit(), prices.get(i.getId())))
                .toList();
        Long poId = quote.getStatus() == QuoteStatus.AWARDED && rfq.getPurchaseOrder() != null
                ? rfq.getPurchaseOrder().getId() : null;
        return new SupplierQuoteResponse(quote.getId(), rfq.getRfqNumber(), rfq.getRequisition().getTitle(), rfq.getNote(),
                rfq.getDueDate(), rfq.getStatus().name(), quote.getStatus().name(), canQuote(quote),
                quote.getDeliveryDays(), quote.getNote(), quote.getTotalAmount(), quote.getSubmittedAt(), poId, items);
    }

    private boolean canQuote(RfqQuote quote) {
        return quote.getRfq().getStatus() == RfqStatus.OPEN
                && !LocalDate.now().isAfter(quote.getRfq().getDueDate())
                && (quote.getStatus() == QuoteStatus.INVITED || quote.getStatus() == QuoteStatus.SUBMITTED);
    }

    private void requireCanQuote(RfqQuote quote) {
        if (quote.getRfq().getStatus() != RfqStatus.OPEN) {
            throw new InvalidRequestStateException(quote.getRfq().getRfqNumber() + " is " + quote.getRfq().getStatus());
        }
        if (LocalDate.now().isAfter(quote.getRfq().getDueDate())) {
            throw new InvalidRequestStateException("The last date for quotes (" + quote.getRfq().getDueDate() + ") has passed");
        }
        if (quote.getStatus() != QuoteStatus.INVITED && quote.getStatus() != QuoteStatus.SUBMITTED) {
            throw new InvalidRequestStateException("This quotation is " + quote.getStatus());
        }
    }

    private void requireOpen(Rfq rfq) {
        if (rfq.getStatus() != RfqStatus.OPEN) {
            throw new InvalidRequestStateException(rfq.getRfqNumber() + " is already " + rfq.getStatus());
        }
    }

    private Rfq findRfq(Long rfqId) {
        return rfqRepository.findById(rfqId).orElseThrow(() -> new ResourceNotFoundException("RFQ not found"));
    }

    private Supplier ownSupplier(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        return supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"))
                .getSupplier();
    }

    /** A supplier can only open its own quotation (another supplier's gives 404). */
    private RfqQuote ownQuote(Long userId, Long quoteId) {
        Supplier supplier = ownSupplier(userId);
        RfqQuote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quotation not found"));
        if (!quote.getSupplier().getId().equals(supplier.getId())) {
            throw new ResourceNotFoundException("Quotation not found");
        }
        return quote;
    }

    private void notifySupplier(Supplier supplier, String type, String title, String message) {
        supplierUserRepository.findBySupplier_Id(supplier.getId()).forEach(link ->
                notificationService.notifyUser(link.getUserId(), type, title, message, null));
    }

    /** RFQ-2026-00001, RFQ-2026-00002, ... */
    private String nextNumber() {
        String prefix = "RFQ-" + LocalDate.now().getYear() + "-";
        long sequence = rfqRepository.countByRfqNumberStartingWith(prefix) + 1;
        return prefix + String.format(Locale.ROOT, "%05d", sequence);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
