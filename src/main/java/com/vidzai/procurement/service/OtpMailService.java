
package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.OtpPurpose;
import com.vidzai.procurement.entity.User;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.stereotype.Service;

@Service
public class OtpMailService {

    private final MailRouter mailRouter;

    public OtpMailService(MailRouter mailRouter) {
        this.mailRouter = mailRouter;
    }

    /**
     * Emails a one-time code.
     * A MailException goes back to OtpService.
     */
    public void send(
            User user,
            String code,
            OtpPurpose purpose,
            int minutes
    ) {

        boolean login = purpose == OtpPurpose.LOGIN;

        SimpleMailMessage mail = new SimpleMailMessage();

        mail.setTo(user.getEmail());

        mail.setSubject(
                login
                        ? "Your Vidzai sign-in code: " + code
                        : "Reset your Vidzai password"
        );

        mail.setText(
                "Hello " + user.getFullName() + ",\n\n"
                        + (login
                        ? "Your sign-in code is "
                        : "Your password reset code is ")
                        + code + ".\n"
                        + "It is valid for " + minutes
                        + " minutes and works only once.\n\n"
                        + "If this was not you, ignore this email "
                        + "and tell your administrator.\n\n"
                        + "Vidzai Digital Procurement"
        );

        mailRouter.send(mail);
    }
}
