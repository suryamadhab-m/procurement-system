package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.SupplierOrderResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SupplierOrdersService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;
    private final PurchaseOrderLifecycleService lifecycleService;

    public SupplierOrdersService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierUserRepository supplierUserRepository,
            UserAccessService userAccessService,
            PurchaseOrderLifecycleService lifecycleService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
        this.lifecycleService = lifecycleService;
    }

    @Transactional(readOnly = true)
    public List<SupplierOrderResponse> getOrders(Long userId) {
        SupplierUser supplierUser = supplierUser(userId);

        return purchaseOrderRepository
                .findBySupplier_IdOrderByCreatedAtDesc(supplierUser.getSupplier().getId())
                .stream()
                .map(SupplierOrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SupplierOrderResponse getOrder(Long userId, Long orderId) {
        return SupplierOrderResponse.from(ownOrder(userId, orderId));
    }

    @Transactional
    public SupplierOrderResponse accept(Long userId, Long orderId) {
        ownOrder(userId, orderId);
        lifecycleService.acceptBySupplier(orderId, userId);
        return getOrder(userId, orderId);
    }

    @Transactional
    public SupplierOrderResponse reject(Long userId, Long orderId, String reason) {
        ownOrder(userId, orderId);
        lifecycleService.rejectBySupplier(orderId, userId, reason);
        return getOrder(userId, orderId);
    }

    @Transactional
    public SupplierOrderResponse startProcessing(Long userId, Long orderId) {
        ownOrder(userId, orderId);
        lifecycleService.startProcessing(orderId, userId);
        return getOrder(userId, orderId);
    }

    @Transactional
    public SupplierOrderResponse dispatch(Long userId, Long orderId, String trackingReference) {
        ownOrder(userId, orderId);
        lifecycleService.markDispatched(orderId, userId, trackingReference);
        return getOrder(userId, orderId);
    }

    @Transactional
    public SupplierOrderResponse recordDeliveries(
            Long userId, Long orderId, List<ReceiptLine> lines) {
        PurchaseOrder order = ownOrder(userId, orderId);
        if (order.getStatus() != PoStatus.DISPATCHED
                && order.getStatus() != PoStatus.PARTIALLY_DELIVERED) {
            throw new InvalidRequestStateException(
                    "Deliveries can only be recorded after the order is dispatched");
        }
        lifecycleService.receiveGoods(orderId, userId, lines);
        return getOrder(userId, orderId);
    }

    private SupplierUser supplierUser(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        return supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));
    }

    private PurchaseOrder ownOrder(Long userId, Long orderId) {
        Long supplierId = supplierUser(userId).getSupplier().getId();
        return purchaseOrderRepository.findByIdAndSupplier_Id(orderId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
    }
}
