package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SidebarCountsResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Counts behind the numbers on the menu (sidebar and supplier portal). */
@Service
public class SidebarCountsService {

    /** Which page's badge to clear. */
    public enum Group { REQUISITIONS, PURCHASE_ORDERS }

    // Notification types are like REQUISITION_APPROVED, PO_DISPATCHED, SUPPLIER_PO_ACCEPTED, AUTO_PO_FAILED
    private static final String[] REQUISITION_TYPES = {"REQUISITION_%", "REQUISITION_%", "REQUISITION_%"};
    private static final String[] PURCHASE_ORDER_TYPES = {"PO_%", "SUPPLIER_PO_%", "AUTO_PO_%"};

    private final UserAccessService userAccessService;
    private final ApprovalService approvalService;
    private final NotificationRepository notificationRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;

    public SidebarCountsService(UserAccessService userAccessService,
                                ApprovalService approvalService,
                                NotificationRepository notificationRepository,
                                SupplierUserRepository supplierUserRepository,
                                PurchaseOrderRepository purchaseOrderRepository) {
        this.userAccessService = userAccessService;
        this.approvalService = approvalService;
        this.notificationRepository = notificationRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
    }

    @Transactional(readOnly = true)
    public SidebarCountsResponse counts(Long userId) {
        User user = userAccessService.requireUser(userId);
        boolean supplier = user.hasRole("SUPPLIER");

        long pendingApprovals = supplier ? 0 : approvalService.pendingFor(userId).size();
        long requisitionUpdates = unread(userId, REQUISITION_TYPES);
        long purchaseOrderUpdates = unread(userId, PURCHASE_ORDER_TYPES);
        long newSupplierOrders = supplier
                ? supplierUserRepository.findByUserId(userId)
                        .map(link -> purchaseOrderRepository.countBySupplier_IdAndStatus(
                                link.getSupplier().getId(), PoStatus.SENT))
                        .orElse(0L)
                : 0;

        return new SidebarCountsResponse(
                pendingApprovals, requisitionUpdates, purchaseOrderUpdates, newSupplierOrders);
    }

    /** The user opened the page, so its updates count as seen. Returns the new counts. */
    @Transactional
    public SidebarCountsResponse markSeen(Long userId, Group group) {
        userAccessService.requireUser(userId);
        String[] types = group == Group.REQUISITIONS ? REQUISITION_TYPES : PURCHASE_ORDER_TYPES;
        notificationRepository.markReadByTypes(userId, types[0], types[1], types[2]);
        return counts(userId);
    }

    private long unread(Long userId, String[] types) {
        return notificationRepository.countUnreadByTypes(userId, types[0], types[1], types[2]);
    }
}
