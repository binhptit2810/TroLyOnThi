package com.cohortprep.trolyonthi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cohortprep.trolyonthi.auth.AuthRateLimiter;
import com.cohortprep.trolyonthi.auth.EmailSender;
import com.cohortprep.trolyonthi.auth.OtpPurpose;
import com.cohortprep.trolyonthi.auth.PendingRegistrationRepository;
import com.cohortprep.trolyonthi.auth.TokenHashUtils;
import com.cohortprep.trolyonthi.auth.oauth.AccountLinkChallenge;
import com.cohortprep.trolyonthi.auth.oauth.AccountLinkChallengeRepository;
import com.cohortprep.trolyonthi.auth.oauth.GoogleTokenExchanger;
import com.cohortprep.trolyonthi.users.AuthProviderRepository;
import com.cohortprep.trolyonthi.users.AuthProviderType;
import com.cohortprep.trolyonthi.users.User;
import com.cohortprep.trolyonthi.users.UserRepository;
import com.cohortprep.trolyonthi.users.UserRole;
import com.cohortprep.trolyonthi.users.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GoogleOAuthAccountLinkingTests.OAuthTestConfig.class)
class GoogleOAuthAccountLinkingTests {

    private static final String TEST_CLIENT_ID = "test-google-client-id.apps.googleusercontent.com";

    static class TestRsaKeys {
        final KeyPair trusted;
        final KeyPair attacker;

        TestRsaKeys() {
            try {
                KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
                gen.initialize(2048);
                this.trusted = gen.generateKeyPair();
                this.attacker = gen.generateKeyPair();
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
    }

    static class StubEmailSender implements EmailSender {
        private final Map<String, String> lastOtp = new ConcurrentHashMap<>();

        @Override
        public void sendOtpEmail(
                String toEmail,
                String displayName,
                String otpCode,
                OtpPurpose purpose,
                int expiryMinutes
        ) {
            lastOtp.put(toEmail.trim().toLowerCase() + "::" + purpose.name(), otpCode);
        }

        String getOtp(String email, OtpPurpose purpose) {
            return lastOtp.get(email.trim().toLowerCase() + "::" + purpose.name());
        }
    }

    static class StubGoogleTokenExchanger implements GoogleTokenExchanger {
        final AtomicReference<String> nextIdToken = new AtomicReference<>();
        final AtomicReference<String> lastCodeVerifier = new AtomicReference<>();

        @Override
        public String exchangeCodeForIdToken(String authorizationCode, String codeVerifier, String redirectUri) {
            lastCodeVerifier.set(codeVerifier);
            return nextIdToken.get();
        }
    }

    @TestConfiguration
    static class OAuthTestConfig {
        @Bean
        TestRsaKeys testRsaKeys() {
            return new TestRsaKeys();
        }

        @Bean
        @Primary
        JwtDecoder testGoogleJwtDecoder(TestRsaKeys keys) {
            return NimbusJwtDecoder.withPublicKey((RSAPublicKey) keys.trusted.getPublic()).build();
        }

        @Bean
        @Primary
        StubEmailSender stubEmailSender() {
            return new StubEmailSender();
        }

        @Bean
        @Primary
        StubGoogleTokenExchanger stubGoogleTokenExchanger() {
            return new StubGoogleTokenExchanger();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private TestRsaKeys rsaKeys;

    @Autowired
    private StubEmailSender emailSender;

    @Autowired
    private StubGoogleTokenExchanger tokenExchanger;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Autowired
    private AuthProviderRepository authProviderRepository;

    @Autowired
    private AccountLinkChallengeRepository linkChallengeRepository;

    @Autowired
    private AuthRateLimiter rateLimiter;

    @BeforeEach
    void resetRateLimit() {
        rateLimiter.reset();
    }

    private record CsrfContext(Cookie cookie, String token) {
    }

    private CsrfContext fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        return new CsrfContext(xsrfCookie, xsrfCookie.getValue());
    }

    private CsrfContext refreshCsrf(MvcResult result, CsrfContext fallback) {
        Cookie updated = result.getResponse().getCookie("XSRF-TOKEN");
        if (updated != null && updated.getValue() != null && !updated.getValue().isBlank()) {
            return new CsrfContext(updated, updated.getValue());
        }
        return fallback;
    }

    private String mintGoogleIdToken(
            KeyPair keyPair,
            String sub,
            String email,
            boolean emailVerified,
            String name,
            String audience,
            Instant expiresAt,
            String nonce,
            String extraRoleClaim
    ) throws Exception {
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer("https://accounts.google.com")
                .audience(audience)
                .subject(sub)
                .issueTime(Date.from(Instant.now().minusSeconds(5)))
                .expirationTime(Date.from(expiresAt))
                .claim("email", email)
                .claim("email_verified", emailVerified)
                .claim("name", name)
                .claim("picture", "https://lh3.googleusercontent.com/test-avatar.png");
        if (nonce != null) {
            claims.claim("nonce", nonce);
        }
        if (extraRoleClaim != null) {
            claims.claim("role", extraRoleClaim);
        }
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
        jwt.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
        return jwt.serialize();
    }

    private String validGoogleToken(String sub, String email, boolean verified, String name) throws Exception {
        return mintGoogleIdToken(
                rsaKeys.trusted,
                sub,
                email,
                verified,
                name,
                TEST_CLIENT_ID,
                Instant.now().plusSeconds(300),
                null,
                null
        );
    }

    @Test
    void tc01ToTc05_tc21_tc24_tc25_localFirstThenVerifyAndLinkGooglePreservesUserIdAndData() throws Exception {
        String email = "local.first@student.edu.vn";
        String password = "LocalPassword123!";
        String googleSub = "google-sub-case1-001";

        // TC01: Register LOCAL user -> pending only until OTP verified, then creates 1 real user
        CsrfContext csrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Trần Thu Hà",
                                  "email": "%s",
                                  "password": "%s"
                                }
                                """.formatted(email, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andExpect(jsonPath("$.linkedProviders[0]").value("LOCAL"));
        assertThat(userRepository.findByEmail(email)).isEmpty();

        String verifyOtp = emailSender.getOtp(email, OtpPurpose.VERIFY_EMAIL);
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + verifyOtp + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long originalUserId = objectMapper.readTree(verifyRes.getResponse().getContentAsString()).get("id").asLong();
        MockHttpSession localSession = (MockHttpSession) verifyRes.getRequest().getSession(false);
        csrf = refreshCsrf(verifyRes, csrf);

        // Create course & chapter before linking to verify TC24 (data preserved)
        MvcResult courseRes = mockMvc.perform(post("/api/v1/courses")
                        .session(localSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Mạng máy tính\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long courseId = objectMapper.readTree(courseRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/courses/{id}/chapters", courseId)
                        .session(localSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tầng Giao vận TCP/UDP\"}"))
                .andExpect(status().isCreated());

        // Logout before Google login attempt
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(localSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());

        // TC02: Google login with existing LOCAL email -> LINK_REQUIRED, NO session, NO auto-link, NO new user
        long userCountBefore = userRepository.count();
        CsrfContext gCsrf = fetchCsrf();
        String idToken = validGoogleToken(googleSub, email, true, "Trần Thu Hà");
        MvcResult gRes = mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(gCsrf.cookie())
                        .header("X-XSRF-TOKEN", gCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LINK_REQUIRED"))
                .andExpect(jsonPath("$.linkToken").isNotEmpty())
                .andExpect(jsonPath("$.user").doesNotExist())
                .andReturn();
        assertThat(gRes.getRequest().getSession(false)).isNull();
        assertThat(userRepository.count()).isEqualTo(userCountBefore);
        assertThat(authProviderRepository.findByProviderAndProviderUserId(AuthProviderType.GOOGLE, googleSub)).isEmpty();

        String linkToken = objectMapper.readTree(gRes.getResponse().getContentAsString()).get("linkToken").asText();

        // Check challenge info endpoint
        mockMvc.perform(get("/api/v1/auth/oauth/google/link-challenge/{token}", linkToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.targetEmailVerified").value(true));

        // TC25: Wrong password during ownership verification -> 401, NOT linked, NO session
        MvcResult wrongPwdRes = mockMvc.perform(post("/api/v1/auth/oauth/google/link/confirm")
                        .cookie(gCsrf.cookie())
                        .header("X-XSRF-TOKEN", gCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkToken\":\"" + linkToken + "\",\"password\":\"WrongPassword999!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andReturn();
        assertThat(wrongPwdRes.getRequest().getSession(false)).isNull();
        assertThat(authProviderRepository.findByProviderAndProviderUserId(AuthProviderType.GOOGLE, googleSub)).isEmpty();

        // TC03: Correct password verifies ownership & links Google keeping EXACT SAME User ID
        MvcResult confirmRes = mockMvc.perform(post("/api/v1/auth/oauth/google/link/confirm")
                        .cookie(gCsrf.cookie())
                        .header("X-XSRF-TOKEN", gCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkToken\":\"" + linkToken + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(originalUserId))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.hasPassword").value(true))
                .andReturn();
        MockHttpSession linkedSession = (MockHttpSession) confirmRes.getRequest().getSession(false);
        assertThat(linkedSession).isNotNull();
        assertThat(userRepository.count()).isEqualTo(userCountBefore);

        // TC21 (replay): Reusing consumed linkToken MUST fail with 400
        CsrfContext replayCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/link/confirm")
                        .cookie(replayCsrf.cookie())
                        .header("X-XSRF-TOKEN", replayCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkToken\":\"" + linkToken + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LINK_CHALLENGE_USED"));

        // TC24: Courses & chapters & role preserved under the linked session
        mockMvc.perform(get("/api/v1/courses/{id}", courseId).session(linkedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Mạng máy tính"))
                .andExpect(jsonPath("$.chapters.length()").value(1))
                .andExpect(jsonPath("$.chapters[0].name").value("Tầng Giao vận TCP/UDP"));

        // TC04: Login LOCAL after linking succeeds with same User ID
        CsrfContext cLocal = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(cLocal.cookie())
                        .header("X-XSRF-TOKEN", cLocal.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(originalUserId));

        // TC05: Login GOOGLE after linking succeeds directly with same User ID
        CsrfContext cGoogle = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(cGoogle.cookie())
                        .header("X-XSRF-TOKEN", cGoogle.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + idToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.user.id").value(originalUserId));
    }

    @Test
    void tc06ToTc09_tc18_tc19_googleFirstNoPasswordSetPasswordUnlinkGuardAndEmailChange() throws Exception {
        String initialGoogleEmail = "google.new@gmail.com";
        String googleSub = "google-sub-case2-777";

        // TC06: First-time Google login creates 1 user with passwordHash == null
        CsrfContext csrf = fetchCsrf();
        String token1 = validGoogleToken(googleSub, initialGoogleEmail, true, "Phạm Gia Bảo");
        MvcResult firstRes = mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + token1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.user.email").value(initialGoogleEmail))
                .andExpect(jsonPath("$.user.role").value("STUDENT"))
                .andExpect(jsonPath("$.user.emailVerified").value(true))
                .andExpect(jsonPath("$.user.hasPassword").value(false))
                .andReturn();
        long googleUserId = objectMapper.readTree(firstRes.getResponse().getContentAsString())
                .get("user").get("id").asLong();
        MockHttpSession googleSession = (MockHttpSession) firstRes.getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/pet").session(googleSession))
                .andExpect(status().isOk()).andExpect(jsonPath("$.onboarding").value(true));
        csrf = refreshCsrf(firstRes, csrf);

        // Verify password_hash is genuinely NULL in DB (no random/default password)
        User dbUser = userRepository.findById(googleUserId).orElseThrow();
        assertThat(dbUser.getPasswordHash()).isNull();
        assertThat(dbUser.hasPassword()).isFalse();
        long userCountAfterFirst = userRepository.count();

        // TC07: Repeat Google login does NOT create duplicate user
        CsrfContext repeatCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(repeatCsrf.cookie())
                        .header("X-XSRF-TOKEN", repeatCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + token1 + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(googleUserId));
        assertThat(userRepository.count()).isEqualTo(userCountAfterFirst);

        // TC08: LOCAL register with Google user's email -> 409 EMAIL_REGISTERED_WITH_GOOGLE, no duplicate
        CsrfContext dupCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(dupCsrf.cookie())
                        .header("X-XSRF-TOKEN", dupCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Đăng ký trùng",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(initialGoogleEmail)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_REGISTERED_WITH_GOOGLE"));
        assertThat(userRepository.count()).isEqualTo(userCountAfterFirst);

        // TC18: Cannot unlink GOOGLE when it is the last/only auth method
        mockMvc.perform(delete("/api/v1/account/providers/google")
                        .session(googleSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CANNOT_UNLINK_LAST_PROVIDER"));

        // TC19: Google changes email (same sub, new email) -> recognized by sub, no new user, primary email preserved!
        String renamedToken = validGoogleToken(googleSub, "gia.bao.renamed@gmail.com", true, "Phạm Gia Bảo");
        CsrfContext renameCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(renameCsrf.cookie())
                        .header("X-XSRF-TOKEN", renameCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + renamedToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(googleUserId))
                .andExpect(jsonPath("$.user.email").value(initialGoogleEmail));
        assertThat(userRepository.count()).isEqualTo(userCountAfterFirst);
        assertThat(userRepository.findById(googleUserId).orElseThrow().getEmail()).isEqualTo(initialGoogleEmail);

        // TC09: Set password for Google-only user via OTP re-authentication -> both LOCAL & GOOGLE login work!
        mockMvc.perform(post("/api/v1/account/reauth-otp")
                        .session(googleSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk());
        String setPwdOtp = emailSender.getOtp(initialGoogleEmail, OtpPurpose.SET_PASSWORD);
        assertThat(setPwdOtp).matches("^\\d{6}$");

        String newLocalPassword = "BrandNewPassword123!";
        mockMvc.perform(post("/api/v1/account/password")
                        .session(googleSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "otp": "%s",
                                  "newPassword": "%s"
                                }
                                """.formatted(setPwdOtp, newLocalPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(googleUserId))
                .andExpect(jsonPath("$.hasPassword").value(true));

        // Login LOCAL works
        CsrfContext loginLocalCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(loginLocalCsrf.cookie())
                        .header("X-XSRF-TOKEN", loginLocalCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + initialGoogleEmail + "\",\"password\":\"" + newLocalPassword + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(googleUserId));

        // Login GOOGLE still works
        CsrfContext loginGoogleCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(loginGoogleCsrf.cookie())
                        .header("X-XSRF-TOKEN", loginGoogleCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + renamedToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(googleUserId));

        // Unlinking Google now requires valid current password (wrong fails 401, right succeeds 200)
        mockMvc.perform(post("/api/v1/account/providers/google/unlink")
                        .session(googleSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"WrongPwd123!\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/account/providers/google/unlink")
                        .session(googleSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + newLocalPassword + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.googleLinked").value(false))
                .andExpect(jsonPath("$.hasPassword").value(true));
    }

    @Test
    void tc10ToTc14_tc17_tc20_tc21Expired_securityAndConflictProtections() throws Exception {
        CsrfContext csrf = fetchCsrf();

        // TC10: Forged Google ID token rejected
        String forged = mintGoogleIdToken(
                rsaKeys.attacker, "sub-forged", "forged@gmail.com", true, "Hacker",
                TEST_CLIENT_ID, Instant.now().plusSeconds(300), null, null
        );
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + forged + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_TOKEN"));

        // TC11: Expired Google ID token rejected
        String expired = mintGoogleIdToken(
                rsaKeys.trusted, "sub-expired", "expired@gmail.com", true, "Expired",
                TEST_CLIENT_ID, Instant.now().minusSeconds(120), null, null
        );
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + expired + "\"}"))
                .andExpect(status().isUnauthorized());

        // TC12: Wrong audience rejected
        String wrongAud = mintGoogleIdToken(
                rsaKeys.trusted, "sub-aud", "aud@gmail.com", true, "Aud",
                "other-client.apps.googleusercontent.com", Instant.now().plusSeconds(300), null, null
        );
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + wrongAud + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_GOOGLE_AUDIENCE"));

        // TC13a: Unverified Google email on new account rejected (no user created)
        String unverifiedGoogle = validGoogleToken("sub-unverified-new", "unverified.google@gmail.com", false, "Unverified");
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + unverifiedGoogle + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GOOGLE_EMAIL_NOT_VERIFIED"));
        assertThat(userRepository.findByEmail("unverified.google@gmail.com")).isEmpty();

        // TC13b: Pre-hijacking prevention (Pending Registration) — attacker submits unverified signup; NO user row is created,
        // so the real victim signing in with Google gets a clean Google-only account, attacker's pending row is purged,
        // and attacker's password CANNOT log in!
        String preHijackEmail = "victim.prehijack@gmail.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Attacker Pre-Register",
                                  "email": "%s",
                                  "password": "AttackerPassword123!"
                                }
                                """.formatted(preHijackEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailVerified").value(false));
        assertThat(userRepository.findByEmail(preHijackEmail)).isEmpty();
        assertThat(pendingRegistrationRepository.findByEmail(preHijackEmail)).isPresent();

        var noConsent = fetchCsrf();
        var newToken = validGoogleToken("sub-no-consent", "new@example.test", true, "Test");
        mockMvc.perform(post("/api/v1/auth/oauth/google/token").cookie(noConsent.cookie())
                .header("X-XSRF-TOKEN", noConsent.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("idToken", newToken))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        assertThat(userRepository.findByEmail("new@example.test")).isEmpty();
        String victimGoogleToken = validGoogleToken("sub-victim-prehijack", preHijackEmail, true, "Real Victim");
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + victimGoogleToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.user.hasPassword").value(false))
                .andExpect(jsonPath("$.user.linkedProviders[0]").value("GOOGLE"));

        assertThat(pendingRegistrationRepository.findByEmail(preHijackEmail)).isEmpty();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + preHijackEmail + "\",\"password\":\"AttackerPassword123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // TC13c: Legacy unverified LOCAL user in DB still cannot be auto-linked via Google (requires ownership verification)
        String legacyUnverifiedEmail = "legacy.unverified@gmail.com";
        User legacyUser = userService.createUser(
                legacyUnverifiedEmail,
                "Legacy Unverified",
                "$2a$10$dummyhashvalueforlegacyunverifiedtest000000000000000000",
                UserRole.STUDENT,
                false
        );
        String legacyGoogleToken = validGoogleToken("sub-legacy-unverified", legacyUnverifiedEmail, true, "Legacy Real");
        MvcResult legacyLinkRes = mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + legacyGoogleToken + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LINK_REQUIRED"))
                .andExpect(jsonPath("$.targetEmailVerified").value(false))
                .andReturn();
        assertThat(legacyLinkRes.getRequest().getSession(false)).isNull();
        assertThat(authProviderRepository.findByProviderAndProviderUserId(AuthProviderType.GOOGLE, "sub-legacy-unverified")).isEmpty();

        // TC21 (expired challenge): Create expired challenge in DB and confirm rejection
        String expiredRawToken = TokenHashUtils.generateOpaqueToken(24);
        linkChallengeRepository.saveAndFlush(new AccountLinkChallenge(
                TokenHashUtils.sha256Hex(expiredRawToken),
                legacyUser.getId(),
                AuthProviderType.GOOGLE,
                "sub-expired-challenge",
                legacyUnverifiedEmail,
                true,
                "Legacy Real",
                null,
                5,
                Instant.now().minusSeconds(60),
                Instant.now().minusSeconds(660)
        ));
        mockMvc.perform(post("/api/v1/auth/oauth/google/link/confirm")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"linkToken\":\"" + expiredRawToken + "\",\"password\":\"AttackerPassword123!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LINK_CHALLENGE_EXPIRED"));

        // TC20: Spoofed role claim / Admin cannot escalate or bypass via Google OAuth
        String spoofRoleToken = mintGoogleIdToken(
                rsaKeys.trusted, "sub-spoof-role", "spoof.role@gmail.com", true, "Spoofer",
                TEST_CLIENT_ID, Instant.now().plusSeconds(300), null, "ADMIN"
        );
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + spoofRoleToken + "\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("STUDENT"));

        String adminEmailGoogle = validGoogleToken("sub-admin-attempt", "admin@cohortprep.local", true, "Admin");
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + adminEmailGoogle + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("OAUTH_ROLE_NOT_ALLOWED"));

        // TC14 & TC17: Locked account rejected on ALL methods + Google sub already linked to User A cannot link to User B
        String userASub = "sub-conflict-userA";
        String userAToken = validGoogleToken(userASub, "conflict.a@gmail.com", true, "User A");
        MvcResult userARes = mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + userAToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long userAId = objectMapper.readTree(userARes.getResponse().getContentAsString()).get("user").get("id").asLong();

        // Register & verify User B locally, then try linking User A's Google token -> 409 GOOGLE_ACCOUNT_ALREADY_LINKED
        CsrfContext csrfB = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "User B",
                                  "email": "conflict.b@student.edu.vn",
                                  "password": "UserBPass123!"
                                }
                                """))
                .andExpect(status().isCreated());
        String otpB = emailSender.getOtp("conflict.b@student.edu.vn", OtpPurpose.VERIFY_EMAIL);
        MvcResult verB = mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"conflict.b@student.edu.vn\",\"otp\":\"" + otpB + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession sessionB = (MockHttpSession) verB.getRequest().getSession(false);
        csrfB = refreshCsrf(verB, csrfB);

        mockMvc.perform(post("/api/v1/account/providers/google/link")
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + userAToken + "\",\"currentPassword\":\"UserBPass123!\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("GOOGLE_ACCOUNT_ALREADY_LINKED"));

        // Admin disables User A -> Google login for User A MUST be rejected (TC14)
        CsrfContext csrfAdmin = fetchCsrf();
        MvcResult adminLogin = com.cohortprep.trolyonthi.auth.AdminLoginFixture.login(mockMvc, objectMapper,
                jdbc, csrfAdmin.cookie(), csrfAdmin.token(), false);
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
        mockMvc.perform(get("/api/v1/pet").session(adminSession)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/study-streak").session(adminSession)).andExpect(status().isForbidden());
        csrfAdmin = refreshCsrf(adminLogin, csrfAdmin);

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", userAId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk());

        CsrfContext cLocked = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                        .cookie(cLocked.cookie())
                        .header("X-XSRF-TOKEN", cLocked.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + userAToken + "\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
    }

    @Test
    void tc15_concurrentFirstTimeGoogleLoginsCreateExactlyOneUser() throws Exception {
        String sub = "sub-concurrent-race-999";
        String email = "concurrent.race@gmail.com";
        String token = validGoogleToken(sub, email, true, "Concurrent Student");
        int threads = 5;

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            Callable<Long> task = () -> {
                CsrfContext c = fetchCsrf();
                ready.countDown();
                start.await();
                MvcResult res = mockMvc.perform(post("/api/v1/auth/oauth/google/token")
                                .cookie(c.cookie())
                                .header("X-XSRF-TOKEN", c.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"policyVersion\":\"2026-12-31-draft-1\",\"idToken\":\"" + token + "\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("AUTHENTICATED"))
                        .andReturn();
                return objectMapper.readTree(res.getResponse().getContentAsString())
                        .get("user").get("id").asLong();
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();

        List<Long> returnedIds = new ArrayList<>();
        for (Future<Long> f : futures) {
            returnedIds.add(f.get());
        }
        pool.shutdown();

        assertThat(returnedIds).hasSize(threads);
        assertThat(returnedIds.stream().distinct().count()).isEqualTo(1L);
        assertThat(userRepository.findByEmail(email)).isPresent();
        assertThat(authProviderRepository.findByProviderAndProviderUserId(AuthProviderType.GOOGLE, sub)).isPresent();
    }

    @Test
    void tc16_oauthAuthorizationCodePkceCallbackAndCancelFlow() throws Exception {
        // 1. Start authorize (verify PKCE S256 + state + nonce + open-redirect protection!)
        MvcResult authzRes = mockMvc.perform(get("/api/v1/auth/oauth/google/authorize")
                        .param("mode", "login")
                        .param("redirect", "https://evil.example.com/phish"))
                .andExpect(status().isFound())
                .andReturn();

        Cookie stateCookie = authzRes.getResponse().getCookie("COHORTPREP_OAUTH_STATE");
        assertThat(stateCookie).isNotNull();
        assertThat(stateCookie.isHttpOnly()).isTrue();

        URI redirectLocation = URI.create(authzRes.getResponse().getHeader("Location"));
        Map<String, String> params = UriComponentsBuilder.fromUri(redirectLocation).build().getQueryParams().toSingleValueMap();
        assertThat(params.get("code_challenge_method")).isEqualTo("S256");
        assertThat(params.get("code_challenge")).isNotBlank();
        assertThat(params.get("state")).isNotBlank();
        assertThat(params.get("nonce")).isNotBlank();

        // TC16: User cancels on Google (error=access_denied) -> redirects to /login?oauthError=GOOGLE_CANCELLED, NO session/user
        long usersBefore = userRepository.count();
        MvcResult cancelRes = mockMvc.perform(get("/api/v1/auth/oauth/google/callback")
                        .cookie(stateCookie)
                        .param("error", "access_denied")
                        .param("state", params.get("state")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:3000/login?oauthError=GOOGLE_CANCELLED"))
                .andReturn();
        assertThat(cancelRes.getRequest().getSession(false)).isNull();
        assertThat(userRepository.count()).isEqualTo(usersBefore);

        // 2. Happy path Authorization Code + PKCE + state + nonce callback (open redirect sanitized back to /overview!)
        var accepted = fetchCsrf();
        MvcResult authz2 = mockMvc.perform(post("/api/v1/auth/oauth/google/register")
                        .cookie(accepted.cookie()).header("X-XSRF-TOKEN", accepted.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"policyVersion\":\"2026-12-31-draft-1\"}"))
                .andExpect(status().isOk()).andReturn();
        Cookie stateCookie2 = authz2.getResponse().getCookie("COHORTPREP_OAUTH_STATE");
        Map<String, String> params2 = UriComponentsBuilder.fromUriString(objectMapper.readTree(authz2.getResponse().getContentAsString()).get("url").asText())
                .build().getQueryParams().toSingleValueMap();

        String callbackIdToken = mintGoogleIdToken(
                rsaKeys.trusted,
                "sub-pkce-callback-001",
                "pkce.callback@gmail.com",
                true,
                "PKCE User",
                TEST_CLIENT_ID,
                Instant.now().plusSeconds(300),
                params2.get("nonce"),
                null
        );
        tokenExchanger.nextIdToken.set(callbackIdToken);

        MvcResult callbackOk = mockMvc.perform(get("/api/v1/auth/oauth/google/callback")
                        .cookie(stateCookie2)
                        .param("code", "fake-auth-code-123")
                        .param("state", params2.get("state")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:3000/overview"))
                .andReturn();

        MockHttpSession pkceSession = (MockHttpSession) callbackOk.getRequest().getSession(false);
        assertThat(pkceSession).isNotNull();
        assertThat(tokenExchanger.lastCodeVerifier.get()).isNotBlank();
        assertThat(TokenHashUtils.pkceS256Challenge(tokenExchanger.lastCodeVerifier.get()))
                .isEqualTo(params2.get("code_challenge"));

        mockMvc.perform(get("/api/v1/auth/me").session(pkceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("pkce.callback@gmail.com"))
                .andExpect(jsonPath("$.linkedProviders[0]").value("GOOGLE"));

        // Replaying the same callback state MUST fail (single-use state)
        mockMvc.perform(get("/api/v1/auth/oauth/google/callback")
                        .cookie(stateCookie2)
                        .param("code", "fake-auth-code-123")
                        .param("state", params2.get("state")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:3000/login?oauthError=INVALID_OAUTH_STATE"));
    }

    @Test
    void tc22_tc23_existingAdminHasLocalProviderBackfilledAndRateLimiterTriggers() throws Exception {
        User admin = userRepository.findByEmail("admin@cohortprep.local").orElseThrow();
        assertThat(authProviderRepository.findByUserIdAndProvider(admin.getId(), AuthProviderType.LOCAL)).isPresent();
        assertThat(admin.getRole()).isEqualTo(UserRole.ADMIN);

        // Verify rate limiter enforces 429 cleanly
        CsrfContext csrf = fetchCsrf();
        for (int i = 0; i < 200; i++) {
            mockMvc.perform(get("/api/v1/auth/oauth/google/link-challenge/nonexistent-token")
                            .header("X-Forwarded-For", "198.51.100.77"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(get("/api/v1/auth/oauth/google/link-challenge/nonexistent-token")
                        .header("X-Forwarded-For", "198.51.100.77")
                        .cookie(csrf.cookie()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
    }
}
