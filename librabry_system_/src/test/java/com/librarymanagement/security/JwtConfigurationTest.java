package com.librarymanagement.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;

import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtConfigurationTest {

    @Test
    void jwtCanBeSignedAndValidatedWithConfiguredIssuer() {
        JwtProperties properties = propertiesWithSecret(new byte[32]);
        JwtConfiguration configuration = new JwtConfiguration();
        var key = configuration.jwtSigningKey(properties);
        var encoder = configuration.jwtEncoder(key);
        var decoder = configuration.jwtDecoder(key, properties);
        Instant now = Instant.now();

        String encodedToken = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .issuer(properties.getIssuer())
                        .subject("user-123")
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(60))
                        .build()
        )).getTokenValue();

        assertEquals(properties.getIssuer(), decoder.decode(encodedToken).getClaimAsString("iss"));
    }

    @Test
    void jwtSecretMustBeBase64AndAtLeast32Bytes() {
        JwtConfiguration configuration = new JwtConfiguration();
        JwtProperties properties = propertiesWithSecret(new byte[16]);

        assertThrows(IllegalStateException.class, () -> configuration.jwtSigningKey(properties));
    }

    private JwtProperties propertiesWithSecret(byte[] secretBytes) {
        JwtProperties properties = new JwtProperties();
        properties.setIssuer("library-management-test");
        properties.setSecret(Base64.getEncoder().encodeToString(secretBytes));
        return properties;
    }
}
