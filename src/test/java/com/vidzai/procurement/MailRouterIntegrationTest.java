package com.vidzai.procurement;

import com.vidzai.procurement.service.MailRouter;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Disabled("Needs Mailpit running")
class MailRouterIntegrationTest {

    @Test
    void shouldSendEmailToMailpit() {

        // Configure Mailpit SMTP connection
        JavaMailSenderImpl mailpitSender = new JavaMailSenderImpl();
        mailpitSender.setHost("localhost");
        mailpitSender.setPort(1025);
        mailpitSender.setProtocol("smtp");

        // Create MailRouter directly without Spring Boot
        MailRouter mailRouter = new MailRouter(
                mailpitSender,
                "procurement@vidzai.demo.local",
                "",
                587,
                "",
                ""
        );

        // Prepare test email
        SimpleMailMessage message = new SimpleMailMessage();

        message.setTo("test@demo.local");
        message.setSubject("Procurement System - SMTP Test");
        message.setText(
                "Congratulations! Your MailRouter successfully sent an email through Mailpit."
        );

        // Send email
        mailRouter.send(message);
    }
}