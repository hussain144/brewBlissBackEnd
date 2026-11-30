package com.brewbliss.service;

import com.brewbliss.domain.OtpChallenge;
import com.brewbliss.repository.OtpChallengeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.security.SecureRandom;
import java.time.Instant;

@Service
public class OtpService {
    public enum Purpose { REGISTRATION, LOGIN }
    public enum Channel { EMAIL, WHATSAPP }

    private final OtpChallengeRepository challenges;
    private final PasswordEncoder encoder;
    private final OtpNotificationService notifications;
    private final SecureRandom random = new SecureRandom();
    private final int expirationMinutes;
    private final int cooldownSeconds;
    private final int maxAttempts;

    public OtpService(OtpChallengeRepository challenges, PasswordEncoder encoder,
            OtpNotificationService notifications,
            @Value("${app.otp.expiration-minutes:10}") int expirationMinutes,
            @Value("${app.otp.cooldown-seconds:60}") int cooldownSeconds,
            @Value("${app.otp.max-attempts:5}") int maxAttempts) {
        this.challenges = challenges;
        this.encoder = encoder;
        this.notifications = notifications;
        this.expirationMinutes = expirationMinutes;
        this.cooldownSeconds = cooldownSeconds;
        this.maxAttempts = maxAttempts;
    }

    @Transactional
    public void issue(String identifier, Purpose purpose, Channel channel) {
        Instant now = Instant.now();
        challenges.findFirstByIdentifierOrderByCreatedAtDesc(identifier).ifPresent(previous -> {
            if (previous.getCreatedAt().plusSeconds(cooldownSeconds).isAfter(now)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Wait before requesting another verification code.");
            }
        });
        challenges.deleteByIdentifier(identifier);

        String code = String.format("%06d", random.nextInt(1_000_000));
        OtpChallenge challenge = new OtpChallenge();
        challenge.setIdentifier(identifier);
        challenge.setPurpose(purpose.name());
        challenge.setCodeHash(encoder.encode(code));
        challenge.setExpiresAt(now.plusSeconds(expirationMinutes * 60L));
        challenges.save(challenge);

        if (channel == Channel.EMAIL) notifications.sendEmailOtp(identifier, code);
        else notifications.sendWhatsAppOtp(identifier, code);
    }

    @Transactional
    public boolean verify(String identifier, Purpose purpose, String code) {
        OtpChallenge challenge = challenges
                .findFirstByIdentifierAndPurposeOrderByCreatedAtDesc(identifier, purpose.name())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Request a verification code first."));
        Instant now = Instant.now();
        if (challenge.getExpiresAt().isBefore(now)) {
            challenges.delete(challenge);
            return false;
        }
        if (challenge.getAttempts() >= maxAttempts) {
            challenges.delete(challenge);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many incorrect codes. Request a new code.");
        }
        challenge.setAttempts(challenge.getAttempts() + 1);
        if (!encoder.matches(code, challenge.getCodeHash())) {
            challenges.save(challenge);
            return false;
        }
        challenges.delete(challenge);
        return true;
    }
}
