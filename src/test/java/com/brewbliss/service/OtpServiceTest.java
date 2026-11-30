package com.brewbliss.service;

import com.brewbliss.domain.OtpChallenge;
import com.brewbliss.repository.OtpChallengeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.time.Instant;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {
    @Mock OtpChallengeRepository challenges;
    @Mock PasswordEncoder encoder;
    @Mock OtpNotificationService notifications;
    OtpService otpService;

    @BeforeEach
    void setUp() {
        otpService = new OtpService(challenges, encoder, notifications, 10, 60, 5);
    }

    @Test
    void issuesEmailOtpAndStoresOnlyItsHash() {
        when(challenges.findFirstByIdentifierOrderByCreatedAtDesc("customer@example.com"))
                .thenReturn(Optional.empty());
        when(encoder.encode(anyString())).thenReturn("hashed-code");
        ArgumentCaptor<OtpChallenge> challenge = ArgumentCaptor.forClass(OtpChallenge.class);
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);

        otpService.issue("customer@example.com", OtpService.Purpose.REGISTRATION, OtpService.Channel.EMAIL);

        verify(challenges).save(challenge.capture());
        verify(notifications).sendEmailOtp(eq("customer@example.com"), code.capture());
        assertTrue(code.getValue().matches("\\d{6}"));
        assertEquals("hashed-code", challenge.getValue().getCodeHash());
        assertNotEquals(code.getValue(), challenge.getValue().getCodeHash());
    }

    @Test
    void issuesWhatsAppOtpForPhoneNumber() {
        when(challenges.findFirstByIdentifierOrderByCreatedAtDesc("+919876543210"))
                .thenReturn(Optional.empty());
        when(encoder.encode(anyString())).thenReturn("hashed-code");

        otpService.issue("+919876543210", OtpService.Purpose.REGISTRATION, OtpService.Channel.WHATSAPP);

        verify(notifications).sendWhatsAppOtp(eq("+919876543210"), matches("\\d{6}"));
    }

    @Test
    void incorrectOtpIncrementsAttemptCount() {
        OtpChallenge challenge = new OtpChallenge();
        challenge.setIdentifier("customer@example.com");
        challenge.setPurpose(OtpService.Purpose.LOGIN.name());
        challenge.setCodeHash("stored-hash");
        challenge.setExpiresAt(Instant.now().plusSeconds(120));
        when(challenges.findFirstByIdentifierAndPurposeOrderByCreatedAtDesc(
                "customer@example.com", "LOGIN")).thenReturn(Optional.of(challenge));
        when(encoder.matches("000000", "stored-hash")).thenReturn(false);

        assertFalse(otpService.verify("customer@example.com", OtpService.Purpose.LOGIN, "000000"));

        assertEquals(1, challenge.getAttempts());
        verify(challenges).save(challenge);
    }

    @Test
    void validOtpConsumesChallenge() {
        OtpChallenge challenge = new OtpChallenge();
        challenge.setIdentifier("customer@example.com");
        challenge.setPurpose(OtpService.Purpose.LOGIN.name());
        challenge.setCodeHash("stored-hash");
        challenge.setExpiresAt(Instant.now().plusSeconds(120));
        when(challenges.findFirstByIdentifierAndPurposeOrderByCreatedAtDesc(
                "customer@example.com", "LOGIN")).thenReturn(Optional.of(challenge));
        when(encoder.matches("123456", "stored-hash")).thenReturn(true);

        assertTrue(otpService.verify("customer@example.com", OtpService.Purpose.LOGIN, "123456"));

        verify(challenges).delete(challenge);
    }
}
