package com.healthdekho.insurance.customer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final CustomerService customers;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;

    public AuthController(CustomerService customers, AuthenticationManager authenticationManager, JwtEncoder jwtEncoder) {
        this.customers = customers;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody(required = false) LoginRequest credentials, Authentication basicAuthentication) {
        Authentication authentication;
        if (credentials != null) {
            authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    credentials.email(), credentials.password()));
        } else if (basicAuthentication != null
                && basicAuthentication.isAuthenticated()
                && !(basicAuthentication instanceof AnonymousAuthenticationToken)) {
            authentication = basicAuthentication;
        } else {
            throw new BadCredentialsException("Email or password is incorrect");
        }
        Profile profile = profile(authentication);
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(authentication.getName())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .claim("roles", authentication.getAuthorities().stream()
                        .map(authority -> authority.getAuthority())
                        .toList())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, profile.customerId(), profile.email(), profile.fullName(),
                profile.dateOfBirth(), profile.phone(), profile.roles());
    }

    @PostMapping("/signup")
    public ResponseEntity<Profile> signup(@Valid @RequestBody CustomerRegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(profile(customers.register(request)));
    }

    @GetMapping("/me")
    public Profile currentUser(Authentication authentication) {
        return profile(authentication);
    }

    private Profile profile(Authentication authentication) {
        boolean operator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OPERATOR"));
        if (operator) {
            return new Profile(null, authentication.getName(), "Insurance Operator", null, null, Set.of("OPERATOR"));
        }
        Customer customer = customers.requireByEmail(authentication.getName());
        return profile(customer);
    }

    private Profile profile(Customer customer) {
        return new Profile(customer.getId(), customer.getEmail(), customer.getFullName(),
                customer.getDateOfBirth(), customer.getPhone(), Set.of("CUSTOMER"));
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record AuthResponse(String token, Long customerId, String email, String fullName, LocalDate dateOfBirth,
                               String phone, Set<String> roles) {}

    public record Profile(Long customerId, String email, String fullName, LocalDate dateOfBirth,
                          String phone, Set<String> roles) {}
}
