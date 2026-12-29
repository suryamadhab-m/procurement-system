package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.PoMessageResponse;
import com.vidzai.procurement.entity.PoMessage;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PoMessageRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Chat on a purchase order between the procurement team (Procurement Officer, Admin) and the supplier.
 * A supplier sees only the chat of its own orders (another supplier's PO gives 404). Opening the chat
 * marks the other side's messages as read; a new message notifies the other side.
 */
@Service
public class PoMessageService {

    private final PoMessageRepository messageRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;

    public PoMessageService(PoMessageRepository messageRepository,
                            PurchaseOrderRepository purchaseOrderRepository,
                            SupplierUserRepository supplierUserRepository,
                            UserAccessService userAccessService,
                            NotificationService notificationService) {
        this.messageRepository = messageRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
    }

    /** All messages of the PO, oldest first. Marks the other side's messages as read. */
    @Transactional
    public List<PoMessageResponse> thread(Long userId, Long poId) {
        User user = userAccessService.requireUser(userId);
        PurchaseOrder po = findForUser(user, poId);
        boolean supplier = user.hasRole("SUPPLIER");
        List<PoMessage> messages = messageRepository.findByPurchaseOrder_IdOrderByCreatedAtAscIdAsc(po.getId());
        for (PoMessage message : messages) {
            if (supplier && !message.isFromSupplier()) {
                message.setReadBySupplier(true);
            } else if (!supplier && message.isFromSupplier()) {
                message.setReadByCompany(true);
            }
        }
        return messages.stream().map(message -> PoMessageResponse.from(message, userId)).toList();
    }

    @Transactional
    public PoMessageResponse send(Long userId, Long poId, String body) {
        User user = userAccessService.requireUser(userId);
        PurchaseOrder po = findForUser(user, poId);
        boolean supplier = user.hasRole("SUPPLIER");

        PoMessage message = new PoMessage();
        message.setPurchaseOrder(po);
        message.setSender(user);
        message.setFromSupplier(supplier);
        message.setBody(body.trim());
        message.setReadBySupplier(supplier);   // the sender's own side has read it
        message.setReadByCompany(!supplier);
        PoMessage saved = messageRepository.save(message);

        String preview = saved.getBody().length() > 120 ? saved.getBody().substring(0, 120) + "…" : saved.getBody();
        if (supplier) {
            notificationService.notifyRoleAboutPo("PROCUREMENT_OFFICER", "PO_MESSAGE",
                    "Message from " + po.getSupplier().getLegalName() + " on " + po.getPoNumber(), preview, po.getId());
        } else {
            supplierUserRepository.findBySupplier_Id(po.getSupplier().getId()).forEach(link ->
                    notificationService.notifyUserAboutPo(link.getUserId(), "PO_MESSAGE",
                            "Message on " + po.getPoNumber(), user.getFullName() + ": " + preview, po.getId()));
        }
        return PoMessageResponse.from(saved, userId);
    }

    /** For menu badges: unread messages for this user's side. */
    @Transactional(readOnly = true)
    public long unreadFor(User user) {
        if (user.hasRole("SUPPLIER")) {
            return supplierUserRepository.findByUserId(user.getId())
                    .map(link -> messageRepository
                            .countByPurchaseOrder_Supplier_IdAndFromSupplierFalseAndReadBySupplierFalse(link.getSupplier().getId()))
                    .orElse(0L);
        }
        if (user.hasRole("PROCUREMENT_OFFICER") || user.hasRole("ADMIN")) {
            return messageRepository.countByFromSupplierTrueAndReadByCompanyFalse();
        }
        return 0;
    }

    private PurchaseOrder findForUser(User user, Long poId) {
        PurchaseOrder po = purchaseOrderRepository.findById(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
        if (user.hasRole("SUPPLIER")) {
            Long ownSupplierId = supplierUserRepository.findByUserId(user.getId())
                    .map(link -> link.getSupplier().getId()).orElse(-1L);
            if (!po.getSupplier().getId().equals(ownSupplierId)) {
                throw new ResourceNotFoundException("Purchase order not found");
            }
            return po;
        }
        if (!user.hasRole("PROCUREMENT_OFFICER") && !user.hasRole("ADMIN")) {
            throw new ForbiddenActionException("Only the procurement team and the supplier can use this chat");
        }
        return po;
    }
}
