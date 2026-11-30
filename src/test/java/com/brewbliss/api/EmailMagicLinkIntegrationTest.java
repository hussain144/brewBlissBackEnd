package com.brewbliss.api;

import com.brewbliss.repository.UserRepository;
import com.brewbliss.service.EmailNotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailMagicLinkIntegrationTest {
    @Autowired MockMvc mockMvc;
    @Autowired UserRepository users;
    @MockitoBean EmailNotificationService notifications;

    @Test
    void registrationRequiresEmailLinkVerificationBeforePasswordLogin() throws Exception {
        String email = "magic-" + UUID.randomUUID() + "@example.com";
        String password = "StrongTestPassword!123";
        String registration = """
                {"email":"%s","name":"Magic Link Test","mobile":null,"password":"%s"}
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.expiresInMinutes").value(10));

        org.mockito.ArgumentCaptor<String> linkCaptor =
                org.mockito.ArgumentCaptor.forClass(String.class);
        verify(notifications).sendMagicLink(eq(email), linkCaptor.capture(), eq(10), eq(true));
        String token = URI.create(linkCaptor.getValue()).getQuery().substring("token=".length());
        assertFalse(users.findByEmailIgnoreCase(email).orElseThrow().isEnabled());

        String login = """
                {"identifier":"%s","password":"%s"}
                """.formatted(email, password);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/email-link/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_CUSTOMER"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        assertTrue(users.findByEmailIgnoreCase(email).orElseThrow().isEnabled());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ROLE_CUSTOMER"));
    }
}
