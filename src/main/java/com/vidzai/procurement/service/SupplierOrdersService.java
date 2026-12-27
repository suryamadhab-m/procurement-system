package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SupplierOrderResponse;
import com.vidzai.procurement.entity.SupplierUser;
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

    public SupplierOrdersService(
            PurchaseOrderRepository purchaseOrderRepository,
            SupplierUserRepository supplierUserRepository,
            UserAccessService userAccessService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
    }

    @Transactional(readOnly = true)
    public List<SupplierOrderResponse> getOrders(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        SupplierUser supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));

        return purchaseOrderRepository
                .findBySupplier_IdOrderByCreatedAtDesc(supplierUser.getSupplier().getId())
                .stream()
                .map(SupplierOrderResponse::from)
                .toList();
    }
}
