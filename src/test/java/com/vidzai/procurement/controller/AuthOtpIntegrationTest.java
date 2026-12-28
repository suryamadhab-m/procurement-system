
package com.vidzai.procurement.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidzai.procurement.entity.OtpCode;
import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.OtpCodeRepository;
import com.vidzai.procurement.service.OtpMailService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.otp.enabled=true")
@Transactional
class AuthOtpIntegrationTest {

    private static final String EMAIL = "rahul.sharma@demo.local";
    private static final String PASSWORD = "Demo@123";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    OtpCodeRepository otpCodeRepository;

    @MockitoBean
    OtpMailService otpMailService;

    private String startLogin() throws Exception {
        String response = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.otpRequired").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode data = objectMapper.readTree(response).path("data");

        assertTrue(data.hasNonNull("challengeId"));
        assertEquals("r***@demo.local", data.path("maskedEmail").asText());

        JsonNode token = data.path("token");
        assertTrue(token.isMissingNode() || token.isNull() || token.asText().isBlank());

        return data.path("challengeId").asText();
    }

    private String captureCode(OtpPurpose purpose) {
        ArgumentCaptor<String> code =
                ArgumentCaptor.forClass(String.class);

        verify(otpMailService).send(
                any(User.class),
                code.capture(),
                eq(purpose),
                anyInt()
        );

        assertTrue(code.getValue().matches("\\d{6}"));
        return code.getValue();
    }

    private String differentCode(String actualCode) {
        return actualCode.equals("999999") ? "888888" : "999999";
    }

    private String verifyCode(String challengeId, String code)
            throws Exception {

        return mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, code)))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    @Test
    void correctPasswordRequiresOtpAndDoesNotReturnToken() throws Exception {
        startLogin();

        verify(otpMailService).send(
                any(User.class),
                anyString(),
                eq(OtpPurpose.LOGIN),
                anyInt()
        );
    }

    @Test
    void correctOtpReturnsTokenAndAllowsMeEndpoint() throws Exception {
        String challengeId = startLogin();
        String code = captureCode(OtpPurpose.LOGIN);

        String response = verifyCode(challengeId, code);

        JsonNode data = objectMapper.readTree(response).path("data");
        String token = data.path("token").asText();

        assertFalse(token.isBlank());

        mvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Rahul")));
    }

    @Test
    void wrongOtpReturns401AndSavesAttempt() throws Exception {
        String challengeId = startLogin();
        String actualCode = captureCode(OtpPurpose.LOGIN);

        mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, differentCode(actualCode))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Wrong code. 4 tries left."));

        OtpCode otp = otpCodeRepository
                .findByChallengeIdAndPurpose(challengeId, OtpPurpose.LOGIN)
                .orElseThrow();

        assertEquals(1, otp.getAttempts());
    }

    @Test
    void fiveWrongCodesPreventCorrectCodeFromWorking() throws Exception {
        String challengeId = startLogin();
        String actualCode = captureCode(OtpPurpose.LOGIN);
        String wrongCode = differentCode(actualCode);

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/verify-otp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "challengeId": "%s",
                                      "code": "%s"
                                    }
                                    """.formatted(challengeId, wrongCode)))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, actualCode)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("Too many wrong codes")));
    }

    @Test
    void expiredOtpReturns401() throws Exception {
        String challengeId = startLogin();
        String code = captureCode(OtpPurpose.LOGIN);

        OtpCode otp = otpCodeRepository
                .findByChallengeIdAndPurpose(challengeId, OtpPurpose.LOGIN)
                .orElseThrow();

        otp.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        otpCodeRepository.saveAndFlush(otp);

        mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, code)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("expired")));
    }

    @Test
    void otpCannotBeUsedTwice() throws Exception {
        String challengeId = startLogin();
        String code = captureCode(OtpPurpose.LOGIN);

        mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, code)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s",
                                  "code": "%s"
                                }
                                """.formatted(challengeId, code)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resendWithinThirtySecondsReturns400() throws Exception {
        String challengeId = startLogin();

        mvc.perform(post("/api/auth/resend-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "challengeId": "%s"
                                }
                                """.formatted(challengeId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("Wait 30 seconds")));
    }

    @Test
    void forgotPasswordForUnknownEmailReturnsGenericSuccessWithoutSendingMail()
            throws Exception {

        mvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "unknown@demo.local"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message")
                        .value("If the email is registered, a code was sent"));

        verifyNoInteractions(otpMailService);
    }

    @Test
    void resetPasswordWithCorrectOtpChangesPassword() throws Exception {

        mvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s"
                                }
                                """.formatted(EMAIL)))
                .andExpect(status().isOk());

        String code = captureCode(OtpPurpose.RESET);

        mvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "code": "%s",
                                  "newPassword": "NewPass123"
                                }
                                """.formatted(EMAIL, code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password changed"));

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(EMAIL, PASSWORD)))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "NewPass123"
                                }
                                """.formatted(EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.otpRequired").value(true));
    }
}
