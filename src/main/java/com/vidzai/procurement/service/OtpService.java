package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.OtpCode;
import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.UnauthorizedException;
import com.vidzai.procurement.repository.OtpCodeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * One-time codes for sign-in and password reset (Milestone 4).
 * The code is stored only as a BCrypt hash, works once, expires after a few minutes,
 * and is blocked after too many wrong tries.
 */
@Service
public class OtpService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpCodeRepository otpCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final OtpMailService otpMailService;
    private final AuditLogService auditLogService;
    private final int expiryMinutes;
    private final int maxAttempts;
    private final int resendSeconds;

    public OtpService(OtpCodeRepository otpCodeRepository, PasswordEncoder passwordEncoder,
                      OtpMailService otpMailService, AuditLogService auditLogService,
                      @Value("${app.otp.expiry-minutes}") int expiryMinutes,
                      @Value("${app.otp.max-attempts}") int maxAttempts,
                      @Value("${app.otp.resend-seconds}") int resendSeconds) {
        this.otpCodeRepository = otpCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpMailService = otpMailService;
        this.auditLogService = auditLogService;
        this.expiryMinutes = expiryMinutes;
        this.maxAttempts = maxAttempts;
        this.resendSeconds = resendSeconds;
    }

    public int expirySeconds() {
        return expiryMinutes * 60;
    }

    /** New code for this user and purpose; older open codes stop working. Emails it. */
    @Transactional
    public OtpCode start(User user, OtpPurpose purpose) {
        otpCodeRepository.findByUser_IdAndPurposeAndUsedFalse(user.getId(), purpose)
                .forEach(old -> old.setUsed(true));
        OtpCode otp = new OtpCode();
        otp.setChallengeId(UUID.randomUUID().toString());
        otp.setUser(user);
        otp.setPurpose(purpose);
        String code = issue(otp);
        otpCodeRepository.save(otp);
        send(user, code, purpose);
        auditLogService.log("USER", user.getId(), "OTP_SENT", user.getId(), purpose.name());
        return otp;
    }

    /** A fresh code for the same challenge, at most once every 30 seconds. */
    @Transactional
    public OtpCode resend(String challengeId, OtpPurpose purpose) {
        OtpCode otp = byChallenge(challengeId, purpose);
        if (otp.isUsed()) {
            throw new UnauthorizedException("This code has expired. Sign in again.");
        }
        if (otp.getLastSentAt().plusSeconds(resendSeconds).isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Wait " + resendSeconds + " seconds before asking again");
        }
        String code = issue(otp);
        send(otp.getUser(), code, purpose);
        return otp;
    }

    /** Checks a code. Wrong tries are saved even though a 401 follows. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public User verify(OtpCode otp, String code) {
        if (otp.isUsed() || otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("This code has expired. Ask for a new one.");
        }
        if (otp.getAttempts() >= maxAttempts) {
            throw new UnauthorizedException("Too many wrong codes. Ask for a new one.");
        }
        if (!passwordEncoder.matches(code, otp.getCodeHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            auditLogService.log("USER", otp.getUser().getId(), "OTP_FAILED", null,
                    otp.getPurpose().name());
            int left = maxAttempts - otp.getAttempts();
            throw new UnauthorizedException(left > 0 ? "Wrong code. " + left + " tries left."
                    : "Too many wrong codes. Ask for a new one.");
        }
        otp.setUsed(true);
        return otp.getUser();
    }

    public OtpCode byChallenge(String challengeId, OtpPurpose purpose) {
        return otpCodeRepository.findByChallengeIdAndPurpose(challengeId, purpose)
                .orElseThrow(() -> new UnauthorizedException(
                        "This code has expired. Ask for a new one."));
    }

    public Optional<OtpCode> latestOpen(User user, OtpPurpose purpose) {
        return otpCodeRepository
                .findFirstByUser_IdAndPurposeAndUsedFalseOrderByCreatedAtDesc(user.getId(), purpose);
    }

    /** rahul.sharma@demo.local becomes r***@demo.local */
    public static String mask(String email) {
        return email.charAt(0) + "***" + email.substring(email.indexOf('@'));
    }

    private String issue(OtpCode otp) {
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        otp.setCodeHash(passwordEncoder.encode(code));      // never stored as plain text
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(expiryMinutes));
        otp.setAttempts(0);
        otp.setLastSentAt(LocalDateTime.now());
        return code;
    }

    private void send(User user, String code, OtpPurpose purpose) {
        try {
            otpMailService.send(user, code, purpose, expiryMinutes);
        } catch (MailException ex) {
            throw new BadRequestException("Could not send the code email. Is Mailpit running?");
        }
    }
}