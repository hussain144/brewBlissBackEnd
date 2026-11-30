package com.brewbliss.api;

import com.brewbliss.domain.Enums;
import com.brewbliss.domain.Role;
import com.brewbliss.domain.User;
import com.brewbliss.repository.RoleRepository;
import com.brewbliss.repository.UserRepository;
import com.brewbliss.security.JwtService;
import com.brewbliss.service.OtpService;
import com.brewbliss.service.OtpService.Channel;
import com.brewbliss.service.OtpService.Purpose;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final OtpService otpService;
    private final int otpExpirationMinutes;

    public AuthController(UserRepository users, RoleRepository roles, PasswordEncoder encoder,
            JwtService jwt, OtpService otpService,
            @Value("${app.otp.expiration-minutes:10}") int otpExpirationMinutes) {
        this.users = users;
        this.roles = roles;
        this.encoder = encoder;
        this.jwt = jwt;
        this.otpService = otpService;
        this.otpExpirationMinutes = otpExpirationMinutes;
    }

    public record RegisterRequest(@Email String email, @NotBlank String name,
                                  String mobile, @NotBlank @Size(min = 8) String password) {}
    public record RegisterOtpRequest(@Email String email, @NotBlank String name,
                                     String mobile, @NotBlank @Size(min = 8) String password,
                                     @NotBlank @Size(min = 6, max = 6) String otp) {}
    public record LoginRequest(String identifier, String email, @NotBlank String password) {
        String resolvedIdentifier() {
            if (identifier != null && !identifier.isBlank()) return identifier.trim();
            return email == null ? "" : email.trim();
        }
    }
    public record OtpRequest(@NotBlank String identifier) {}
    public record OtpVerifyRequest(@NotBlank String identifier,
                                   @NotBlank @Size(min = 6, max = 6) String otp) {}
    public record TokenResponse(String token, String name, String role) {}
    public record OtpSentResponse(String message, String channel, int expiresInMinutes) {}

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OtpSentResponse requestRegistrationOtp(@Valid @RequestBody RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String mobile = normalizeMobile(request.mobile());
        String identifier = registrationIdentifier(email, mobile);
        ensureNewCustomer(email, mobile);
        Channel channel = email != null ? Channel.EMAIL : Channel.WHATSAPP;
        otpService.issue(identifier, Purpose.REGISTRATION, channel);
        return new OtpSentResponse("Verification code sent to your registered contact.",
                channel.name(), otpExpirationMinutes);
    }

    @PostMapping("/auth/register/verify-otp")
    public TokenResponse verifyRegistrationOtp(@Valid @RequestBody RegisterOtpRequest request) {
        String email = normalizeEmail(request.email());
        String mobile = normalizeMobile(request.mobile());
        String identifier = registrationIdentifier(email, mobile);
        if (!otpService.verify(identifier, Purpose.REGISTRATION, request.otp())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired verification code.");
        }
        ensureNewCustomer(email, mobile);
        Role role = roles.findByName(Enums.RoleName.ROLE_CUSTOMER).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Customer role is not configured."));
        User user = new User();
        user.setEmail(email);
        user.setName(request.name().trim());
        user.setMobile(mobile);
        user.setPassword(encoder.encode(request.password()));
        user.setRoles(Set.of(role));
        users.save(user);
        return tokenFor(user, "ROLE_CUSTOMER");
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

    @PostMapping("/auth/login/request-otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OtpSentResponse requestLoginOtp(@Valid @RequestBody OtpRequest request) {
        String identifier = normalizeIdentifier(request.identifier());
        User user = findUser(identifier, false).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No customer account matches that identifier."));
        requireRole(user, Enums.RoleName.ROLE_CUSTOMER);
        Channel channel = identifier.contains("@") ? Channel.EMAIL : Channel.WHATSAPP;
        otpService.issue(identifier, Purpose.LOGIN, channel);
        return new OtpSentResponse("Verification code sent to your registered contact.",
                channel.name(), otpExpirationMinutes);
    }

    @PostMapping("/auth/login/verify-otp")
    public TokenResponse verifyLoginOtp(@Valid @RequestBody OtpVerifyRequest request) {
        String identifier = normalizeIdentifier(request.identifier());
        User user = findUser(identifier, false).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired verification code."));
        requireRole(user, Enums.RoleName.ROLE_CUSTOMER);
        if (!otpService.verify(identifier, Purpose.LOGIN, request.otp())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired verification code.");
        }
        return tokenFor(user, "ROLE_CUSTOMER");
    }

    private void ensureNewCustomer(String email, String mobile) {
        if (email == null && mobile == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an email address or mobile number.");
        }
        if (email != null && users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered.");
        }
        if (mobile != null && users.existsByMobile(mobile)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Mobile number is already registered.");
        }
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

    private String normalizeIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email or mobile is required.");
        }
        return identifier.contains("@") ? normalizeEmail(identifier) : normalizeMobile(identifier);
    }

    private String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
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

    private String registrationIdentifier(String email, String mobile) {
        if (email != null) return email;
        if (mobile != null) return mobile;
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an email address or mobile number.");
    }

    private void requireRole(User user, Enums.RoleName requiredRole) {
        boolean hasRole = user.getRoles().stream().anyMatch(role -> role.getName() == requiredRole);
        if (!hasRole) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account cannot use this login.");
    }

    private TokenResponse tokenFor(User user, String role) {
        return new TokenResponse(jwt.generateToken(user.getId().toString()), user.getName(), role);
    }
}
