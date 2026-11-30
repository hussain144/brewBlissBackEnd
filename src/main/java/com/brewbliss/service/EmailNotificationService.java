package com.brewbliss.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class EmailNotificationService {
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String smtpHost;
    private final String smtpUsername;

    public EmailNotificationService(ObjectProvider<JavaMailSender> mailSenders,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsername) {
        this.mailSenders = mailSenders;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
    }

    public void sendMagicLink(String address, String link, int expirationMinutes, boolean registration) {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (smtpHost.isBlank() || sender == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email sign-in is not configured. Set SMTP settings first.");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (!smtpUsername.isBlank()) message.setFrom(smtpUsername);
        message.setTo(address);
        message.setSubject(registration ? "Verify your BREW & BLISS email" : "Your BREW & BLISS sign-in link");
        message.setText("Use this link to " + (registration ? "verify your email address" : "sign in")
                + " to BREW & BLISS:\n\n" + link + "\n\nThis link expires in " + expirationMinutes
                + " minutes and can only be used once. If you did not request it, you can ignore this email.");
        try {
            sender.send(message);
        } catch (MailException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Email provider could not deliver the link.");
        }
    }
}
