package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.GoodsReturn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoodsReturnRepository extends JpaRepository<GoodsReturn, Long> {

    List<GoodsReturn> findByPurchaseOrder_IdOrderByCreatedAtDesc(Long poId);

    List<GoodsReturn> findByItem_Id(Long poItemId);

    long countByReturnNumberStartingWith(String prefix);
}
