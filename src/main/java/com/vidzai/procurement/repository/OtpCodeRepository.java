package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.OtpCode;
import com.vidzai.procurement.entity.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {

    Optional<OtpCode> findByChallengeIdAndPurpose(String challengeId, OtpPurpose purpose);

    List<OtpCode> findByUser_IdAndPurposeAndUsedFalse(Long userId, OtpPurpose purpose);

    Optional<OtpCode> findFirstByUser_IdAndPurposeAndUsedFalseOrderByCreatedAtDesc(Long userId, OtpPurpose purpose);
}