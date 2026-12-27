
package com.vidzai.procurement.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Properties;

@Service
public class MailRouter {

    private final JavaMailSender mailpitSender;
    private final JavaMailSender realMailSender;
    private final String demoFrom;

    public MailRouter(
            JavaMailSender mailpitSender,

            @Value("${app.mail.from:procurement@vidzai.demo.local}")
            String demoFrom,

            @Value("${app.mail.real.host:}")
            String realHost,

            @Value("${app.mail.real.port:587}")
            int realPort,

            @Value("${app.mail.real.username:}")
            String realUsername,

            @Value("${app.mail.real.password:}")
            String realPassword
    ) {
        this.mailpitSender = mailpitSender;
        this.demoFrom = demoFrom;

        // Configure real SMTP only when all credentials are available.
        if (realHost != null && !realHost.isBlank()
                && realUsername != null && !realUsername.isBlank()
                && realPassword != null && !realPassword.isBlank()) {

            JavaMailSenderImpl sender = new JavaMailSenderImpl();

            sender.setHost(realHost);
            sender.setPort(realPort);
            sender.setUsername(realUsername);
            sender.setPassword(realPassword);
            sender.setProtocol("smtp");

            Properties properties = sender.getJavaMailProperties();

            properties.put("mail.smtp.auth", "true");
            properties.put("mail.smtp.starttls.enable", "true");
            properties.put("mail.smtp.connectiontimeout", "5000");
            properties.put("mail.smtp.timeout", "5000");
            properties.put("mail.smtp.writetimeout", "5000");

            this.realMailSender = sender;

        } else {
            this.realMailSender = null;
        }
    }

    /**
     * Routes emails to Mailpit or real SMTP.
     *
     * Demo addresses always go to Mailpit.
     * Real addresses go to real SMTP only when configured.
     * Otherwise, all emails go to Mailpit.
     */
    public void send(SimpleMailMessage message) {

        if (message == null) {
            throw new IllegalArgumentException(
                    "Email message cannot be null"
            );
        }

        String[] recipients = message.getTo();

        if (recipients == null || recipients.length == 0) {
            throw new IllegalArgumentException(
                    "Email must have at least one recipient"
            );
        }

        boolean demoRecipient = false;

        for (String recipient : recipients) {

            if (recipient == null || recipient.isBlank()) {
                continue;
            }

            String normalized = recipient
                    .trim()
                    .toLowerCase(Locale.ROOT);

            if (normalized.endsWith("@demo.local")
                    || normalized.endsWith(".demo.local")) {

                demoRecipient = true;
                break;
            }
        }

        // Demo emails must always go through Mailpit.
        if (demoRecipient || realMailSender == null) {

            message.setFrom(demoFrom);
            mailpitSender.send(message);

            return;
        }

        // Send non-demo emails through real SMTP.
        if (message.getFrom() == null || message.getFrom().isBlank()) {

            JavaMailSenderImpl sender =
                    (JavaMailSenderImpl) realMailSender;

            message.setFrom(sender.getUsername());
        }

        realMailSender.send(message);
    }
}
