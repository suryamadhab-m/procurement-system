package com.vidzai.procurement;

import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.SupplierOrdersService;
import com.vidzai.procurement.service.UserAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierOrdersServiceTest {

    @Mock PurchaseOrderRepository purchaseOrderRepository;
    @Mock SupplierUserRepository supplierUserRepository;
    @Mock UserAccessService userAccessService;
    @Mock PurchaseOrderLifecycleService lifecycleService;
    @InjectMocks SupplierOrdersService supplierOrdersService;

    @Test
    void listsOnlyOrdersForTheSupplierLinkedToTheSignedInUser() {
        Long userId = 12L;
        Long supplierId = 31L;
        Supplier supplier = new Supplier();
        supplier.setId(supplierId);
        SupplierUser supplierUser = new SupplierUser();
        supplierUser.setSupplier(supplier);

        when(supplierUserRepository.findByUserId(userId)).thenReturn(Optional.of(supplierUser));
        when(purchaseOrderRepository.findBySupplier_IdOrderByCreatedAtDesc(supplierId))
                .thenReturn(List.of());

        assertThat(supplierOrdersService.getOrders(userId)).isEmpty();

        verify(userAccessService).requireAnyRole(userId, "SUPPLIER");
        verify(purchaseOrderRepository).findBySupplier_IdOrderByCreatedAtDesc(supplierId);
    }

    @Test
    void rejectsUsersWithoutTheSupplierRoleBeforeLookingUpOrders() {
        Long userId = 12L;
        doThrow(new ForbiddenActionException("Supplier role required"))
                .when(userAccessService).requireAnyRole(userId, "SUPPLIER");

        assertThrows(ForbiddenActionException.class, () -> supplierOrdersService.getOrders(userId));

        verifyNoInteractions(supplierUserRepository, purchaseOrderRepository);
    }

    @Test
    void doesNotRevealAnotherSuppliersOrder() {
        Long userId = 12L;
        Long supplierId = 31L;
        Long orderId = 91L;
        Supplier supplier = new Supplier();
        supplier.setId(supplierId);
        SupplierUser supplierUser = new SupplierUser();
        supplierUser.setSupplier(supplier);
        when(supplierUserRepository.findByUserId(userId)).thenReturn(Optional.of(supplierUser));
        when(purchaseOrderRepository.findByIdAndSupplier_Id(orderId, supplierId))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> supplierOrdersService.getOrder(userId, orderId));

        verifyNoInteractions(lifecycleService);
    }
}
