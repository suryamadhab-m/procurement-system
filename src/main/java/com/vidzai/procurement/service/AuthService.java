package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.LoginRequest;
import com.vidzai.procurement.dto.LoginResponse;
import com.vidzai.procurement.dto.UserResponse;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.exception.UnauthorizedException;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Sign-in: checks the password and hands out a JWT token. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    /**
     * Wrong email, wrong password or inactive user: the same 401, so nobody can guess emails.
     * noRollbackFor keeps the LOGIN_FAILED audit row even though a 401 follows.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public LoginResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null || !user.isActive()
                || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            auditLogService.log("USER", user == null ? 0L : user.getId(), "LOGIN_FAILED", null,
                    "Failed sign-in for " + email);
            throw new UnauthorizedException("Wrong email or password");
        }
        auditLogService.log("USER", user.getId(), "LOGIN", user.getId(), "Signed in");
        String token = jwtService.generate(user.getId());
        return new LoginResponse(token, jwtService.expiresAt(token), UserResponse.from(user));
    }

    /** The signed-in user, for the frontend's header and menus. */
    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return userRepository.findById(userId).map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}