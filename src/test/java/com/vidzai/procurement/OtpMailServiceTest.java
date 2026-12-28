
package com.vidzai.procurement;

import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;

import com.vidzai.procurement.service.MailRouter;
import com.vidzai.procurement.service.OtpMailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mail.SimpleMailMessage;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpMailServiceTest {

    @Mock
    private MailRouter mailRouter;

    private OtpMailService otpMailService;

    private User user;

    @BeforeEach
    void setUp() {
        otpMailService = new OtpMailService(mailRouter);

        user = new User();
        user.setFullName("Rahul Sharma");
        user.setEmail("rahul.sharma@demo.local");
    }

    @Test
    void sendLoginOtp_shouldSendCorrectEmail() {

        otpMailService.send(user, "482913", OtpPurpose.LOGIN, 5);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailRouter, times(1)).send(captor.capture());

        SimpleMailMessage mail = captor.getValue();

        assertArrayEquals(
                new String[]{"rahul.sharma@demo.local"},
                mail.getTo()
        );

        assertEquals(
                "Your Vidzai sign-in code: 482913",
                mail.getSubject()
        );

        assertTrue(mail.getText().contains("Rahul Sharma"));
        assertTrue(mail.getText().contains("482913"));
        assertTrue(mail.getText().contains("5 minutes"));
        assertTrue(mail.getText().contains("works only once"));
    }

    @Test
    void sendResetOtp_shouldSendCorrectEmail() {

        otpMailService.send(user, "123456", OtpPurpose.RESET, 5);

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailRouter, times(1)).send(captor.capture());

        SimpleMailMessage mail = captor.getValue();

        assertArrayEquals(
                new String[]{"rahul.sharma@demo.local"},
                mail.getTo()
        );

        assertEquals(
                "Reset your Vidzai password",
                mail.getSubject()
        );

        assertTrue(mail.getText().contains("Rahul Sharma"));
        assertTrue(mail.getText().contains("123456"));
        assertTrue(mail.getText().contains("password reset code"));
        assertTrue(mail.getText().contains("5 minutes"));
    }

    @Test
    void send_shouldPropagateMailException() {

        doThrow(new org.springframework.mail.MailSendException(
                "Mail server unavailable"
        )).when(mailRouter).send(any(SimpleMailMessage.class));

        assertThrows(
                org.springframework.mail.MailSendException.class,
                () -> otpMailService.send(
                        user,
                        "482913",
                        OtpPurpose.LOGIN,
                        5
                )
        );

        verify(mailRouter, times(1)).send(any(SimpleMailMessage.class));
    }
}
