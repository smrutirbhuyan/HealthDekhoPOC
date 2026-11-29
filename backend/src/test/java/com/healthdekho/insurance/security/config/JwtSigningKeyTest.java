package com.healthdekho.insurance.security.config;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtSigningKeyTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void rejectsSigningSecretsShorterThan32Bytes() {
        assertThrows(IllegalStateException.class, () -> securityConfig.jwtSigningKey("too-short"));
    }

    @Test
    void rejectsExamplePlaceholderEvenWhenItIsLongEnough() {
        assertThrows(IllegalStateException.class,
                () -> securityConfig.jwtSigningKey("replace-with-at-least-32-random-characters"));
    }

    @Test
    void acceptsSigningSecretsAtLeast32BytesLong() {
        assertNotNull(securityConfig.jwtSigningKey("test-only-secret-with-at-least-32-bytes"));
    }

    @Test
    void ignoresMissingOrMalformedRoleClaimsWithoutThrowing() {
        Jwt missingRoles = Jwt.withTokenValue("token").header("alg", "HS256").subject("user@example.com").build();
        Jwt malformedRoles = Jwt.withTokenValue("token").header("alg", "HS256")
                .subject("user@example.com").claim("roles", "ROLE_CUSTOMER").build();

        assertTrue(securityConfig.jwtAuthenticationConverter().convert(missingRoles).getAuthorities().isEmpty());
        assertTrue(securityConfig.jwtAuthenticationConverter().convert(malformedRoles).getAuthorities().isEmpty());
    }
}
