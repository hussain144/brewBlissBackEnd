package com.brewbliss.api;

import com.brewbliss.domain.Enums;
import com.brewbliss.domain.EmailLinkChallenge;
import com.brewbliss.domain.Role;
import com.brewbliss.domain.User;
import com.brewbliss.repository.RoleRepository;
import com.brewbliss.repository.UserRepository;
import com.brewbliss.security.JwtService;
import com.brewbliss.service.EmailLinkService;
import com.brewbliss.service.EmailLinkService.Purpose;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final EmailLinkService emailLinks;
    private final int emailLinkExpirationMinutes;

    public AuthController(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
            JwtService jwt, EmailLinkService emailLinks,
            @Value("${app.email-link.expiration-minutes:10}") int emailLinkExpirationMinutes) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.jwt = jwt;
        this.emailLinks = emailLinks;
        this.emailLinkExpirationMinutes = emailLinkExpirationMinutes;
    }

    public record RegisterRequest(@NotBlank @Email String email, @NotBlank String name,
                                  String mobile, @NotBlank @Size(min = 8) String password) {}
    public record EmailRequest(@NotBlank @Email String email) {}
    public record LinkVerifyRequest(@NotBlank @Size(max = 128) String token) {}
    public record LoginRequest(String identifier, String email, @NotBlank String password) {
        String resolvedIdentifier() {
            if (identifier != null && !identifier.isBlank()) return identifier.trim();
            return email == null ? "" : email.trim();
        }
    }
    public record TokenResponse(String token, String name, String role) {}
    public record LinkSentResponse(String message, int expiresInMinutes) {}

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Transactional
    public LinkSentResponse requestRegistrationLink(@Valid @RequestBody RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String mobile = normalizeMobile(request.mobile());
        Optional<User> existing = users.findByEmailIgnoreCase(email);
        User user = existing.orElseGet(User::new);

        if (existing.isPresent()) {
            if (user.isEnabled() || !hasRole(user, Enums.RoleName.ROLE_CUSTOMER)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered.");
            }
        }

        Role customer = roles.findByName(Enums.RoleName.ROLE_CUSTOMER).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Customer role is not configured."));
        ensureMobileAvailable(mobile, user);
        user.setEmail(email);
        user.setName(request.name().trim());
        user.setMobile(mobile);
        user.setPassword(encoder.encode(request.password()));
        user.setEnabled(false);
        user.setRoles(Set.of(customer));
        users.save(user);

        emailLinks.issue(email, Purpose.REGISTRATION);
        return new LinkSentResponse("We sent a verification link to your email address.",
                emailLinkExpirationMinutes);
    }

    @PostMapping("/auth/login")
    public TokenResponse passwordLogin(@Valid @RequestBody LoginRequest request) {
        String identifier = request.resolvedIdentifier();
        User user = findUser(identifier, false).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));
        if (!encoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }
        requireRole(user, Enums.RoleName.ROLE_CUSTOMER);
        if (!user.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Verify your email using the link sent to your email address.");
        }
        return tokenFor(user, "ROLE_CUSTOMER");
    }

    @PostMapping("/admin/auth/login")
    public TokenResponse adminLogin(@Valid @RequestBody LoginRequest request) {
        String identifier = request.resolvedIdentifier();
        User user = findUser(identifier, true).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));
        if (!encoder.matches(request.password(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }
        requireRole(user, Enums.RoleName.ROLE_ADMIN);
        return tokenFor(user, "ROLE_ADMIN");
    }

    @PostMapping("/auth/login/request-link")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public LinkSentResponse requestLoginLink(@Valid @RequestBody EmailRequest request) {
        String email = normalizeEmail(request.email());
        users.findByEmailIgnoreCase(email)
                .filter(User::isEnabled)
                .filter(user -> hasRole(user, Enums.RoleName.ROLE_CUSTOMER))
                .ifPresent(user -> emailLinks.issue(email, Purpose.LOGIN));
        return new LinkSentResponse("If an account exists for that email, we sent a sign-in link.",
                emailLinkExpirationMinutes);
    }

    @PostMapping("/auth/email-link/verify")
    @Transactional
    public TokenResponse verifyEmailLink(@Valid @RequestBody LinkVerifyRequest request) {
        EmailLinkChallenge challenge = emailLinks.consume(request.token());
        User user = users.findByEmailIgnoreCase(challenge.getIdentifier()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "This email link is invalid or expired."));
        requireRole(user, Enums.RoleName.ROLE_CUSTOMER);

        Purpose purpose = Purpose.valueOf(challenge.getPurpose());
        if (purpose == Purpose.REGISTRATION) {
            user.setEnabled(true);
            users.save(user);
        } else if (!user.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This email link is invalid or expired.");
        }
        return tokenFor(user, "ROLE_CUSTOMER");
    }

    private void ensureMobileAvailable(String mobile, User user) {
        if (mobile == null) return;
        users.findByMobile(mobile).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), user.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mobile number is already registered.");
            }
        });
    }

    private java.util.Optional<User> findUser(String identifier, boolean adminLogin) {
        if (identifier == null || identifier.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email or mobile is required.");
        }
        if (adminLogin || identifier.contains("@")) {
            return users.findByEmailIgnoreCase(normalizeEmail(identifier));
        }
        return users.findByMobile(normalizeMobile(identifier));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeMobile(String mobile) {
        if (mobile == null || mobile.isBlank()) return null;
        String compact = mobile.trim().replaceAll("[\\s()-]", "");
        if (!compact.matches("^\\+?[0-9]{8,15}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter a valid phone number in international format, such as +919876543210.");
        }
        if (compact.startsWith("+")) return compact;
        if (compact.length() == 10) return "+91" + compact;
        if (compact.length() == 12 && compact.startsWith("91")) return "+" + compact;
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Enter a phone number with country code, such as +919876543210.");
    }

    private boolean hasRole(User user, Enums.RoleName expectedRole) {
        return user.getRoles().stream().anyMatch(role -> role.getName() == expectedRole);
    }

    private void requireRole(User user, Enums.RoleName requiredRole) {
        if (!hasRole(user, requiredRole)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account cannot use this login.");
        }
    }

    private TokenResponse tokenFor(User user, String role) {
        return new TokenResponse(jwt.generateToken(user.getId().toString()), user.getName(), role);
    }
}
