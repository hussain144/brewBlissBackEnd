package com.brewbliss.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class OtpNotificationService {
    private final ObjectProvider<JavaMailSender> mailSenders;
    private final String smtpHost;
    private final String smtpUsername;
    private final String twilioAccountSid;
    private final String twilioAuthToken;
    private final String twilioWhatsappFrom;
    private final String twilioWhatsappContentSid;
    private final int expirationMinutes;

    public OtpNotificationService(ObjectProvider<JavaMailSender> mailSenders,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsername,
            @Value("${app.twilio.account-sid:}") String twilioAccountSid,
            @Value("${app.twilio.auth-token:}") String twilioAuthToken,
            @Value("${app.twilio.whatsapp-from:}") String twilioWhatsappFrom,
            @Value("${app.twilio.whatsapp-content-sid:}") String twilioWhatsappContentSid,
            @Value("${app.otp.expiration-minutes:10}") int expirationMinutes) {
        this.mailSenders = mailSenders;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
        this.twilioAccountSid = twilioAccountSid;
        this.twilioAuthToken = twilioAuthToken;
        this.twilioWhatsappFrom = twilioWhatsappFrom;
        this.twilioWhatsappContentSid = twilioWhatsappContentSid;
        this.expirationMinutes = expirationMinutes;
    }

    public void sendEmailOtp(String address, String code) {
        JavaMailSender sender = mailSenders.getIfAvailable();
        if (smtpHost.isBlank() || sender == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email OTP delivery is not configured. Set SMTP settings first.");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (!smtpUsername.isBlank()) message.setFrom(smtpUsername);
        message.setTo(address);
        message.setSubject("Your Brew & Bliss verification code");
        message.setText("Your verification code is " + code + ". It expires in "
                + expirationMinutes + " minutes. Do not share it.");
        try {
            sender.send(message);
        } catch (MailException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Email provider could not deliver the OTP.");
        }
    }

    public void sendWhatsAppOtp(String phoneNumber, String code) {
        if (twilioAccountSid.isBlank() || twilioAuthToken.isBlank()
                || twilioWhatsappFrom.isBlank() || twilioWhatsappContentSid.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "WhatsApp OTP delivery is not configured. Set Twilio WhatsApp sender and template settings.");
        }
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", whatsappAddress(phoneNumber));
        form.add("From", whatsappAddress(twilioWhatsappFrom));
        form.add("ContentSid", twilioWhatsappContentSid);
        form.add("ContentVariables", "{\"1\":\"" + code + "\",\"2\":\"" + expirationMinutes + "\"}");
        try {
            RestClient.create()
                    .post()
                    .uri("https://api.twilio.com/2010-04-01/Accounts/{sid}/Messages.json", twilioAccountSid)
                    .headers(headers -> headers.setBasicAuth(twilioAccountSid, twilioAuthToken))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "WhatsApp provider could not deliver the OTP.");
        }
    }

    private String whatsappAddress(String address) {
        return address.startsWith("whatsapp:") ? address : "whatsapp:" + address;
    }
}
