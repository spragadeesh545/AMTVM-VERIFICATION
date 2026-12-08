package com.amtvm.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Sends password-reset links.
 *
 * <p>If SMTP is configured, a real email is sent. If it is not, the link is
 * written to the backend log and the UI shows the clearly labelled demo link.
 * In both cases the API response itself stays neutral for unknown addresses.</p>
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                        @Value("${app.mail.from:no-reply@amtvm.local}") String fromAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
    }

    public void sendPasswordReset(String to, String fullName, String resetUrl) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.info("SMTP is not configured. Password reset link for {}: {}", to, resetUrl);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(to);
        message.setSubject("AMTVM password reset");
        message.setText("""
                Hello %s,

                A password reset was requested for your AMTVM account.

                Open this link within 30 minutes to set a new password:
                %s

                If you did not request this, you can ignore this email.
                """.formatted(fullName, resetUrl));

        try {
            sender.send(message);
        } catch (MailException ex) {
            // Do not reveal delivery details to the caller. The link is still
            // logged so the administrator can help if SMTP is misconfigured.
            log.error("Could not send password reset email to {}. Reset link: {}", to, resetUrl, ex);
        }
    }
}
