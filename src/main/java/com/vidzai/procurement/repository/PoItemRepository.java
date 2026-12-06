package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PoItem;
import org.springframework.data.jpa.repository.JpaRepository;

/** PO items are normally saved through PurchaseOrder (cascade); this is for direct lookups. */
public interface PoItemRepository extends JpaRepository<PoItem, Long> {
}