package com.brewbliss.service;

import com.brewbliss.domain.EmailLinkChallenge;
import com.brewbliss.repository.EmailLinkChallengeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailLinkServiceTest {
    @Mock EmailLinkChallengeRepository challenges;
    @Mock EmailNotificationService notifications;
    EmailLinkService emailLinks;

    @BeforeEach
    void setUp() {
        emailLinks = new EmailLinkService(challenges, notifications, 10, 60, "http://localhost:4200");
    }

    @Test
    void issuesSingleUseLinkAndStoresOnlyItsHash() throws Exception {
        when(challenges.findFirstByIdentifierOrderByCreatedAtDesc("customer@example.com"))
                .thenReturn(Optional.empty());
        ArgumentCaptor<EmailLinkChallenge> challenge = ArgumentCaptor.forClass(EmailLinkChallenge.class);
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);

        emailLinks.issue("customer@example.com", EmailLinkService.Purpose.REGISTRATION);

        verify(challenges).save(challenge.capture());
        verify(notifications).sendMagicLink(eq("customer@example.com"), link.capture(), eq(10), eq(true));
        String token = java.net.URI.create(link.getValue()).getQuery().substring("token=".length());
        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        assertEquals(64, challenge.getValue().getTokenHash().length());
        assertNotEquals(token, challenge.getValue().getTokenHash());
        assertEquals("REGISTRATION", challenge.getValue().getPurpose());
    }

    @Test
    void consumesValidLinkOnce() {
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
        EmailLinkChallenge challenge = new EmailLinkChallenge();
        challenge.setIdentifier("customer@example.com");
        challenge.setPurpose(EmailLinkService.Purpose.LOGIN.name());
        challenge.setTokenHash(EmailLinkService.hashToken(token));
        challenge.setExpiresAt(Instant.now().plusSeconds(120));
        when(challenges.findByTokenHash(challenge.getTokenHash())).thenReturn(Optional.of(challenge));

        EmailLinkChallenge consumed = emailLinks.consume(token);

        assertSame(challenge, consumed);
        verify(challenges).delete(challenge);
    }

    @Test
    void rejectsExpiredLink() {
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[32]);
        EmailLinkChallenge challenge = new EmailLinkChallenge();
        challenge.setTokenHash(EmailLinkService.hashToken(token));
        challenge.setExpiresAt(Instant.now().minusSeconds(1));
        when(challenges.findByTokenHash(challenge.getTokenHash())).thenReturn(Optional.of(challenge));

        assertThrows(ResponseStatusException.class, () -> emailLinks.consume(token));
        verify(challenges, never()).delete(challenge);
    }
}
