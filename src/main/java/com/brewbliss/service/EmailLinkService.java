package com.brewbliss.service;

import com.brewbliss.domain.EmailLinkChallenge;
import com.brewbliss.repository.EmailLinkChallengeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class EmailLinkService {
    public enum Purpose { REGISTRATION, LOGIN }

    private final EmailLinkChallengeRepository challenges;
    private final EmailNotificationService notifications;
    private final SecureRandom random = new SecureRandom();
    private final int expirationMinutes;
    private final int cooldownSeconds;
    private final String frontendBaseUrl;

    public EmailLinkService(EmailLinkChallengeRepository challenges, EmailNotificationService notifications,
            @Value("${app.email-link.expiration-minutes:10}") int expirationMinutes,
            @Value("${app.email-link.cooldown-seconds:60}") int cooldownSeconds,
            @Value("${app.frontend-base-url:http://localhost:4200}") String frontendBaseUrl) {
        this.challenges = challenges;
        this.notifications = notifications;
        this.expirationMinutes = expirationMinutes;
        this.cooldownSeconds = cooldownSeconds;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    @Transactional
    public void issue(String email, Purpose purpose) {
        if (frontendBaseUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Email verification link URL is not configured.");
        }
        Instant now = Instant.now();
        challenges.findFirstByIdentifierOrderByCreatedAtDesc(email).ifPresent(previous -> {
            if (previous.getCreatedAt().plusSeconds(cooldownSeconds).isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Wait before requesting another email link.");
            }
        });
        challenges.deleteByIdentifier(email);

        String token = newToken();
        EmailLinkChallenge challenge = new EmailLinkChallenge();
        challenge.setIdentifier(email);
        challenge.setPurpose(purpose.name());
        challenge.setTokenHash(hashToken(token));
        challenge.setExpiresAt(now.plusSeconds(expirationMinutes * 60L));
        challenges.save(challenge);

        String link = frontendBaseUrl.replaceAll("/+$", "") + "/verify-link?token=" + token;
        notifications.sendMagicLink(email, link, expirationMinutes, purpose == Purpose.REGISTRATION);
    }

    @Transactional
    public EmailLinkChallenge consume(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw invalidLink();
        }
        EmailLinkChallenge challenge = challenges.findByTokenHash(hashToken(token))
                .orElseThrow(this::invalidLink);
        if (challenge.getExpiresAt().isBefore(Instant.now())) {
            throw invalidLink();
        }
        challenges.delete(challenge);
        return challenge;
    }

    static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private ResponseStatusException invalidLink() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "This email link is invalid or expired.");
    }
}
