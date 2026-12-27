
package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.event.PoSentEvent;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class SupplierNotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(SupplierNotificationService.class);

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final MailRouter mailRouter;
    private final String portalUrl;

    public SupplierNotificationService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierUserRepository supplierUserRepository,
            NotificationService notificationService,
            AuditLogService auditLogService,
            MailRouter mailRouter,
            @Value("${app.portal-url:http://localhost:5173}")
            String portalUrl
    ) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.mailRouter = mailRouter;
        this.portalUrl = portalUrl;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handlePoSent(PoSentEvent event) {

        log.info(
                "Processing supplier notification for PO ID: {}",
                event.purchaseOrderId()
        );

        PurchaseOrder po = purchaseOrderRepository
                .findById(event.purchaseOrderId())
                .orElseThrow(() -> new IllegalStateException(
                        "Purchase order not found: "
                                + event.purchaseOrderId()
                ));

        // 1. Notify every supplier portal login.
        var supplierUsers = supplierUserRepository.findBySupplier_Id(
                po.getSupplier().getId()
        );

        supplierUsers.forEach(supplierUser ->
                notificationService.notifyUser(
                        supplierUser.getUserId(),
                        "PO_RECEIVED",
                        "New order " + po.getPoNumber(),
                        "Please accept " + po.getPoNumber()
                                + " by " + po.getExpectedDeliveryDate() + ".",
                        po.getRequisition().getId()
                )
        );

        log.info(
                "Portal notifications created for {} supplier users",
                supplierUsers.size()
        );

        // 2. Email the supplier's registered email address.
        sendSupplierEmail(po);

        log.info(
                "Supplier notification processing completed for PO: {}",
                po.getPoNumber()
        );
    }

    private void sendSupplierEmail(PurchaseOrder po) {

        String supplierEmail = po.getSupplier().getEmail();

        SimpleMailMessage mail = new SimpleMailMessage();

        mail.setTo(supplierEmail);
        mail.setSubject(
                "Purchase order " + po.getPoNumber()
                        + " from Vidzai Digital"
        );
        mail.setText(buildEmailBody(po));

        try {
            mailRouter.send(mail);

            auditLogService.log(
                    "PURCHASE_ORDER",
                    po.getId(),
                    "PO_EMAILED",
                    null,
                    supplierEmail
            );

            log.info(
                    "Purchase order email sent to {}",
                    supplierEmail
            );

        } catch (MailException ex) {

            auditLogService.log(
                    "PURCHASE_ORDER",
                    po.getId(),
                    "EMAIL_FAILED",
                    null,
                    ex.getMessage()
            );

            log.error(
                    "Failed to send PO email to {}: {}",
                    supplierEmail,
                    ex.getMessage()
            );
        }
    }

    private String buildEmailBody(PurchaseOrder po) {

        StringBuilder body = new StringBuilder();

        String contactPerson = po.getSupplier().getContactPerson();

        body.append("Dear ")
                .append(contactPerson != null && !contactPerson.isBlank()
                        ? contactPerson : "Supplier")
                .append(",\n\n");

        body.append(
                "A new purchase order has been issued to your company.\n\n"
        );

        body.append("PURCHASE ORDER DETAILS\n");
        body.append("----------------------\n");

        body.append("PO Number: ")
                .append(po.getPoNumber()).append("\n");

        body.append("Supplier: ")
                .append(po.getSupplier().getLegalName()).append("\n");

        body.append("Order Date: ")
                .append(po.getOrderDate()).append("\n");

        body.append("Expected Delivery: ")
                .append(po.getExpectedDeliveryDate()).append("\n\n");

        body.append("ITEM DETAILS\n");
        body.append("------------\n");

        po.getItems().forEach(item -> {
            body.append(item.getItemName())
                    .append(" x ")
                    .append(item.getQuantity())
                    .append(" ")
                    .append(item.getUnit())
                    .append(" @ ")
                    .append(po.getCurrency())
                    .append(" ")
                    .append(item.getUnitPrice())
                    .append("\n");
        });

        body.append("\n");

        body.append("Subtotal: ")
                .append(po.getCurrency()).append(" ")
                .append(po.getSubTotal()).append("\n");

        body.append("GST: ")
                .append(po.getCurrency()).append(" ")
                .append(po.getTaxAmount()).append("\n");

        body.append("Grand Total: ")
                .append(po.getCurrency()).append(" ")
                .append(po.getGrandTotal()).append("\n");

        body.append("Payment Terms: ")
                .append(po.getPaymentTerms()).append("\n");

        body.append("Expected Delivery: ")
                .append(po.getExpectedDeliveryDate()).append("\n\n");

        body.append("Accept the order in the supplier portal:\n")
                .append(portalUrl)
                .append("/supplier/orders/")
                .append(po.getId())
                .append("\n\n");

        body.append("Regards,\n");
        body.append("Vidzai Digital Procurement");

        return body.toString();
    }
}
