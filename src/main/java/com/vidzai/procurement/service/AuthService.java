package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ForgotPasswordRequest;
import com.vidzai.procurement.dto.LoginRequest;
import com.vidzai.procurement.dto.LoginResponse;
import com.vidzai.procurement.dto.ResendOtpRequest;
import com.vidzai.procurement.dto.ResetPasswordRequest;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.dto.VerifyOtpRequest;
import com.vidzai.procurement.entity.OtpCode;
import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.exception.UnauthorizedException;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Sign-in: password, then (when OTP is on) a 6-digit code by email, then a JWT token.
 * Also "forgot password" with an emailed code.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final OtpService otpService;
    private final boolean otpEnabled;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditLogService auditLogService,
                       OtpService otpService,
                       @Value("${app.otp.enabled}") boolean otpEnabled) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.otpService = otpService;
        this.otpEnabled = otpEnabled;
    }

    /**
     * Step 1 of sign-in. Wrong email, wrong password or inactive user: the same 401,
     * so nobody can guess emails. noRollbackFor keeps the LOGIN_FAILED audit row.
     * With OTP on, a code is emailed and the answer says so; with OTP off, the token comes back.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public LoginResponse login(LoginRequest request) {
        String email = normalise(request.getEmail());
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !user.isActive()
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            auditLogService.log("USER", user == null ? 0L : user.getId(), "LOGIN_FAILED", null,
                    "Failed sign-in for " + email);
            throw new UnauthorizedException("Wrong email or password");
        }
        if (!otpEnabled) {
            return session(user);
        }
        OtpCode otp = otpService.start(user, OtpPurpose.LOGIN);
        return LoginResponse.otp(otp.getChallengeId(), OtpService.mask(user.getEmail()),
                otpService.expirySeconds());
    }

    /** Step 2 of sign-in: the emailed code. Wrong tries are counted and saved. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public LoginResponse verifyOtp(VerifyOtpRequest request) {
        OtpCode otp = otpService.byChallenge(request.challengeId(), OtpPurpose.LOGIN);
        User user = otpService.verify(otp, request.code());
        if (!user.isActive()) {
            throw new UnauthorizedException("Wrong email or password");
        }
        return session(user);
    }

    /** A new code for the same sign-in (at most every 30 seconds). */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public LoginResponse resendOtp(ResendOtpRequest request) {
        OtpCode otp = otpService.resend(request.challengeId(), OtpPurpose.LOGIN);
        return LoginResponse.otp(otp.getChallengeId(), OtpService.mask(otp.getUser().getEmail()),
                otpService.expirySeconds());
    }

    /** Same answer whether or not the email exists, so nobody can test which emails are real. */
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(normalise(request.email()))
                .filter(User::isActive)
                .ifPresent(user -> otpService.start(user, OtpPurpose.RESET));
    }

    /** Sets a new password after checking the emailed reset code. */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByEmail(normalise(request.email()))
                .orElseThrow(() -> new UnauthorizedException("Wrong or expired code"));
        OtpCode otp = otpService.latestOpen(user, OtpPurpose.RESET)
                .orElseThrow(() -> new UnauthorizedException("Wrong or expired code"));
        try {
            otpService.verify(otp, request.code());
        } catch (UnauthorizedException ex) {
            throw new UnauthorizedException("Wrong or expired code");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        auditLogService.log("USER", user.getId(), "PASSWORD_RESET", user.getId(), "Reset with OTP");
    }

    /** The signed-in user, for the frontend's header and menus. */
    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return userRepository.findById(userId).map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private LoginResponse session(User user) {
        auditLogService.log("USER", user.getId(), "LOGIN", user.getId(), "Signed in");
        String token = jwtService.generate(user.getId());
        return new LoginResponse(token, jwtService.expiresAt(token), UserResponse.from(user));
    }

    private String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}