
package com.vidzai.procurement;

import com.vidzai.procurement.service.MailRouter;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class MailRouterTest {

    private static final String DEMO_FROM =
            "procurement@vidzai.demo.local";

    @Test
    void allEmailsGoToMailpitWhenRealServerIsNotConfigured() {

        JavaMailSender testInbox = mock(JavaMailSender.class);

        MailRouter router = new MailRouter(
                testInbox,
                DEMO_FROM,
                "",
                587,
                "",
                ""
        );

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo("someone@gmail.com");
        mail.setSubject("Test email");

        router.send(mail);

        assertEquals(DEMO_FROM, mail.getFrom());
        verify(testInbox, times(1)).send(mail);
    }

    @Test
    void demoEmailsGoToMailpitWhenRealServerIsConfigured() {

        JavaMailSender testInbox = mock(JavaMailSender.class);

        MailRouter router = new MailRouter(
                testInbox,
                DEMO_FROM,
                "smtp.gmail.com",
                587,
                "test@gmail.com",
                "test-password"
        );

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setTo("rahul.sharma@demo.local");

        router.send(mail);

        assertEquals(DEMO_FROM, mail.getFrom());
        verify(testInbox, times(1)).send(mail);
    }
}
