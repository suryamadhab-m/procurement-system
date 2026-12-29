package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.ApprovalDelegation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovalDelegationRepository extends JpaRepository<ApprovalDelegation, Long> {

    List<ApprovalDelegation> findByFromUser_IdOrderByStartDateDesc(Long fromUserId);

    List<ApprovalDelegation> findByToUser_IdOrderByStartDateDesc(Long toUserId);

    List<ApprovalDelegation> findByToUser_IdAndActiveTrue(Long toUserId);

    List<ApprovalDelegation> findByFromUser_IdAndActiveTrue(Long fromUserId);
}
