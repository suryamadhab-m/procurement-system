package com.vidzai.procurement;

import com.vidzai.procurement.dto.ResetPasswordRequest;
import com.vidzai.procurement.entity.OtpCode;
import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.UnauthorizedException;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;
import com.vidzai.procurement.service.AuditLogService;
import com.vidzai.procurement.service.AuthService;
import com.vidzai.procurement.service.OtpService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock AuditLogService auditLogService;
    @Mock OtpService otpService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository, passwordEncoder, jwtService, auditLogService, otpService, false);
    }

    @Test
    void resetPasswordUsesGenericErrorForInvalidCode() {
        User user = new User();
        OtpCode otp = new OtpCode();
        when(userRepository.findByEmail("person@example.com")).thenReturn(Optional.of(user));
        when(otpService.latestOpen(user, OtpPurpose.RESET)).thenReturn(Optional.of(otp));
        when(otpService.verify(otp, "123456"))
                .thenThrow(new UnauthorizedException("Wrong code. 4 tries left."));

        UnauthorizedException error = assertThrows(UnauthorizedException.class,
                () -> authService.resetPassword(
                        new ResetPasswordRequest("person@example.com", "123456", "Newpass123")));

        assertThat(error).hasMessage("Wrong or expired code");
        verify(otpService).verify(otp, "123456");
    }

    @Test
    void resetPasswordUsesSameGenericErrorForUnknownEmail() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        UnauthorizedException error = assertThrows(UnauthorizedException.class,
                () -> authService.resetPassword(
                        new ResetPasswordRequest("missing@example.com", "123456", "Newpass123")));

        assertThat(error).hasMessage("Wrong or expired code");
    }
}
