//package com.vidzai.procurement.repository;
//
//import com.vidzai.procurement.entity.PoStatusHistory;
//import org.springframework.data.jpa.repository.JpaRepository;
//
//import java.util.List;
//
//public interface PoStatusHistoryRepository extends JpaRepository<PoStatusHistory, Long> {
//
//    /** The PO timeline, oldest change first. */
//    List<PoStatusHistory> findByPurchaseOrder_IdOrderByIdAsc(Long purchaseOrderId);
//}
package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PoStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PoStatusHistoryRepository
        extends JpaRepository<PoStatusHistory, Long> {

    List<PoStatusHistory> findByPurchaseOrder_IdOrderByChangedAtAsc(
            Long purchaseOrderId);
}