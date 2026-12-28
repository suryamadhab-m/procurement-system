package com.vidzai.procurement;

import com.vidzai.procurement.service.SupplierSelectionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;


import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.SupplierStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.vidzai.procurement.entity.RequisitionItem;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierProduct;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import com.vidzai.procurement.entity.SupplierPerformance;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
class SupplierSelectionServiceTest {

    @Test
    void shouldReturnEmptyWhenNoSuppliersAreAvailable() {

        Category category = new Category();
        category.setId(1L);

        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setCategory(category);

        when(supplierRepository.findByFilters(
                SupplierStatus.ACTIVE,
                1L
        )).thenReturn(List.of());

        var result = supplierSelectionService.select(requisition);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyWhenSupplierDoesNotHaveRequestedItem() {

        Category category = new Category();
        category.setId(1L);

        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setCategory(category);

        RequisitionItem item = new RequisitionItem();
        item.setId(10L);
        item.setItemName("Unknown Item");
        item.setQuantity(new BigDecimal("5"));

        requisition.setItems(List.of(item));

        Supplier supplier = new Supplier();
        supplier.setId(1L);

        when(supplierRepository.findByFilters(
                SupplierStatus.ACTIVE, 1L
        )).thenReturn(List.of(supplier));

        when(supplierProductRepository
                .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(
                        eq(1L), anyString()
                )).thenReturn(Optional.empty());

        var result = supplierSelectionService.select(requisition);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldSelectApexOverZenithForFiveLaptops() {

        Category category = new Category();
        category.setId(1L);

        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setCategory(category);

        RequisitionItem item = new RequisitionItem();
        item.setId(10L);
        item.setItemName("Laptop");
        item.setQuantity(new BigDecimal("5"));

        requisition.setItems(List.of(item));

        Supplier apex = new Supplier();
        apex.setId(1L);
        apex.setRating(new BigDecimal("4.5"));

        Supplier zenith = new Supplier();
        zenith.setId(2L);
        zenith.setRating(new BigDecimal("4.1"));

        SupplierProduct apexProduct = new SupplierProduct();
        apexProduct.setUnitPrice(new BigDecimal("52000"));
        apexProduct.setAvailableQty(new BigDecimal("5"));
        apexProduct.setLeadTimeDays(5);

        SupplierProduct zenithProduct = new SupplierProduct();
        zenithProduct.setUnitPrice(new BigDecimal("48500"));
        zenithProduct.setAvailableQty(new BigDecimal("8"));
        zenithProduct.setLeadTimeDays(7);

        SupplierPerformance apexPerformance = new SupplierPerformance();
        apexPerformance.setOnTimeScore(3);

        SupplierPerformance zenithPerformance = new SupplierPerformance();
        zenithPerformance.setOnTimeScore(3);

        when(supplierRepository.findByFilters(
                SupplierStatus.ACTIVE, 1L
        )).thenReturn(List.of(apex, zenith));

        when(supplierProductRepository
                .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(
                        1L, "Laptop"
                )).thenReturn(Optional.of(apexProduct));

        when(supplierProductRepository
                .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(
                        2L, "Laptop"
                )).thenReturn(Optional.of(zenithProduct));

        when(supplierPerformanceRepository.findBySupplier_Id(1L))
                .thenReturn(List.of(apexPerformance));

        when(supplierPerformanceRepository.findBySupplier_Id(2L))
                .thenReturn(List.of(zenithPerformance));

        var result = supplierSelectionService.select(requisition);

        assertTrue(result.isPresent());

        assertEquals(1L, result.get().winner().supplier().getId());

        assertEquals(86.31, result.get().winner().score(), 0.01);

        assertEquals(2, result.get().compared().size());

        assertEquals(
                new BigDecimal("52000"),
                result.get().unitPrices().get(10L)
        );

        assertEquals(
                83.74,
                result.get().compared().stream()
                        .filter(s -> s.supplier().getId().equals(2L))
                        .findFirst()
                        .orElseThrow()
                        .score(),
                0.01
        );
    }

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private SupplierProductRepository supplierProductRepository;

    @Mock
    private SupplierPerformanceRepository supplierPerformanceRepository;

    @InjectMocks
    private SupplierSelectionService supplierSelectionService;

}