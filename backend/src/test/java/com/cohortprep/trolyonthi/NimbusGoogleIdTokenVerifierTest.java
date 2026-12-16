package com.cohortprep.trolyonthi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cohortprep.trolyonthi.auth.oauth.GoogleIdentityClaims;
import com.cohortprep.trolyonthi.auth.oauth.GoogleOAuthProperties;
import com.cohortprep.trolyonthi.auth.oauth.NimbusGoogleIdTokenVerifier;
import com.cohortprep.trolyonthi.common.UnauthorizedException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class NimbusGoogleIdTokenVerifierTest {

    private static final String CLIENT_ID = "unit-test-client.apps.googleusercontent.com";

    private static KeyPair trustedKeyPair;
    private static KeyPair attackerKeyPair;
    private static NimbusGoogleIdTokenVerifier verifier;

    @BeforeAll
    static void setUpKeys() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        trustedKeyPair = gen.generateKeyPair();
        attackerKeyPair = gen.generateKeyPair();

        GoogleOAuthProperties props = new GoogleOAuthProperties();
        props.setEnabled(true);
        props.setClientId(CLIENT_ID);

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) trustedKeyPair.getPublic())
                .build();
        verifier = new NimbusGoogleIdTokenVerifier(props, decoder);
    }

    private String signToken(
            KeyPair signingKeyPair,
            String issuer,
            String audience,
            String subject,
            String email,
            boolean emailVerified,
            String nonce,
            Instant expiresAt
    ) throws Exception {
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .audience(audience)
                .subject(subject)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(expiresAt))
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .claim("name", "Nguyễn Test Google")
                .claim("picture", "https://lh3.googleusercontent.com/avatar.png");
        if (nonce != null) {
            builder.claim("nonce", nonce);
        }
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), builder.build());
        jwt.sign(new RSASSASigner((RSAPrivateKey) signingKeyPair.getPrivate()));
        return jwt.serialize();
    }

    @Test
    void validGoogleIdTokenShouldVerifyAllClaims() throws Exception {
        String token = signToken(
                trustedKeyPair,
                "https://accounts.google.com",
                CLIENT_ID,
                "google-sub-001",
                "  Student.Google@Gmail.com ",
                true,
                "nonce-abc-123",
                Instant.now().plusSeconds(300)
        );

        GoogleIdentityClaims claims = verifier.verify(token, "nonce-abc-123");
        assertThat(claims.sub()).isEqualTo("google-sub-001");
        assertThat(claims.email()).isEqualTo("student.google@gmail.com");
        assertThat(claims.emailVerified()).isTrue();
        assertThat(claims.name()).isEqualTo("Nguyễn Test Google");
        assertThat(claims.nonce()).isEqualTo("nonce-abc-123");
    }

    @Test
    void tc10_forgedSignatureMustBeRejected() throws Exception {
        String forged = signToken(
                attackerKeyPair,
                "https://accounts.google.com",
                CLIENT_ID,
                "google-sub-forged",
                "victim@gmail.com",
                true,
                null,
                Instant.now().plusSeconds(300)
        );

        assertThatThrownBy(() -> verifier.verify(forged, null))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code")
                .isEqualTo("INVALID_GOOGLE_TOKEN");
    }

    @Test
    void tc11_expiredTokenMustBeRejected() throws Exception {
        String expired = signToken(
                trustedKeyPair,
                "https://accounts.google.com",
                CLIENT_ID,
                "google-sub-expired",
                "expired@gmail.com",
                true,
                null,
                Instant.now().minusSeconds(120)
        );

        assertThatThrownBy(() -> verifier.verify(expired, null))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void tc12_wrongAudienceMustBeRejected() throws Exception {
        String wrongAud = signToken(
                trustedKeyPair,
                "https://accounts.google.com",
                "other-malicious-app.apps.googleusercontent.com",
                "google-sub-aud",
                "user@gmail.com",
                true,
                null,
                Instant.now().plusSeconds(300)
        );

        assertThatThrownBy(() -> verifier.verify(wrongAud, null))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code")
                .isEqualTo("INVALID_GOOGLE_AUDIENCE");
    }

    @Test
    void invalidIssuerAndNonceMismatchMustBeRejected() throws Exception {
        String badIssuer = signToken(
                trustedKeyPair,
                "https://evil-issuer.example.com",
                CLIENT_ID,
                "google-sub-iss",
                "user@gmail.com",
                true,
                null,
                Instant.now().plusSeconds(300)
        );
        assertThatThrownBy(() -> verifier.verify(badIssuer, null))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code")
                .isEqualTo("INVALID_GOOGLE_TOKEN");

        String wrongNonce = signToken(
                trustedKeyPair,
                "https://accounts.google.com",
                CLIENT_ID,
                "google-sub-nonce",
                "user@gmail.com",
                true,
                "nonce-actual",
                Instant.now().plusSeconds(300)
        );
        assertThatThrownBy(() -> verifier.verify(wrongNonce, "nonce-expected"))
                .isInstanceOf(UnauthorizedException.class)
                .extracting("code")
                .isEqualTo("INVALID_GOOGLE_NONCE");
    }
}
