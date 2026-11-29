package com.brewbliss.api;
import com.brewbliss.domain.Enums;
import com.brewbliss.domain.Role;
import com.brewbliss.domain.User;
import com.brewbliss.repository.RoleRepository;
import com.brewbliss.repository.UserRepository;
import com.brewbliss.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    public AuthController(UserRepository users, RoleRepository roles, PasswordEncoder encoder, JwtService jwt) {
        this.users=users; this.roles=roles; this.encoder=encoder; this.jwt=jwt;
    }
    public record RegisterRequest(@Email @NotBlank String email, @NotBlank String name,
                                  @NotBlank String mobile, @NotBlank String password) {}
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    public record TokenResponse(String token, String name, String role) {}

    @PostMapping("/auth/register")
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        if (users.existsByEmail(request.email())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        Role role = roles.findByName(Enums.RoleName.ROLE_CUSTOMER).orElseThrow();
        User user = new User(); user.setEmail(request.email()); user.setName(request.name());
        user.setMobile(request.mobile()); user.setPassword(encoder.encode(request.password())); user.setRoles(Set.of(role));
        users.save(user);
        return new TokenResponse(jwt.generateToken(user.getEmail()), user.getName(), "ROLE_CUSTOMER");
    }
    @PostMapping({"/auth/login","/admin/auth/login"})
    public TokenResponse login(@Valid @RequestBody LoginRequest request,
                               @RequestHeader(value="X-Admin-Login", required=false) String adminLogin,
                               org.springframework.web.context.request.WebRequest web) {
        boolean admin = web.getDescription(false).contains("/admin/");
        User user = users.findByEmail(request.email()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!encoder.matches(request.password(), user.getPassword()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        boolean isAdmin = user.getRoles().stream().anyMatch(r -> r.getName() == Enums.RoleName.ROLE_ADMIN);
        if (admin && !isAdmin) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
        String role = isAdmin ? "ROLE_ADMIN" : "ROLE_CUSTOMER";
        return new TokenResponse(jwt.generateToken(user.getEmail()), user.getName(), role);
    }
}
