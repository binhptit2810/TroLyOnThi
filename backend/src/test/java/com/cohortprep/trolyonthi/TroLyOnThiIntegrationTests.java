package com.cohortprep.trolyonthi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cohortprep.trolyonthi.auth.AdminBootstrapInitializer;
import com.cohortprep.trolyonthi.auth.EmailSender;
import com.cohortprep.trolyonthi.auth.OtpPurpose;
import com.cohortprep.trolyonthi.auth.PendingRegistrationRepository;
import com.cohortprep.trolyonthi.courses.LectureImageRepository;
import com.cohortprep.trolyonthi.users.UserRepository;
import com.cohortprep.trolyonthi.users.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TroLyOnThiIntegrationTests.CapturingEmailSenderConfig.class)
class TroLyOnThiIntegrationTests {
    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @org.springframework.beans.factory.annotation.Autowired
    private com.cohortprep.trolyonthi.courses.TrashService trashService;
    @org.springframework.beans.factory.annotation.Autowired
    private com.cohortprep.trolyonthi.courses.ChapterService chapterService;


    @Autowired
    private LectureImageRepository lectureImages;

    static class CapturingEmailSender implements EmailSender {
        private final Map<String, String> lastOtpByKey = new ConcurrentHashMap<>();

        @Override
        public void sendOtpEmail(
                String toEmail,
                String displayName,
                String otpCode,
                OtpPurpose purpose,
                int expiryMinutes
        ) {
            lastOtpByKey.put(key(toEmail, purpose), otpCode);
        }

        public String getLastOtp(String email, OtpPurpose purpose) {
            return lastOtpByKey.get(key(email.trim().toLowerCase(), purpose));
        }

        private String key(String email, OtpPurpose purpose) {
            return email + "::" + purpose.name();
        }
    }

    @TestConfiguration
    static class CapturingEmailSenderConfig {
        @Bean
        @Primary
        CapturingEmailSender capturingEmailSender() {
            return new CapturingEmailSender();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private com.cohortprep.trolyonthi.auth.AuthRateLimiter limits;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AdminBootstrapInitializer adminBootstrapInitializer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Autowired
    private CapturingEmailSender capturingEmailSender;

    @Test
    void everyProtectedRouteRejectsAnonymousRequests(
            @Autowired @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
            org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping registry) throws Exception {
        var csrf = fetchCsrf();
        var publicPaths = java.util.Set.of("health", "auth/csrf", "auth/register", "auth/login",
                "auth/admin/challenge", "auth/admin/login", "auth/logout", "auth/verify-email", "auth/resend-otp",
                "auth/forgot-password", "auth/reset-password", "auth/oauth/providers", "auth/oauth/google/authorize",
                "auth/oauth/google/register", "auth/oauth/google/callback", "auth/oauth/google/token", "auth/oauth/google/link-challenge/{token}",
                "auth/oauth/google/link/confirm");
        int checked = 0;
        for (var route : registry.getHandlerMethods().keySet()) {
            for (String pattern : route.getPatternValues()) {
                if (!pattern.startsWith("/api/v1/") || publicPaths.contains(pattern.substring(8))) continue;
                String path = pattern.replaceAll("[{][^}]+[}]", "1");
                for (var method : route.getMethodsCondition().getMethods()) {
                    mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .request(method.asHttpMethod(), path).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                            .andExpect(status().isUnauthorized());
                    checked++;
                }
            }
        }
        assertThat(checked).isGreaterThan(40);
    }

    private record CsrfContext(Cookie cookie, String token) {
    }

    private CsrfContext fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.get("token").asText()).isEqualTo(xsrfCookie.getValue());
        return new CsrfContext(xsrfCookie, xsrfCookie.getValue());
    }

    private CsrfContext extractUpdatedCsrf(MvcResult result, CsrfContext fallback) {
        Cookie updated = result.getResponse().getCookie("XSRF-TOKEN");
        if (updated != null && updated.getValue() != null && !updated.getValue().isBlank()) {
            return new CsrfContext(updated, updated.getValue());
        }
        return fallback;
    }

    private MvcResult verifyStudentEmail(String email, CsrfContext csrf) throws Exception {
        String otp = capturingEmailSender.getLastOtp(email, OtpPurpose.VERIFY_EMAIL);
        assertThat(otp).matches("^\\d{6}$");
        return mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn();
    }

    @Test
    void healthEndpointShouldReportUp() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void postWithoutCsrfTokenShouldBeRejected() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Người dùng thiếu CSRF",
                                  "email": "nocsrf@example.com",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));
    }

    @Test
    void adminBootstrapIsIdempotentAndAdminRoleIsEnforced() throws Exception {
        long adminsBefore = userRepository.countByRole(UserRole.ADMIN);
        assertThat(adminsBefore).isEqualTo(1L);

        // Re-running bootstrap must not duplicate the admin account
        adminBootstrapInitializer.run(new DefaultApplicationArguments());
        assertThat(userRepository.countByRole(UserRole.ADMIN)).isEqualTo(1L);

        // Unauthenticated requests to admin endpoints must fail with 401
        mockMvc.perform(get("/api/v1/admin/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // Admin credentials on student login endpoint MUST fail with generic 401 and create NO session
        CsrfContext csrf = fetchCsrf();
        MvcResult rejectedStudentPortal = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "admin@cohortprep.local",
                                  "password": "AdminTestPassword123!"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không chính xác."))
                .andReturn();
        assertThat(rejectedStudentPortal.getRequest().getSession(false)).isNull();

        // Admin login via dedicated /api/v1/auth/admin/login succeeds
        MvcResult loginRes = com.cohortprep.trolyonthi.auth.AdminLoginFixture.login(mockMvc, objectMapper,
                jdbc, csrf.cookie(), csrf.token(), true);

        MockHttpSession adminSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertThat(adminSession).isNotNull();
        verifyPasskeyOptions(adminSession, extractUpdatedCsrf(loginRes, csrf));

        mockMvc.perform(get("/api/v1/admin/overview").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAdminAccounts").value(1))
                .andExpect(jsonPath("$.totalStudentAccounts").isNumber());
    }

    @Test
    void emailOtpVerificationCooldownAndPasswordResetWorkEndToEnd() throws Exception {
        CsrfContext csrf = fetchCsrf();
        String email = "otp.flow@student.edu.vn";

        var missing = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register").cookie(missing.cookie()).header("X-XSRF-TOKEN", missing.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                        "email", "no-consent@example.test", "displayName", "Test", "password", java.util.UUID.randomUUID()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        assertThat(pendingRegistrationRepository.findByEmail("no-consent@example.test")).isEmpty();
        // 1. Register stores ONLY a pending registration (NO row in users table yet!) and dispatches OTP
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Nguyễn Quang Huy",
                                  "email": "otp.flow@student.edu.vn",
                                  "password": "OldPassword123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailVerified").value(false));

        assertThat(userRepository.findByEmail(email)).isEmpty();
        assertThat(pendingRegistrationRepository.findByEmail(email)).isPresent();

        String verifyOtp = capturingEmailSender.getLastOtp(email, OtpPurpose.VERIFY_EMAIL);
        assertThat(verifyOtp).matches("^\\d{6}$");

        // 2a. Login with WRONG password before verifying OTP returns generic 401 (no email enumeration)
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"WrongPassword999!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        // 2b. Login with RIGHT password before verifying OTP fails with 403 EMAIL_NOT_VERIFIED and creates no session
        MvcResult blockedLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"OldPassword123!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andReturn();
        assertThat(blockedLogin.getRequest().getSession(false)).isNull();

        // 3. Immediate resend rejected by 60s cooldown (429)
        mockMvc.perform(post("/api/v1/auth/resend-otp")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("OTP_RESEND_COOLDOWN"));

        // 4. Wrong OTP rejected with 400 OTP_INVALID, decrements remaining attempts, and STILL creates NO user row
        String wrongOtp = verifyOtp.equals("000000") ? "111111" : "000000";
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + wrongOtp + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"))
                .andExpect(jsonPath("$.message").value("Mã xác thực không chính xác. Bạn còn 4 lần thử."));
        assertThat(userRepository.findByEmail(email)).isEmpty();

        // 5. Valid OTP finalizes pending registration -> creates real verified user and deletes pending row
        MvcResult verifyRes = mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + verifyOtp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn();

        assertThat(userRepository.findByEmail(email).orElseThrow().acceptance().acceptedAt()).isNotNull();
        assertThat(pendingRegistrationRepository.findByEmail(email)).isEmpty();

        MockHttpSession verifiedSession = (MockHttpSession) verifyRes.getRequest().getSession(false);
        assertThat(verifiedSession).isNotNull();
        csrf = extractUpdatedCsrf(verifyRes, csrf);

        mockMvc.perform(get("/api/v1/auth/me").session(verifiedSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));

        // Reusing already consumed OTP must fail
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + verifyOtp + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_INVALID"));

        // Resending verification OTP for already verified user fails cleanly with 400
        mockMvc.perform(post("/api/v1/auth/resend-otp")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_VERIFIED"));

        var another = mockMvc.perform(post("/api/v1/auth/login").cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("email", email, "password", "OldPassword123!"))))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession secondary = (MockHttpSession) another.getRequest().getSession(false);
        mockMvc.perform(post("/api/v1/account/password").session(verifiedSession).cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(Map.of("currentPassword", "OldPassword123!",
                        "newPassword", java.util.UUID.randomUUID().toString())))).andExpect(status().isOk());
        assertThat(secondary.isInvalid()).isTrue();
        mockMvc.perform(get("/api/v1/auth/me").session(verifiedSession)).andExpect(status().isOk());

        // Reset the one-minute counters from registration before testing the recovery flow.
        limits.reset();
        // 6. Forgot password -> Reset password with OTP
        CsrfContext resetCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .cookie(resetCsrf.cookie())
                        .header("X-XSRF-TOKEN", resetCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooldownSeconds").value(60));

        String response = null;
        for (var address : List.of(email, "absent@example.test")) {
            String payload = mockMvc.perform(post("/api/v1/auth/forgot-password")
                    .cookie(resetCsrf.cookie()).header("X-XSRF-TOKEN", resetCsrf.token())
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of("email", address))))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            if (response != null) assertThat(payload).isEqualTo(response);
            response = payload;
        }

        String resetOtp = capturingEmailSender.getLastOtp(email, OtpPurpose.RESET_PASSWORD);
        assertThat(resetOtp).matches("^\\d{6}$");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .cookie(resetCsrf.cookie())
                        .header("X-XSRF-TOKEN", resetCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "otp.flow@student.edu.vn",
                                  "otp": "%s",
                                  "newPassword": "NewSecurePassword456!"
                                }
                                """.formatted(resetOtp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        assertThat(verifiedSession.isInvalid()).isTrue();
        // Old password must fail (401); new password must succeed (200)
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(resetCsrf.cookie())
                        .header("X-XSRF-TOKEN", resetCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"OldPassword123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(resetCsrf.cookie())
                        .header("X-XSRF-TOKEN", resetCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"NewSecurePassword456!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void fullStudentFlowOwnershipIsolationAndAdminRestriction() throws Exception {
        CsrfContext csrf1 = fetchCsrf();

        // 1. Register Student 1 (mixed case + spaces in email)
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Nguyễn Minh Anh",
                                  "email": "  Minh.Anh@Student.Edu.VN  ",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("minh.anh@student.edu.vn"))
                .andExpect(jsonPath("$.displayName").value("Nguyễn Minh Anh"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Before OTP verification, user row is NOT created yet; immediate re-register obeys 60s OTP cooldown
        assertThat(userRepository.findByEmail("minh.anh@student.edu.vn")).isEmpty();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Đăng ký lại ngay",
                                  "email": "minh.anh@student.edu.vn",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("OTP_RESEND_COOLDOWN"));

        // Verify Student 1 email via OTP -> real user created in users table
        MvcResult verify1 = verifyStudentEmail("minh.anh@student.edu.vn", csrf1);
        csrf1 = extractUpdatedCsrf(verify1, csrf1);

        // Duplicate email (different casing) after verification rejected with 409 EMAIL_ALREADY_EXISTS
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Trùng Email",
                                  "email": "MINH.ANH@STUDENT.EDU.VN",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

        // Student credentials on admin login endpoint MUST fail with generic 401 and create NO session
        CsrfContext studentOnAdminCsrf = fetchCsrf();
        MvcResult rejectedAdminPortal = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .cookie(studentOnAdminCsrf.cookie())
                        .header("X-XSRF-TOKEN", studentOnAdminCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "minh.anh@student.edu.vn",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andReturn();
        assertThat(rejectedAdminPortal.getRequest().getSession(false)).isNull();

        // 2. Login Student 1
        MvcResult login1 = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "MINH.ANH@STUDENT.EDU.VN",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("minh.anh@student.edu.vn"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andReturn();

        MockHttpSession session1 = (MockHttpSession) login1.getRequest().getSession(false);
        assertThat(session1).isNotNull();
        csrf1 = extractUpdatedCsrf(login1, csrf1);

        // Verify /auth/me keeps valid session
        mockMvc.perform(get("/api/v1/auth/me").session(session1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Nguyễn Minh Anh"))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Student cannot access admin endpoints (T05 RBAC check)
        mockMvc.perform(get("/api/v1/admin/overview").session(session1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/v1/admin/users").session(session1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(patch("/api/v1/admin/users/1/status")
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // 3. Create Course
        MvcResult createCourseRes = mockMvc.perform(post("/api/v1/courses")
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cấu trúc dữ liệu và Giải thuật"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Cấu trúc dữ liệu và Giải thuật"))
                .andExpect(jsonPath("$.chapterCount").value(0))
                .andReturn();

        long courseId = objectMapper.readTree(createCourseRes.getResponse().getContentAsString()).get("id").asLong();

        // Rename Course
        mockMvc.perform(patch("/api/v1/courses/{courseId}", courseId)
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cấu trúc dữ liệu & Giải thuật (Kỳ 2)"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cấu trúc dữ liệu & Giải thuật (Kỳ 2)"));

        // 4. Add Chapters (auto position 1, 2)
        MvcResult ch1Res = mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Độ phức tạp thuật toán"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(1))
                .andReturn();
        long chapter1Id = objectMapper.readTree(ch1Res.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Cây nhị phân tìm kiếm"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(2));

        // Duplicate chapter position rejected
        mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Chương trùng vị trí",
                                  "position": 1
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CHAPTER_POSITION_CONFLICT"));

        // Rename Chapter 1
        mockMvc.perform(patch("/api/v1/courses/{courseId}/chapters/{chapterId}", courseId, chapter1Id)
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Phân tích độ phức tạp Big-O"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Phân tích độ phức tạp Big-O"));

        // 5. Reopen course detail and confirm chapters persist in order
        mockMvc.perform(get("/api/v1/courses/{courseId}", courseId).session(session1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cấu trúc dữ liệu & Giải thuật (Kỳ 2)"))
                .andExpect(jsonPath("$.chapters.length()").value(2))
                .andExpect(jsonPath("$.chapters[0].name").value("Phân tích độ phức tạp Big-O"))
                .andExpect(jsonPath("$.chapters[0].position").value(1))
                .andExpect(jsonPath("$.chapters[1].name").value("Cây nhị phân tìm kiếm"))
                .andExpect(jsonPath("$.chapters[1].position").value(2));

        // 6. Register, Verify & Login Student 2 -> verify strict ownership isolation
        CsrfContext csrf2 = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf2.cookie())
                        .header("X-XSRF-TOKEN", csrf2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Trần Bảo Long",
                                  "email": "bao.long@student.edu.vn",
                                  "password": "AnotherPassword123!"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult verify2 = verifyStudentEmail("bao.long@student.edu.vn", csrf2);
        MockHttpSession session2 = (MockHttpSession) verify2.getRequest().getSession(false);
        assertThat(session2).isNotNull();
        csrf2 = extractUpdatedCsrf(verify2, csrf2);

        // Student 2 sees empty course list
        mockMvc.perform(get("/api/v1/courses").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Student 2 blocked from reading/editing Student 1's course & chapters
        mockMvc.perform(get("/api/v1/courses/{courseId}", courseId).session(session2))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        mockMvc.perform(patch("/api/v1/courses/{courseId}", courseId)
                        .session(session2)
                        .cookie(csrf2.cookie())
                        .header("X-XSRF-TOKEN", csrf2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Đổi tên trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(session2)
                        .cookie(csrf2.cookie())
                        .header("X-XSRF-TOKEN", csrf2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Chương trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        mockMvc.perform(patch("/api/v1/courses/{courseId}/chapters/{chapterId}", courseId, chapter1Id)
                        .session(session2)
                        .cookie(csrf2.cookie())
                        .header("X-XSRF-TOKEN", csrf2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Sửa chương trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        // 7. Logout Student 1 invalidates session
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session1)
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/me").session(session1))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cohortsDeleteAndAdminUserManagementWorkEndToEnd() throws Exception {
        // Register & verify Student A
        CsrfContext csrfA = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Lê Thị Lan",
                                  "email": "lan.cohort@student.edu.vn",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult verifyA = verifyStudentEmail("lan.cohort@student.edu.vn", csrfA);
        long studentAId = objectMapper.readTree(verifyA.getResponse().getContentAsString()).get("id").asLong();
        MockHttpSession sessionA = (MockHttpSession) verifyA.getRequest().getSession(false);
        csrfA = extractUpdatedCsrf(verifyA, csrfA);

        // Register & verify Student B
        CsrfContext csrfB = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Phạm Văn Nam",
                                  "email": "nam.cohort@student.edu.vn",
                                  "password": "Password123!"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult verifyB = verifyStudentEmail("nam.cohort@student.edu.vn", csrfB);
        MockHttpSession sessionB = (MockHttpSession) verifyB.getRequest().getSession(false);
        csrfB = extractUpdatedCsrf(verifyB, csrfB);

        // 1. Course & chapter delete with ownership guard
        MvcResult cRes = mockMvc.perform(post("/api/v1/courses")
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hệ điều hành\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long courseId = objectMapper.readTree(cRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult chRes = mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Tiến trình và Luồng\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long chapterId = objectMapper.readTree(chRes.getResponse().getContentAsString()).get("id").asLong();

        // Student B cannot delete Student A's chapter or course
        mockMvc.perform(delete("/api/v1/courses/{courseId}/chapters/{chapterId}", courseId, chapterId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/courses/{courseId}", courseId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isForbidden());

        // Existing lessons can move between sessions without changing their IDs.
        String base = "/api/v1/courses/" + courseId;
        long originalSession = objectMapper.readTree(chRes.getResponse().getContentAsString()).get("sessionId").asLong();
        MvcResult group = mockMvc.perform(post(base + "/sessions")
                        .session(sessionA).cookie(csrfA.cookie()).header("X-XSRF-TOKEN", csrfA.token())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Đồng bộ\"}"))
                .andExpect(status().isCreated()).andReturn();
        long target = objectMapper.readTree(group.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/v1/courses").session(sessionA))
                .andExpect(jsonPath("$[0].sessionCount").value(2));
        String sessionPath = base + "/sessions/" + target;
        mockMvc.perform(delete(sessionPath).session(sessionB).cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())).andExpect(status().isForbidden());
        mockMvc.perform(patch(sessionPath).session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Đồng bộ tiến trình\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Đồng bộ tiến trình"));
        String lesson = objectMapper.writeValueAsString(Map.of("name", "Khóa", "sessionId", target));
        mockMvc.perform(post(base + "/chapters").session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()).contentType(MediaType.APPLICATION_JSON).content(lesson))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.sessionId").value(target));
        mockMvc.perform(patch(base + "/chapters/" + chapterId).session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Luồng", "sessionId", target))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sessionId").value(target));
        mockMvc.perform(get(base).session(sessionA))
                .andExpect(jsonPath("$.sessions.length()").value(2))
                .andExpect(jsonPath("$.chapters[0].sessionId").value(target))
                .andExpect(jsonPath("$.chapters[1].sessionId").value(target));
        mockMvc.perform(get(base + "/chapters/" + chapterId + "/lecture").session(sessionA))
                .andExpect(jsonPath("$.sessionName").value("Đồng bộ tiến trình"));
        mockMvc.perform(post(base + "/chapters").session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sai buổi\",\"sessionId\":9999999}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(base + "/chapters/" + chapterId).session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Luồng", "sessionId", originalSession))))
                .andExpect(status().isOk());
        mockMvc.perform(delete(sessionPath).session(sessionA).cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token())).andExpect(status().isNoContent());
        mockMvc.perform(get(base).session(sessionA)).andExpect(jsonPath("$.chapters.length()").value(1))
                .andExpect(jsonPath("$.chapters[0].id").value(chapterId));

        // Student A deletes chapter then course
        mockMvc.perform(delete("/api/v1/courses/{courseId}/chapters/{chapterId}", courseId, chapterId)
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/courses/{courseId}", courseId)
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()))
                .andExpect(status().isNoContent());

        // 2. Cohort flow: Student A creates cohort, Student B joins via code
        MvcResult cohortRes = mockMvc.perform(post("/api/v1/cohorts")
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cơ sở dữ liệu — Nhóm 02\",\"subjectName\":\"Cơ sở dữ liệu\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberRole").value("OWNER"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andReturn();
        JsonNode cohortJson = objectMapper.readTree(cohortRes.getResponse().getContentAsString());
        long cohortId = cohortJson.get("id").asLong();
        String joinCode = cohortJson.get("joinCode").asText();
        assertThat(joinCode).matches("[A-HJ-NP-Z2-9]{6}");
        for (String invalid : List.of("ABCD", "ABCDEFG", "AB-123")) {
            mockMvc.perform(post("/api/v1/cohorts/join").session(sessionB)
                            .cookie(csrfB.cookie()).header("X-XSRF-TOKEN", csrfB.token())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("joinCode", invalid))))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(delete("/api/v1/cohorts/{id}/leave", cohortId).session(sessionA)
                        .cookie(csrfA.cookie()).header("X-XSRF-TOKEN", csrfA.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWNER_CANNOT_LEAVE"));

        // Student B joins with lowercase code (trimmed & uppercased)
        mockMvc.perform(post("/api/v1/cohorts/join")
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"joinCode\":\"  " + joinCode.toLowerCase() + " \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberRole").value("MEMBER"))
                .andExpect(jsonPath("$.memberCount").value(2));

        // Duplicate join rejected with 409
        mockMvc.perform(post("/api/v1/cohorts/join")
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"joinCode\":\"" + joinCode + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_COHORT_MEMBER"));

        mockMvc.perform(get("/api/v1/cohorts").session(sessionA))
                .andExpect(jsonPath("$[0].memberCount").value(2));

        // Non-owner cannot delete cohort
        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}", cohortId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isForbidden());

        CsrfContext csrfAdmin = fetchCsrf();
        MvcResult loginAdmin = com.cohortprep.trolyonthi.auth.AdminLoginFixture.login(mockMvc, objectMapper,
                jdbc, csrfAdmin.cookie(), csrfAdmin.token(), false);
        MockHttpSession adminSession = (MockHttpSession) loginAdmin.getRequest().getSession(false);
        long adminId = objectMapper.readTree(loginAdmin.getResponse().getContentAsString()).get("id").asLong();
        csrfAdmin = extractUpdatedCsrf(loginAdmin, csrfAdmin);
        long bankQuiz = verifyBank(cohortId, sessionA, csrfA, sessionB, csrfB, adminSession, csrfAdmin);

        // Member leaves cohort, owner deletes cohort
        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}/leave", cohortId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cohorts").session(sessionB)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/cohorts").session(sessionA)).andExpect(jsonPath("$[0].memberCount").value(1));
        mockMvc.perform(get("/api/v1/cohorts/" + cohortId + "/bank").session(sessionB)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/cohorts/" + cohortId + "/bank/contributions").session(sessionB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/quizzes/" + bankQuiz + "/practice").session(sessionB)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/quizzes/attempts").session(sessionB)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/v1/quizzes/" + bankQuiz + "/attempts").session(sessionB)
                .cookie(csrfB.cookie()).header("X-XSRF-TOKEN", csrfB.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("submissionId", java.util.UUID.randomUUID(), "answers", List.of(0)))))
                .andExpect(status().isNotFound());
        String invite = objectMapper.writeValueAsString(Map.of("joinCode", joinCode));
        mockMvc.perform(post("/api/v1/cohorts/join").session(sessionB)
                        .cookie(csrfB.cookie()).header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON).content(invite)).andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}", cohortId)
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cohorts").session(sessionB)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/v1/cohorts/join").session(sessionB)
                        .cookie(csrfB.cookie()).header("X-XSRF-TOKEN", csrfB.token())
                        .contentType(MediaType.APPLICATION_JSON).content(invite)).andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM cohort_questions WHERE cohort_id = ?", Integer.class, cohortId)).isZero();
        mockMvc.perform(get("/api/v1/community/sets").session(sessionA))
                .andExpect(jsonPath("$.items[0].count").value(2));
        verifyPersonalVersions(sessionA, csrfA, sessionB, csrfB, adminSession, csrfAdmin);
        // 3. Admin Users API: student blocked, admin lists & locks/unlocks Student A
        mockMvc.perform(get("/api/v1/admin/users").session(sessionA))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/cohorts/" + cohortId + "/bank").session(adminSession))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/users?search=lan.cohort").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("lan.cohort@student.edu.vn"))
                .andExpect(jsonPath("$[0].emailVerified").value(true))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/users").session(adminSession)
                        .param("search", "  LÊ THỊ lan  ").param("role", "STUDENT").param("status", "ACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(studentAId));
        mockMvc.perform(get("/api/v1/admin/users").session(adminSession)
                        .param("search", "lan.cohort").param("role", "ADMIN"))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/admin/users").session(adminSession).param("search", "%"))
                .andExpect(jsonPath("$.length()").value(0));

        // Admin cannot disable self
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", adminId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CANNOT_DISABLE_SELF"));

        // Admin disables Student A -> Student A session & login both rejected with 403 ACCOUNT_DISABLED
        String reason = "Vi phạm nội quy lớp học";
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", studentAId)
                        .session(adminSession).cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "DISABLED", "lockReason", "a".repeat(501)))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", studentAId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "DISABLED", "lockReason", "  " + reason + "  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"))
                .andExpect(jsonPath("$.lockReason").value(reason));

        assertThat(sessionA.isInvalid()).isTrue();
        mockMvc.perform(get("/api/v1/admin/users").session(adminSession)
                        .param("search", "LAN.COHORT").param("role", "STUDENT").param("status", "DISABLED"))
                .andExpect(jsonPath("$[0].id").value(studentAId))
                .andExpect(jsonPath("$[0].lockReason").value(reason));
        mockMvc.perform(get("/api/v1/admin/users").session(adminSession)
                        .param("search", "lan.cohort").param("status", "ACTIVE"))
                .andExpect(jsonPath("$.length()").value(0));

        CsrfContext csrfRetry = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfRetry.cookie())
                        .header("X-XSRF-TOKEN", csrfRetry.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lan.cohort@student.edu.vn\",\"password\":\"Password123!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"))
                .andExpect(jsonPath("$.lockReason").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/audit").session(sessionB)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/audit").session(adminSession))
                .andExpect(jsonPath("$[0].action").value("LOCK")).andExpect(jsonPath("$[0].actorId").value(adminId))
                .andExpect(jsonPath("$[0].targetId").value(studentAId));
        // Admin re-enables Student A -> login succeeds again
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", studentAId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.lockReason").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/audit").session(adminSession))
                .andExpect(jsonPath("$[0].action").value("UNLOCK"));
        mockMvc.perform(post("/api/v1/auth/login").cookie(csrfRetry.cookie())
                        .header("X-XSRF-TOKEN", csrfRetry.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lan.cohort@student.edu.vn\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void chapterLectureSaveEditClearAndOwnershipIsolationWorkEndToEnd() throws Exception {
        // Register & verify Owner student
        CsrfContext ownerCsrf = fetchCsrf();
        String ownerEmail = "lecture.owner@student.edu.vn";
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Nguyễn Hải Đăng",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(ownerEmail)))
                .andExpect(status().isCreated());
        MvcResult ownerVerify = verifyStudentEmail(ownerEmail, ownerCsrf);
        MockHttpSession ownerSession = (MockHttpSession) ownerVerify.getRequest().getSession(false);
        ownerCsrf = extractUpdatedCsrf(ownerVerify, ownerCsrf);

        // Register & verify Intruder student
        CsrfContext otherCsrf = fetchCsrf();
        String otherEmail = "lecture.other@student.edu.vn";
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "policyVersion": "2026-12-31-draft-1",
                                  "displayName": "Trần Minh Quân",
                                  "email": "%s",
                                  "password": "Password123!"
                                }
                                """.formatted(otherEmail)))
                .andExpect(status().isCreated());
        MvcResult otherVerify = verifyStudentEmail(otherEmail, otherCsrf);
        MockHttpSession otherSession = (MockHttpSession) otherVerify.getRequest().getSession(false);
        otherCsrf = extractUpdatedCsrf(otherVerify, otherCsrf);

        verifyPetIsolation(ownerSession, ownerCsrf, otherSession, otherCsrf);
        // Create course & chapter -> initially no lecture content
        MvcResult courseRes = mockMvc.perform(post("/api/v1/courses")
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Cơ sở dữ liệu\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long courseId = objectMapper.readTree(courseRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult chapterRes = mockMvc.perform(post("/api/v1/courses/{courseId}/chapters", courseId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Chuẩn hóa 1NF, 2NF, 3NF\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasLecture").value(false))
                .andExpect(jsonPath("$.lectureCharCount").value(0))
                .andReturn();
        long chapterId = objectMapper.readTree(chapterRes.getResponse().getContentAsString()).get("id").asLong();

        // 1. Read empty lecture
        mockMvc.perform(get("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(false))
                .andExpect(jsonPath("$.lectureContent").value(""))
                .andExpect(jsonPath("$.charCount").value(0))
                .andExpect(jsonPath("$.wordCount").value(0));

        verifyDraftsAndTrash(ownerSession, ownerCsrf, otherSession, otherCsrf, courseId, chapterId);

        // 2. Save Vietnamese lecture content
        String lectureV1 = "Chuẩn 1NF: Mọi thuộc tính đều chứa giá trị nguyên tố.\nChuẩn 2NF: Đạt 1NF và không có phụ thuộc hàm bộ phận.";
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", lectureV1, "version", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(true))
                .andExpect(jsonPath("$.lectureContent").value(lectureV1))
                .andExpect(jsonPath("$.charCount").value(lectureV1.length()))
                .andExpect(jsonPath("$.lectureUpdatedAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/study-streak").session(ownerSession))
                .andExpect(jsonPath("$.current").value(1)).andExpect(jsonPath("$.studiedToday").value(true));
        mockMvc.perform(get("/api/v1/study-streak").session(otherSession)).andExpect(jsonPath("$.current").value(0));
        var petChat = "/api/v1/pet/chat";
        String lookup = objectMapper.writeValueAsString(Map.of("model", "local", "history", List.of(),
                "question", "ôn những môn học có ttrong hệ thôngas"));
        mockMvc.perform(post(petChat).session(otherSession).cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()).contentType(MediaType.APPLICATION_JSON).content(lookup))
                .andExpect(status().isOk()).andExpect(jsonPath("$.links").isEmpty())
                .andExpect(jsonPath("$.answer").value(org.hamcrest.Matchers.containsString("chưa có môn")));
        mockMvc.perform(put("/api/v1/pet").session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Bắp","species":"cat","coat":"orange","accessory":"bow",
                                 "edge":"top","percent":25,"visible":true}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post(petChat).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON).content(lookup))
                .andExpect(status().isOk()).andExpect(jsonPath("$.links.length()").value(1))
                .andExpect(jsonPath("$.links[0].title").value("Cơ sở dữ liệu"))
                .andExpect(jsonPath("$.links[0].detail").value("1 buổi · 1 bài học"));
        mockMvc.perform(post(petChat).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("model", "local", "history", List.of(),
                                "question", "Co so du lieu co nhung bai nao?"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.studyCourse.id").value(courseId))
                .andExpect(jsonPath("$.links[0].chapterId").value(chapterId))
                .andExpect(jsonPath("$.links[0].title").value("Chuẩn hóa 1NF, 2NF, 3NF"))
                .andExpect(jsonPath("$.links[0].detail").value("Nội dung chung"));
        mockMvc.perform(post(petChat).session(otherSession).cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("studyCourseId", courseId,
                                "model", "test", "question", "Tóm tắt toàn môn", "history", List.of()))))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(petChat).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("studyCourseId", courseId,
                                "courseId", courseId, "chapterId", chapterId,
                                "model", "test", "question", "Ôn tập", "history", List.of()))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/pet/chat").session(otherSession).cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("courseId", courseId, "chapterId", chapterId,
                                "model", "test", "question", "Hỏi bài", "history", List.of()))))
                .andExpect(status().isForbidden());
        String quizzes = "/api/v1/quizzes";
        String sourceUrl = quizzes + "/source?courseId=" + courseId + "&chapterId=" + chapterId;
        mockMvc.perform(get(sourceUrl).session(otherSession)).andExpect(status().isForbidden());
        mockMvc.perform(get(sourceUrl).session(ownerSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value(lectureV1.replace("\n", " ")));
        mockMvc.perform(post(quizzes + "/generate").session(otherSession).cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("chapterId", chapterId, "courseId", courseId,
                                "source", "Nội dung bài học", "model", "gemini-3.1-flash-lite", "count", 5))))
                .andExpect(status().isForbidden());
        var question = Map.of("prompt", "Chuẩn nào yêu cầu giá trị nguyên tố?", "options", List.of("1NF","2NF","3NF","4NF"),
                "correctIndex", 0, "explanation", "Theo định nghĩa chuẩn 1NF.", "quote", lectureV1.split("\n")[0]);
        String payload = objectMapper.writeValueAsString(Map.of("title", "Đề ôn", "chapterId", chapterId,
                "courseId", courseId, "draft", Map.of("questions", List.of(question))));
        mockMvc.perform(post(quizzes).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(payload.replace("Chuẩn 1NF:", "Nội dung sai:")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_QUOTE"));
        String duplicate = objectMapper.writeValueAsString(Map.of("title", "Đề trùng", "chapterId", chapterId,
                "courseId", courseId, "draft", Map.of("questions", List.of(question, question))));
        for (String invalid : List.of(duplicate, payload.replace("\"2NF\"", "\" 1nf \""))) {
            mockMvc.perform(post(quizzes).session(ownerSession).cookie(ownerCsrf.cookie())
                            .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DUPLICATE_QUESTION"));
        }
        mockMvc.perform(get(quizzes).session(ownerSession)).andExpect(jsonPath("$.length()").value(0));
        var savedQuiz = mockMvc.perform(post(quizzes).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated()).andReturn();
        String detailUrl = quizzes + "/" + objectMapper.readTree(savedQuiz.getResponse().getContentAsString()).get("id");
        mockMvc.perform(get(quizzes).session(ownerSession)).andExpect(jsonPath("$[0].count").value(1));
        mockMvc.perform(get(detailUrl).session(ownerSession))
                .andExpect(jsonPath("$.questions[0].prompt").value(question.get("prompt")))
                .andExpect(jsonPath("$.questions[0].options[0]").value("1NF"))
                .andExpect(jsonPath("$.questions[0].correctIndex").value(0))
                .andExpect(jsonPath("$.questions[0].explanation").value(question.get("explanation")))
                .andExpect(jsonPath("$.questions[0].quote").value(question.get("quote")));
        mockMvc.perform(get(detailUrl).session(otherSession)).andExpect(status().isNotFound());
        mockMvc.perform(get(quizzes).session(otherSession)).andExpect(jsonPath("$.length()").value(0));

        String historyUrl = quizzes + "/attempts";
        var practice = mockMvc.perform(get(detailUrl + "/practice").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0].options.length()").value(4))
                .andExpect(jsonPath("$.questions[0].correctIndex").doesNotExist())
                .andExpect(jsonPath("$.questions[0].explanation").doesNotExist())
                .andExpect(jsonPath("$.questions[0].quote").doesNotExist()).andReturn();
        mockMvc.perform(get(detailUrl + "/practice").session(otherSession)).andExpect(status().isNotFound());
        String submission = objectMapper.readTree(practice.getResponse().getContentAsString()).get("submissionId").asText();
        for (var invalid : List.of(List.of(4), List.of(-2), List.of(1, 2))) {
            mockMvc.perform(post(detailUrl + "/attempts").session(ownerSession).cookie(ownerCsrf.cookie())
                            .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("submissionId", submission, "answers", invalid))))
                    .andExpect(status().isBadRequest());
        }
        String correctAnswer = objectMapper.writeValueAsString(Map.of("submissionId", submission, "answers", List.of(0)));
        mockMvc.perform(post(detailUrl + "/attempts").session(otherSession).cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()).contentType(MediaType.APPLICATION_JSON).content(correctAnswer))
                .andExpect(status().isNotFound());
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post(detailUrl + "/attempts").session(ownerSession).cookie(ownerCsrf.cookie())
                            .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON).content(correctAnswer))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(10.0));
        }
        for (int answer : List.of(2, -1)) {
            mockMvc.perform(post(detailUrl + "/attempts").session(ownerSession).cookie(ownerCsrf.cookie())
                            .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("submissionId", java.util.UUID.randomUUID(),
                                    "answers", List.of(answer)))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(0.0));
        }
        mockMvc.perform(get("/api/v1/study-streak").session(ownerSession))
                .andExpect(jsonPath("$.current").value(1)).andExpect(jsonPath("$.lastSevenDays.length()").value(1));
        var history = mockMvc.perform(get(historyUrl).session(ownerSession))
                .andExpect(jsonPath("$.length()").value(3)).andReturn();
        var entries = objectMapper.readTree(history.getResponse().getContentAsString());
        for (int i = 0; i < 3; i++) {
            String resultUrl = historyUrl + "/" + entries.get(i).get("id");
            mockMvc.perform(get(resultUrl).session(ownerSession))
                    .andExpect(jsonPath("$.answers[0]").value(List.of(-1, 2, 0).get(i)))
                    .andExpect(jsonPath("$.questions[0].correctIndex").value(0));
            mockMvc.perform(get(resultUrl).session(otherSession)).andExpect(status().isNotFound());
        }
        mockMvc.perform(get(historyUrl).session(otherSession)).andExpect(jsonPath("$.length()").value(0));

        // 3. Reopen course detail & lecture -> persisted accurately
        mockMvc.perform(get("/api/v1/courses/{courseId}", courseId).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chapters[0].hasLecture").value(true))
                .andExpect(jsonPath("$.chapters[0].lectureCharCount").value(lectureV1.length()));

        mockMvc.perform(get("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lectureContent").value(lectureV1));

        // 4. Edit lecture content
        String lectureV2 = lectureV1 + "\nChuẩn 3NF: Không có phụ thuộc bắc cầu.";
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", lectureV2, "version", 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lectureContent").value(lectureV2))
                .andExpect(jsonPath("$.charCount").value(lectureV2.length()));

        // 5. Ownership isolation: other student cannot read or edit owner's lecture
        mockMvc.perform(get("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(otherSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(otherSession)
                        .cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0,\"lectureContent\":\"Ghi đè trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        // 6. Validation: reject > 500,000 characters
        String oversized = "a".repeat(500_001);
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", oversized, "version", 2))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // 7. Rich HTML XSS sanitization preserves formatting while stripping script/onclick
        String dirtyHtml = "<h2>Chuẩn hóa</h2><script>alert(1)</script><p onclick=\"evil()\"><strong>1NF</strong></p>";
        MvcResult sanitizedRes = mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", dirtyHtml, "version", 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(true))
                .andReturn();
        String savedHtml = objectMapper.readTree(sanitizedRes.getResponse().getContentAsString())
                .get("lectureContent").asText();
        assertThat(savedHtml).contains("<h2>Chuẩn hóa</h2>", "<strong>1NF</strong>");
        assertThat(savedHtml).doesNotContain("<script", "onclick");

        // 8. Upload valid PNG image -> owner can read with nosniff, intruder gets 403
        byte[] minimalPng = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        };
        MockMultipartFile pngFile = new MockMultipartFile("file", "diagram.png", "image/png", minimalPng);
        MvcResult imgRes = mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/images", courseId, chapterId)
                        .file(pngFile)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.url").isNotEmpty())
                .andReturn();
        String imgUrl = objectMapper.readTree(imgRes.getResponse().getContentAsString()).get("url").asText();

        mockMvc.perform(get(imgUrl).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        mockMvc.perform(get(imgUrl).session(otherSession))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        // 9. Reject spoofed non-image file & SSRF local URL import
        MockMultipartFile fakePng = new MockMultipartFile("file", "evil.png", "image/png", "<html>not-an-image</html>".getBytes());
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/images", courseId, chapterId)
                        .file(fakePng)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_IMAGE_TYPE"));

        mockMvc.perform(post("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/images/from-url", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"http://127.0.0.1:8080/internal.png\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BLOCKED_IMAGE_HOST"));

        // An abandoned upload and a saved image must have different lifetimes.
        MvcResult abandoned = mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/images", courseId, chapterId)
                        .file(pngFile).session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isCreated()).andReturn();
        long abandonedId = objectMapper.readTree(abandoned.getResponse().getContentAsString()).get("id").asLong();
        long savedId = objectMapper.readTree(imgRes.getResponse().getContentAsString()).get("id").asLong();
        String richText = "<p>A &amp; B &lt; C</p><img src=\"" + imgUrl + "\">";
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", richText, "version", 3))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lectureContent").value(richText));
        lectureImages.deleteUnusedBefore(Instant.now().minusSeconds(7 * 86400));
        assertThat(lectureImages.existsById(abandonedId)).isTrue();
        lectureImages.deleteUnusedBefore(Instant.now().plusSeconds(60));
        assertThat(lectureImages.existsById(abandonedId)).isFalse();
        assertThat(lectureImages.existsById(savedId)).isTrue();

        // 10. Clear lecture content resets hasLecture to false
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":4,\"lectureContent\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(false))
                .andExpect(jsonPath("$.lectureContent").value(""))
                .andExpect(jsonPath("$.charCount").value(0))
                .andExpect(jsonPath("$.lectureUpdatedAt").doesNotExist());

        String lessons = "/api/v1/courses/" + courseId + "/chapters";
        long copyId = responseId(sendJson(lessons, ownerSession, ownerCsrf, Map.of("name", "Bản sao ảnh")).andReturn());
        jdbc.update("update chapters set lecture_content=? where id=?", richText, copyId);
        mockMvc.perform(delete(lessons + "/" + copyId).session(ownerSession).cookie(ownerCsrf.cookie())
                .header("X-XSRF-TOKEN", ownerCsrf.token())).andExpect(status().isNoContent());
        lectureImages.deleteUnusedBefore(Instant.now().plusSeconds(60));
        assertThat(lectureImages.existsById(savedId)).isTrue();
        jdbc.update("delete from chapters where id=?", copyId);
        lectureImages.deleteUnusedBefore(Instant.now().plusSeconds(60));
        assertThat(lectureImages.existsById(savedId)).isFalse();

        // 11. T08 Document Extraction: TXT (UTF-8 BOM + Vietnamese)
        byte[] txtBytes = ("\uFEFFChuẩn hóa cơ sở dữ liệu\n\nGiúp giảm dư thừa dữ liệu và tránh dị thường cập nhật.")
                .getBytes(StandardCharsets.UTF_8);
        MockMultipartFile txtFile = new MockMultipartFile("file", "bai-giang.txt", "text/plain", txtBytes);
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(txtFile)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("TXT"))
                .andExpect(jsonPath("$.possiblyScanned").value(false))
                .andExpect(jsonPath("$.extractedText").value(org.hamcrest.Matchers.containsString("Chuẩn hóa cơ sở dữ liệu")))
                .andExpect(jsonPath("$.extractedHtml").value(org.hamcrest.Matchers.containsString("<p>Chuẩn hóa cơ sở dữ liệu</p>")));

        int maxBytes = 10 * 1024 * 1024;
        byte[] atLimit = new byte[maxBytes];
        java.util.Arrays.fill(atLimit, (byte) 'a');
        String extractPath = "/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document";
        mockMvc.perform(multipart(extractPath, courseId, chapterId)
                        .file(new MockMultipartFile("file", "limit.txt", "text/plain", atLimit))
                        .session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sizeBytes").value(maxBytes));
        mockMvc.perform(multipart(extractPath, courseId, chapterId)
                        .file(new MockMultipartFile("file", "large.txt", "text/plain", new byte[maxBytes + 1]))
                        .session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOCUMENT_TOO_LARGE"));

        // 12. T08 Document Extraction: DOCX (real ZIP with word/document.xml)
        ByteArrayOutputStream docxOut = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(docxOut)) {
            zos.putNextEntry(new ZipEntry("word/document.xml"));
            String xml = """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                      <w:body>
                        <w:p><w:r><w:t>Chương 1: Khóa chính và khóa ngoại</w:t></w:r></w:p>
                        <w:p><w:r><w:t>Khóa chính xác định duy nhất mỗi bộ trong quan hệ.</w:t></w:r></w:p>
                      </w:body>
                    </w:document>
                    """;
            zos.write(xml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        MockMultipartFile docxFile = new MockMultipartFile(
                "file",
                "slide-chuong1.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxOut.toByteArray()
        );
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(docxFile)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("DOCX"))
                .andExpect(jsonPath("$.possiblyScanned").value(false))
                .andExpect(jsonPath("$.extractedText").value(org.hamcrest.Matchers.containsString("Khóa chính và khóa ngoại")));

        // 13. T08 Document Extraction: Text PDF (real PDFBox document)
        ByteArrayOutputStream pdfOut = new ByteArrayOutputStream();
        try (PDDocument pdfDoc = new PDDocument()) {
            PDPage page = new PDPage();
            pdfDoc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(pdfDoc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Database Normalization 1NF 2NF 3NF BCNF Lecture Notes For Exam Preparation");
                cs.endText();
            }
            pdfDoc.save(pdfOut);
        }
        MockMultipartFile pdfFile = new MockMultipartFile("file", "lecture.pdf", "application/pdf", pdfOut.toByteArray());
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(pdfFile)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("PDF"))
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.possiblyScanned").value(false))
                .andExpect(jsonPath("$.extractedText").value(org.hamcrest.Matchers.containsString("Database Normalization")));

        // 14. T08 Document Extraction: Blank/Scanned PDF triggers possiblyScanned warning (R07)
        ByteArrayOutputStream scannedPdfOut = new ByteArrayOutputStream();
        try (PDDocument blankPdf = new PDDocument()) {
            blankPdf.addPage(new PDPage());
            blankPdf.save(scannedPdfOut);
        }
        MockMultipartFile scannedPdf = new MockMultipartFile("file", "scan.pdf", "application/pdf", scannedPdfOut.toByteArray());
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(scannedPdf)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileType").value("PDF"))
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.possiblyScanned").value(true))
                .andExpect(jsonPath("$.warning").isNotEmpty());

        // 15. T08 Security: spoofed PDF rejected + other student blocked with 403
        MockMultipartFile fakePdf = new MockMultipartFile("file", "fake.pdf", "application/pdf", "not-a-pdf".getBytes());
        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(fakePdf)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_DOCUMENT_TYPE"));

        mockMvc.perform(multipart("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document", courseId, chapterId)
                        .file(txtFile)
                        .session(otherSession)
                        .cookie(otherCsrf.cookie())
                        .header("X-XSRF-TOKEN", otherCsrf.token()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));
    }
    private org.springframework.test.web.servlet.ResultActions sendJson(String url, MockHttpSession session,
            CsrfContext csrf, Object payload) throws Exception {
        return mockMvc.perform(post(url).session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(payload)));
    }

    private long verifyBank(long cohortId, MockHttpSession owner, CsrfContext ownerCsrf, MockHttpSession member, CsrfContext csrf,
                            MockHttpSession admin, CsrfContext adminCsrf) throws Exception {
        String bank = "/api/v1/cohorts/" + cohortId + "/bank";
        String submit = bank + "/contributions";
        String body = """
                {"chapter":"  Cơ   sở dữ liệu ","status":"PUBLISHED","question":{"prompt":"SQL dùng để làm gì?",
                "options":["Truy vấn","Vẽ hình","Ghi âm","Nén tệp"],"correctIndex":0,
                "explanation":"SQL dùng để truy vấn.","quote":"Giáo trình hệ cơ sở dữ liệu, trang 14"}}
                """;
        mockMvc.perform(get(bank)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/cohorts/99999999/bank/contributions").session(member)
                .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(post(submit).session(member).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        for (String invalid : List.of(body.replace("Nén tệp", " truy   vấn "), body.replace("Nén tệp", " "),
                body.replace(":0,", ":4,"), body.replace("Giáo trình hệ cơ sở dữ liệu, trang 14", ""))) {
            mockMvc.perform(post(submit).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                    .contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isBadRequest());
        }
        var res = mockMvc.perform(post(submit).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.chapter").value("Cơ sở dữ liệu"))
                .andReturn();
        String key = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();
        mockMvc.perform(post(submit).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mockMvc.perform(get(submit).session(member)).andExpect(jsonPath("$[0].status").value("PENDING"));
        mockMvc.perform(get(submit).session(owner)).andExpect(jsonPath("$.length()").value(0));
        var course = mockMvc.perform(post("/api/v1/courses").session(member)
                .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bài tập lớp\"}")).andExpect(status().isCreated()).andReturn();
        long courseId = objectMapper.readTree(course.getResponse().getContentAsString()).get("id").asLong();
        String chapters = "/api/v1/courses/" + courseId + "/chapters";
        var lesson = mockMvc.perform(post(chapters).session(member)
                .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bài tập SQL\"}")).andExpect(status().isCreated()).andReturn();
        long lessonId = objectMapper.readTree(lesson.getResponse().getContentAsString()).get("id").asLong();
        String quote = "Truy vấn dữ liệu từ nhiều bảng bằng SQL.";
        mockMvc.perform(put(chapters + "/" + lessonId + "/lecture").session(member)
                .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("lectureContent", quote, "version", 0)))).andExpect(status().isOk());
        var ai = objectMapper.readTree(body);
        ((com.fasterxml.jackson.databind.node.ObjectNode) ai).putObject("lecture")
                .put("courseId", courseId).put("chapterId", lessonId);
        var aiQuestion = (com.fasterxml.jackson.databind.node.ObjectNode) ai.get("question");
        aiQuestion.put("prompt", "Ngôn ngữ nào được dùng trong bài?");
        mockMvc.perform(post(submit).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(ai.toString())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_QUOTE"));
        aiQuestion.put("quote", quote);
        mockMvc.perform(post(submit).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(ai.toString())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
        mockMvc.perform(get(submit).session(member)).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get(bank).session(owner)).andExpect(jsonPath("$.sets.length()").value(0));
        String open = bank + "/sets/" + key;
        mockMvc.perform(post(open).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNotFound());
        String review = bank + "/review";
        mockMvc.perform(get(review).session(member)).andExpect(status().isForbidden());
        mockMvc.perform(get(review).session(admin)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/bank/review").session(admin))
                .andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get("/api/v1/admin/overview").session(admin))
                .andExpect(jsonPath("$.moderation.pending").value(0));
        var queue = mockMvc.perform(get(review).session(owner).param("search", "cơ sở dữ liệu"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].questions[0].correctIndex").value(0))
                .andExpect(jsonPath("$.items[1].origin").value("AI"))
                .andExpect(jsonPath("$.items[1].questions[0].quote").value(quote)).andReturn();
        long aiId = objectMapper.readTree(queue.getResponse().getContentAsString()).at("/items/1/id").asLong();
        var publish = Map.of("decision", "PUBLISH", "revision", 0);
        sendJson(review + "/" + key, admin, adminCsrf, publish).andExpect(status().isForbidden());
        sendJson("/api/v1/admin/bank/review/" + key, admin, adminCsrf, publish).andExpect(status().isNotFound());
        sendJson(review + "/" + key, member, csrf, publish).andExpect(status().isForbidden());
        mockMvc.perform(post(review + "/" + key).session(owner).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(publish))).andExpect(status().isForbidden());
        sendJson(review + "/" + aiId, owner, ownerCsrf, Map.of("decision", "REQUEST_CHANGES", "revision", 0,
                "feedback", "  ")).andExpect(status().isBadRequest());
        sendJson(review + "/" + aiId, owner, ownerCsrf, Map.of("decision", "REQUEST_CHANGES", "revision", 0,
                "feedback", "Sửa lời giải")).andExpect(status().isNoContent());
        mockMvc.perform(get(submit).session(member)).andExpect(jsonPath("$[0].feedback").value("Sửa lời giải"))
                .andExpect(jsonPath("$[0].status").value("NEEDS_REVISION"));
        mockMvc.perform(get(submit).session(owner)).andExpect(jsonPath("$.length()").value(0));
        aiQuestion.put("explanation", "Bài dùng ngôn ngữ SQL để truy vấn.");
        var revised = Map.of("revision", 0, "chapter", "Cơ sở dữ liệu", "question", aiQuestion);
        mockMvc.perform(put(submit + "/" + aiId).session(owner).cookie(ownerCsrf.cookie())
                .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(revised))).andExpect(status().isNotFound());
        mockMvc.perform(put(submit + "/" + aiId).session(member).cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token()).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsBytes(revised))).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.revision").value(1));
        sendJson(review + "/" + aiId, owner, ownerCsrf, publish).andExpect(status().isConflict());
        sendJson(review + "/" + key, owner, ownerCsrf, publish).andExpect(status().isNoContent());
        sendJson(review + "/" + key, owner, ownerCsrf, publish).andExpect(status().isConflict());
        mockMvc.perform(get(bank).session(owner).param("chapter", "Khác")).andExpect(jsonPath("$.sets.length()").value(0));
        mockMvc.perform(get(bank).session(owner).param("chapter", "cơ sở dữ liệu"))
                .andExpect(jsonPath("$.sets[0].key").value(key)).andExpect(jsonPath("$.sets[0].count").value(1));
        var started = mockMvc.perform(post(open).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk()).andReturn();
        long id = objectMapper.readTree(started.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post(open).session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(jsonPath("$.id").value((int) id));
        sendJson("/api/v1/community/submissions", member, csrf, Map.of("quizId", id, "confirmed", true))
                .andExpect(status().isNotFound());
        String quiz = "/api/v1/quizzes/" + id;
        mockMvc.perform(get("/api/v1/quizzes").session(member)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(quiz).session(member)).andExpect(status().isNotFound());
        mockMvc.perform(get(quiz + "/practice").session(owner)).andExpect(status().isNotFound());
        var practice = mockMvc.perform(get(quiz + "/practice").session(member))
                .andExpect(jsonPath("$.questions[0].correctIndex").doesNotExist()).andReturn();
        var token = objectMapper.readTree(practice.getResponse().getContentAsString()).get("submissionId").asText();
        mockMvc.perform(post(quiz + "/attempts").session(member).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("submissionId", token, "answers", List.of(0)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correctCount").value(1));
        mockMvc.perform(get("/api/v1/quizzes/attempts").session(member)).andExpect(jsonPath("$.length()").value(1));
        String reports = bank + "/reports";
        String issue = bank + "/quizzes/" + id + "/questions/0/reports";
        var reason = Map.of("reason", "Kiểm tra lại đáp án và lời giải");
        mockMvc.perform(get(reports).session(member)).andExpect(status().isForbidden());
        sendJson(issue, owner, ownerCsrf, reason).andExpect(status().isNotFound());
        sendJson(issue, member, csrf, Map.of("reason", " ")).andExpect(status().isBadRequest());
        sendJson(issue, member, csrf, reason).andExpect(status().isCreated());
        mockMvc.perform(get(quiz + "/practice").session(member))
                .andExpect(jsonPath("$.questionStates[0]").value("REPORTED"));
        sendJson(issue, member, csrf, reason).andExpect(status().isConflict());
        long first = firstReport(owner, reports, 1);
        var other = sendJson(open, owner, ownerCsrf, Map.of()).andExpect(status().isOk()).andReturn();
        long otherId = objectMapper.readTree(other.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(get("/api/v1/quizzes/" + otherId + "/practice").session(owner))
                .andExpect(jsonPath("$.questionStates[0]").value("AVAILABLE"));
        sendJson(bank + "/quizzes/" + otherId + "/questions/0/reports", owner, ownerCsrf, reason)
                .andExpect(status().isCreated());
        String resolve = reports + "/" + key;
        sendJson(resolve, owner, ownerCsrf, Map.of("resolution", "HIDE", "revision", 0, "latestReportId", first))
                .andExpect(status().isConflict());
        long latest = firstReport(owner, reports, 2);
        mockMvc.perform(get("/api/v1/admin/overview").session(admin))
                .andExpect(jsonPath("$.moderation.reports").value(0));
        mockMvc.perform(get("/api/v1/admin/bank/reports").session(admin)).andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get(reports).session(admin)).andExpect(status().isForbidden());
        sendJson("/api/v1/admin/bank/reports/" + key, admin, adminCsrf, Map.of("resolution", "HIDE",
                "revision", 0, "latestReportId", latest)).andExpect(status().isNotFound());
        var corrected = (com.fasterxml.jackson.databind.node.ObjectNode) objectMapper.readTree(body).get("question");
        corrected.put("correctIndex", 1);
        corrected.putArray("options").add("Vẽ hình").add("Truy vấn").add("Ghi âm").add("Nén tệp");
        var edit = Map.of("resolution", "EDIT", "revision", 0, "latestReportId", latest, "question", corrected);
        sendJson(resolve, owner, ownerCsrf, edit).andExpect(status().isNoContent());
        sendJson(resolve, owner, ownerCsrf, edit).andExpect(status().isConflict());
        mockMvc.perform(get(reports + "/history").session(owner)).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].resolution").value("EDIT"));
        mockMvc.perform(get(reports).session(owner)).andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get("/api/v1/admin/bank/reports/history").session(admin))
                .andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get(quiz + "/practice").session(member)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BANK_SET_WITHDRAWN"));
        sendJson(quiz + "/attempts", member, csrf, Map.of("submissionId", java.util.UUID.randomUUID(),
                "answers", List.of(1))).andExpect(status().isNotFound());
        var history = mockMvc.perform(get("/api/v1/quizzes/attempts").session(member)).andReturn();
        assertThat(objectMapper.readTree(history.getResponse().getContentAsString()).at("/0/canRetry").asBoolean(true)).isFalse();
        long attempt = objectMapper.readTree(history.getResponse().getContentAsString()).at("/0/id").asLong();
        mockMvc.perform(get("/api/v1/quizzes/attempts/" + attempt).session(member))
                .andExpect(jsonPath("$.questions[0].correctIndex").value(0))
                .andExpect(jsonPath("$.questionStates[0]").value("WITHDRAWN"))
                .andExpect(jsonPath("$.attempt.canRetry").value(false))
                .andExpect(jsonPath("$.attempt.correctCount").value(1));
        sendJson(issue, member, csrf, reason).andExpect(status().isConflict());
        sendJson(open, member, csrf, Map.of()).andExpect(status().isNotFound());
        var fresh = sendJson(open + ".1", member, csrf, Map.of()).andExpect(status().isOk()).andReturn();
        long newId = objectMapper.readTree(fresh.getResponse().getContentAsString()).get("id").asLong();
        assertThat(newId).isNotEqualTo(id);
        sendJson("/api/v1/quizzes/" + newId + "/attempts", member, csrf, Map.of("submissionId",
                java.util.UUID.randomUUID(), "answers", List.of(1))).andExpect(jsonPath("$.correctCount").value(1));
        sendJson(bank + "/quizzes/" + newId + "/questions/0/reports", member, csrf, reason)
                .andExpect(status().isCreated());
        sendJson(resolve, owner, ownerCsrf, Map.of("resolution", "HIDE", "revision", 1,
                "latestReportId", firstReport(owner, reports, 1))).andExpect(status().isNoContent());
        mockMvc.perform(get(bank).session(owner)).andExpect(jsonPath("$.sets.length()").value(0));
        mockMvc.perform(get("/api/v1/quizzes/" + newId + "/practice").session(member))
                .andExpect(jsonPath("$.code").value("BANK_SET_WITHDRAWN"));
        var second = aiQuestion.deepCopy();
        second.put("prompt", "Từ khóa nào dùng để đọc dữ liệu?");
        var saved = sendJson("/api/v1/quizzes", member, csrf, Map.of("title", "Ôn tập SQL",
                "courseId", courseId, "chapterId", lessonId, "draft", Map.of("questions", List.of(aiQuestion, second))))
                .andExpect(status().isCreated()).andReturn();
        long personalId = objectMapper.readTree(saved.getResponse().getContentAsString()).get("id").asLong();
        verifyCommunity(personalId, owner, ownerCsrf, member, csrf, admin, adminCsrf, bank);
        return newId;
    }

    private void verifyCommunity(long source, MockHttpSession learner, CsrfContext learnerCsrf,
            MockHttpSession author, CsrfContext csrf, MockHttpSession admin, CsrfContext adminCsrf, String privateBank)
            throws Exception {
        String community = "/api/v1/community";
        String share = community + "/submissions";
        String sets = community + "/sets";
        String adminBank = "/api/v1/admin/bank";
        var request = Map.of("quizId", source, "confirmed", true);
        mockMvc.perform(get(sets)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(sets).session(admin)).andExpect(status().isForbidden());
        sendJson(share, author, csrf, Map.of("quizId", source)).andExpect(status().isBadRequest());
        sendJson(share, learner, learnerCsrf, request).andExpect(status().isNotFound());
        sendJson(share, author, csrf, Map.of("quizId", source, "confirmed", false)).andExpect(status().isBadRequest());
        var receipt = sendJson(share, author, csrf, request).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andReturn();
        long set = objectMapper.readTree(receipt.getResponse().getContentAsString()).get("id").asLong();
        sendJson(share, author, csrf, request).andExpect(status().isConflict());
        mockMvc.perform(get(share).session(learner)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(sets).session(learner)).andExpect(jsonPath("$.total").value(0));
        String open = sets + "/" + set + "/open";
        mockMvc.perform(get(sets + "/" + set).session(learner)).andExpect(status().isNotFound());
        sendJson(open, learner, learnerCsrf, Map.of()).andExpect(status().isNotFound());
        mockMvc.perform(get(adminBank + "/review").session(admin))
                .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].questions.length()").value(2));
        String review = adminBank + "/review/" + set;
        var publish = Map.of("decision", "PUBLISH", "revision", 0);
        sendJson(review, learner, learnerCsrf, publish).andExpect(status().isForbidden());
        sendJson(review, admin, adminCsrf, Map.of("decision", "REQUEST_CHANGES",
                "revision", 0, "feedback", "Sửa lại tiêu đề")).andExpect(status().isNoContent());
        var mine = mockMvc.perform(get(share).session(author)).andExpect(jsonPath("$[0].feedback").value("Sửa lại tiêu đề"))
                .andReturn();
        var edited = objectMapper.readTree(mine.getResponse().getContentAsString()).at("/0/editable");
        var duplicate = Map.of("revision", 0, "title", "SQL căn bản",
                "draft", Map.of("questions", List.of(edited.get(0), edited.get(0))));
        mockMvc.perform(put(share + "/" + set).session(author).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(duplicate)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("DUPLICATE_QUESTION"));
        var revision = Map.of("revision", 0, "title", "SQL căn bản", "draft", Map.of("questions", edited));
        mockMvc.perform(put(share + "/" + set).session(author).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(revision)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
        sendJson(review, admin, adminCsrf, publish).andExpect(status().isConflict());
        sendJson(review, admin, adminCsrf, Map.of("decision", "PUBLISH", "revision", 1))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(sets).session(learner)).andExpect(jsonPath("$.items[0].count").value(2))
                .andExpect(jsonPath("$.items[0].title").value("SQL căn bản"))
                .andExpect(jsonPath("$.items[0].quizId").doesNotExist());
        mockMvc.perform(get(sets + "/" + set).session(learner)).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/v1/quizzes/" + source).session(author))
                .andExpect(jsonPath("$.quiz.title").value("Ôn tập SQL"));
        mockMvc.perform(get("/api/v1/quizzes/" + source).session(learner)).andExpect(status().isNotFound());
        mockMvc.perform(get(privateBank).session(learner)).andExpect(jsonPath("$.sets.length()").value(0));
        var copy = sendJson(open, learner, learnerCsrf, Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.community").value(true)).andReturn();
        long id = objectMapper.readTree(copy.getResponse().getContentAsString()).get("id").asLong();
        sendJson(share, learner, learnerCsrf, Map.of("quizId", id, "confirmed", true)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/quizzes").session(learner)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/quizzes/" + id + "/practice").session(learner))
                .andExpect(jsonPath("$.questions[0].correctIndex").doesNotExist());
        sendJson("/api/v1/quizzes/" + id + "/attempts", learner, learnerCsrf,
                Map.of("submissionId", java.util.UUID.randomUUID(), "answers", List.of(0, 0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.correctCount").value(2));
        String path = "/quizzes/" + id + "/questions/0/reports";
        var reason = Map.of("reason", "Xem lại ví dụ");
        sendJson(privateBank + path, learner, learnerCsrf, reason).andExpect(status().isNotFound());
        sendJson(community + path, learner, learnerCsrf, reason).andExpect(status().isCreated());
        mockMvc.perform(get(privateBank + "/reports").session(learner)).andExpect(jsonPath("$.total").value(0));
        var issue = mockMvc.perform(get(adminBank + "/reports").session(admin)).andExpect(jsonPath("$.total").value(1))
                .andReturn();
        var item = objectMapper.readTree(issue.getResponse().getContentAsString()).at("/items/0");
        var correction = (com.fasterxml.jackson.databind.node.ObjectNode) edited.get(0).deepCopy();
        correction.put("explanation", "Đã đối chiếu lại bài học.");
        var answer = Map.of("resolution", "EDIT", "question", correction, "revision", item.get("revision").asInt(),
                "latestReportId", item.at("/reports/0/id").asLong());
        sendJson(privateBank + "/reports/" + item.get("id"), learner, learnerCsrf, answer)
                .andExpect(status().isNotFound());
        sendJson(adminBank + "/reports/" + item.get("id"), admin, adminCsrf, answer).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/admin/audit").session(admin))
                .andExpect(jsonPath("$[0].action").value("EDIT")).andExpect(jsonPath("$[1].action").value("PUBLISH"));
        mockMvc.perform(get(adminBank + "/reports/history").session(admin)).andExpect(jsonPath("$.total").value(1));
    }

    private void verifyDraftsAndTrash(MockHttpSession owner, CsrfContext csrf, MockHttpSession other,
            CsrfContext peer, long courseId, long chapterId) throws Exception {
        mockMvc.perform(get("/api/v1/quizzes/quota").session(owner))
                .andExpect(jsonPath("$.limit").value(50)).andExpect(jsonPath("$.remaining").value(50));
        var courses = "/api/v1/courses/";
        var course = courses + courseId;
        var trash = courses + "trash";
        long ownerId = jdbc.queryForObject("select owner_id from courses where id=?", Long.class, courseId);
        long sessionId = jdbc.queryForObject("select session_id from chapters where id=?", Long.class, chapterId);
        var lessons = course + "/chapters";
        long lesson = responseId(sendJson(lessons, owner, csrf, Map.of("name", "Bài tạm")).andReturn());
        var path = lessons + "/" + lesson;
        for (String resource : List.of(course, lessons, path + "/lecture")) {
            mockMvc.perform(get(resource).session(other)).andExpect(status().isForbidden());
        }
        for (String resource : List.of(course, course + "/sessions/" + sessionId, path)) {
            mockMvc.perform(delete(resource).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token()))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch(resource).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token())
                    .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of("name", "Khác"))))
                    .andExpect(status().isForbidden());
        }
        sendJson(course + "/sessions", other, peer, Map.of("name", "Buổi khác")).andExpect(status().isForbidden());
        sendJson(lessons, other, peer, Map.of("name", "Bài khác")).andExpect(status().isForbidden());
        var lecture = path + "/lecture";
        for (String suffix : List.of("/images", "/extract-document")) {
            mockMvc.perform(multipart(lecture + suffix).file(new MockMultipartFile(
                    "file", "lesson.txt", "text/plain", new byte[]{65})).session(other)
                    .cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token())).andExpect(status().isForbidden());
        }
        sendJson(lecture + "/images/from-url", other, peer, Map.of("url", "https://example.org/image.png"))
                .andExpect(status().isForbidden());
        var draft = Map.of("version", 0, "lectureContent", "Bản mới", "autoSave", true);
        mockMvc.perform(put(lecture).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(draft)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(put(lecture).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(
                        Map.of("version", 0, "lectureContent", "Tab cũ")))).andExpect(status().isConflict());
        mockMvc.perform(get(lecture).session(owner)).andExpect(jsonPath("$.lectureContent").value("Bản mới"));
        var question = Map.of("prompt", "Chọn A?", "options", List.of("A", "B", "C", "D"), "correctIndex", 0);
        var second = Map.of("prompt", "Chọn B?", "options", List.of("A", "B", "C", "D"), "correctIndex", 1);
        String base = "/api/v1/quizzes/";
        long quizId = responseId(sendJson(base + "manual", owner, csrf, Map.of("title", "Đề lưu",
                "draft", Map.of("questions", List.of(question, second)))).andExpect(status().isCreated()).andReturn());
        String practice = base + quizId + "/practice";
        var id = java.util.UUID.randomUUID();
        byte[] body = objectMapper.writeValueAsBytes(Map.of("submissionId", id, "currentIndex", 1, "answers", List.of(0,-1)));
        mockMvc.perform(put(practice).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNotFound());
        mockMvc.perform(put(practice).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isNoContent());
        mockMvc.perform(get(practice).session(owner)).andExpect(jsonPath("$.submissionId").value(id.toString()))
                .andExpect(jsonPath("$.draft.currentIndex").value(1)).andExpect(jsonPath("$.draft.answers[0]").value(0));
        mockMvc.perform(get("/api/v1/study-streak").session(owner)).andExpect(jsonPath("$.current").value(0));
        sendJson(base + quizId + "/attempts", owner, csrf, Map.of("submissionId", id, "answers", List.of(-1,-1)))
                .andExpect(status().isOk());
        mockMvc.perform(put(practice).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mockMvc.perform(get(practice).session(owner)).andExpect(jsonPath("$.draft").doesNotExist());

        mockMvc.perform(delete(path).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());
        jdbc.update("delete from personal_quizzes where id=?", quizId);
        chapterService.readStudyLessons(ownerId, courseId, row -> assertThat(row.chapterName()).isNotEqualTo("Bài tạm"));
        mockMvc.perform(delete(course).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(trash).session(owner)).andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get(trash).session(other)).andExpect(jsonPath("$.length()").value(0));
        String restore = trash + "/COURSE/" + courseId + "/restore";
        sendJson(restore, other, peer, Map.of()).andExpect(status().isNotFound());
        sendJson(trash + "/CHAPTER/" + lesson + "/restore", owner, csrf, Map.of()).andExpect(status().isConflict());
        sendJson(restore, owner, csrf, Map.of()).andExpect(status().isNoContent());
        mockMvc.perform(get(course).session(owner)).andExpect(jsonPath("$.sessions[0].id").value(sessionId))
                .andExpect(jsonPath("$.chapters.length()").value(1)).andExpect(jsonPath("$.chapters[0].id").value(chapterId));
        sendJson(trash + "/CHAPTER/" + lesson + "/restore", owner, csrf, Map.of()).andExpect(status().isNoContent());
        mockMvc.perform(get(lecture).session(owner)).andExpect(jsonPath("$.lectureContent").value("Bản mới"));
        mockMvc.perform(delete(path).session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()));
        trashService.purge();
        assertThat(jdbc.queryForObject("select count(*) from chapters where id=?", Integer.class, lesson)).isEqualTo(1);
        jdbc.update("update chapters set deleted_at=? where id=?", java.sql.Timestamp.from(Instant.now().minusSeconds(31*86400)), lesson);
        sendJson(trash + "/CHAPTER/" + lesson + "/restore", owner, csrf, Map.of()).andExpect(status().isNotFound());
        trashService.purge();
        assertThat(jdbc.queryForObject("select count(*) from chapters where id=?", Integer.class, lesson)).isZero();
    }

    private void verifyPersonalVersions(MockHttpSession owner, CsrfContext token, MockHttpSession other,
            CsrfContext peer, MockHttpSession admin, CsrfContext adminToken) throws Exception {
        String quizzes = "/api/v1/quizzes/";
        String share = "/api/v1/community/submissions";
        String sets = "/api/v1/community/sets/";
        String review = "/api/v1/admin/bank/review/";
        var publish = Map.of("decision", "PUBLISH", "revision", 0);
        var question = Map.of("prompt", "Một cộng một?", "options", List.of("2", "3", "4", "5"), "correctIndex", 0);
        var manual = Map.of("title", "Đề gốc", "draft", Map.of("questions", List.of(question)));
        var invalid = Map.of("prompt", "Sai", "options", List.of("A", "B", "C"), "correctIndex", 4);
        sendJson(quizzes + "manual", owner, token, Map.of("title", "Sai", "draft", Map.of("questions", List.of(invalid))))
                .andExpect(status().isBadRequest());
        long first = responseId(sendJson(quizzes + "manual", owner, token, manual).andExpect(status().isCreated()).andReturn());
        long attempt = responseId(sendJson(quizzes + first + "/attempts", owner, token,
                Map.of("submissionId", java.util.UUID.randomUUID(), "answers", List.of(0))).andExpect(status().isOk()).andReturn());
        long live = responseId(sendJson(share, owner, token, Map.of("quizId", first, "confirmed", true)).andReturn());
        sendJson(review + live, admin, adminToken, publish).andExpect(status().isNoContent());
        verifyManualReport(live, other, peer, admin, adminToken);
        var extra = Map.of("prompt", "Hai cộng hai?", "options", List.of("0", "4", "5", "6"), "correctIndex", 1,
                "explanation", "Bằng bốn");
        var update = objectMapper.writeValueAsBytes(Map.of("title", "Đề mới", "draft", Map.of("questions", List.of(extra, question))));
        mockMvc.perform(put(quizzes + first).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token())
                .contentType(MediaType.APPLICATION_JSON).content(update)).andExpect(status().isNotFound());
        mockMvc.perform(delete(quizzes + first).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token()))
                .andExpect(status().isNotFound());
        long next = responseId(mockMvc.perform(put(quizzes + first).session(owner).cookie(token.cookie())
                .header("X-XSRF-TOKEN", token.token()).contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.count").value(2)).andReturn());
        mockMvc.perform(get(quizzes + first + "/practice").session(owner)).andExpect(status().isNotFound());
        long pending = responseId(sendJson(share, owner, token, Map.of("quizId", next, "confirmed", true)).andReturn());
        mockMvc.perform(get(sets + live).session(other)).andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get(sets + pending).session(other)).andExpect(status().isNotFound());
        sendJson(review + pending, admin, adminToken, publish).andExpect(status().isNoContent());
        mockMvc.perform(get(sets + live).session(other)).andExpect(status().isNotFound());
        mockMvc.perform(get(sets + pending).session(other)).andExpect(jsonPath("$[0].correctIndex").value(1));
        mockMvc.perform(delete(share + "/" + pending).session(other).cookie(peer.cookie()).header("X-XSRF-TOKEN", peer.token()))
                .andExpect(status().isNotFound());
        long latest = responseId(sendJson(quizzes + next + "/attempts", owner, token,
                Map.of("submissionId", java.util.UUID.randomUUID(), "answers", List.of(1, 0))).andReturn());
        mockMvc.perform(delete(quizzes + next).session(owner).cookie(token.cookie()).header("X-XSRF-TOKEN", token.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(quizzes + next).session(owner)).andExpect(status().isNotFound());
        mockMvc.perform(get(sets + pending).session(other)).andExpect(status().isOk());
        mockMvc.perform(delete(share + "/" + pending).session(owner).cookie(token.cookie()).header("X-XSRF-TOKEN", token.token()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(sets + pending).session(other)).andExpect(status().isNotFound());
        mockMvc.perform(get(quizzes + "attempts/" + attempt).session(owner))
                .andExpect(jsonPath("$.attempt.quiz.title").value("Đề gốc")).andExpect(jsonPath("$.attempt.score").value(10))
                .andExpect(jsonPath("$.questions[0].correctIndex").value(0)).andExpect(jsonPath("$.attempt.canRetry").value(false));
        mockMvc.perform(get(quizzes + "attempts/" + latest).session(owner))
                .andExpect(jsonPath("$.questions[0].explanation").value("Bằng bốn")).andExpect(jsonPath("$.attempt.score").value(10));
    }

    private void verifyPasskeyOptions(MockHttpSession admin, CsrfContext csrf) throws Exception {
        String path = "/api/v1/admin/passkeys";
        mockMvc.perform(get(path).session(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post(path + "/options").session(admin)).andExpect(status().isForbidden());
        var result = sendJson(path + "/options", admin, csrf, Map.of()).andExpect(status().isOk()).andReturn();
        var json = objectMapper.readTree(result.getResponse().getContentAsByteArray()).get("json").asText();
        var options = objectMapper.readTree(json).get("publicKey");
        assertThat(options.at("/rp/id").asText()).isEqualTo("localhost");
        assertThat(options.at("/authenticatorSelection/userVerification").asText()).isEqualTo("required");
        assertThat(options.at("/hints/0").asText()).isEqualTo("hybrid");
        assertThat(options.at("/user/id").asText()).isNotBlank();
        sendJson(path, admin, csrf, Map.of("credential", "{}", "code", "invalid"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(path).session(admin)).andExpect(jsonPath("$.length()").value(0));
    }

    private void verifyManualReport(long live, MockHttpSession learner, CsrfContext csrf,
                                    MockHttpSession admin, CsrfContext adminToken) throws Exception {
        String set = "/api/v1/community/sets/" + live;
        String reports = "/api/v1/admin/bank/reports";
        long quiz = responseId(sendJson(set + "/open", learner, csrf, Map.of()).andExpect(status().isOk()).andReturn());
        long attempt = responseId(sendJson("/api/v1/quizzes/" + quiz + "/attempts", learner, csrf,
                Map.of("submissionId", java.util.UUID.randomUUID(), "answers", List.of(0))).andReturn());
        sendJson("/api/v1/community/quizzes/" + quiz + "/questions/0/reports", learner, csrf,
                Map.of("reason", "Hãy kiểm tra lại phép tính.")).andExpect(status().isCreated());
        var queue = mockMvc.perform(get(reports).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1)).andReturn();
        var item = objectMapper.readTree(queue.getResponse().getContentAsByteArray()).at("/items/0");
        String endpoint = reports + "/" + item.get("id").asLong();
        var edit = new java.util.HashMap<String,Object>();
        edit.put("resolution", "EDIT");
        edit.put("revision", item.get("revision").asInt());
        edit.put("latestReportId", item.at("/reports/0/id").asLong());
        edit.put("question", Map.of("prompt", "Một cộng hai?", "options", List.of("2", "3", "3", "5"), "correctIndex", 1));
        sendJson(endpoint, admin, adminToken, edit).andExpect(status().isBadRequest());
        edit.put("question", Map.of("prompt", "Một cộng hai?", "options", List.of("2", "3", "4", "5"),
                "correctIndex", 1, "quote", "ngắn"));
        sendJson(endpoint, admin, adminToken, edit).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_QUOTE"));
        edit.put("question", Map.of("prompt", "Một cộng hai?", "options", List.of("2", "3", "4", "5"), "correctIndex", 1));
        sendJson(endpoint, admin, adminToken, edit).andExpect(status().isNoContent());
        mockMvc.perform(get(reports).session(admin)).andExpect(jsonPath("$.total").value(0));
        mockMvc.perform(get(set).session(learner)).andExpect(jsonPath("$[0].correctIndex").value(1));
        long updated = responseId(sendJson(set + "/open", learner, csrf, Map.of()).andReturn());
        sendJson("/api/v1/community/quizzes/" + updated + "/questions/0/reports", learner, csrf,
                Map.of("reason", "Cần nguồn minh họa")).andExpect(status().isCreated());
        edit.put("revision", item.get("revision").asInt() + 1);
        edit.put("latestReportId", firstReport(admin, reports, 1));
        edit.put("question", Map.of("prompt", "Một cộng hai?", "options", List.of("2", "3", "4", "5"),
                "correctIndex", 1, "quote", "Số học cơ bản, trang 12"));
        sendJson(endpoint, admin, adminToken, edit).andExpect(status().isNoContent());
        mockMvc.perform(get(set).session(learner)).andExpect(jsonPath("$[0].quote").value("Số học cơ bản, trang 12"));
        mockMvc.perform(get("/api/v1/quizzes/attempts/" + attempt).session(learner))
                .andExpect(jsonPath("$.questions[0].correctIndex").value(0))
                .andExpect(jsonPath("$.attempt.score").value(10));
    }

    private long responseId(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray()).get("id").asLong();
    }

    private long firstReport(MockHttpSession admin, String reports, int count) throws Exception {
        var result = mockMvc.perform(get(reports).session(admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].reports.length()").value(count)).andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).at("/items/0/reports/0/id").asLong();
    }

    private void verifyPetIsolation(MockHttpSession owner, CsrfContext csrf,
                                    MockHttpSession other, CsrfContext token) throws Exception {
        String pet = "/api/v1/pet";
        String settings = """
                {"name":"Bắp","species":"cat","coat":"orange","accessory":"bow",
                 "edge":"top","percent":25,"visible":true}
                """;
        mockMvc.perform(get(pet)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(pet).session(owner)).andExpect(jsonPath("$.onboarding").value(true));
        mockMvc.perform(put(pet).session(owner).contentType(MediaType.APPLICATION_JSON).content(settings))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(pet + "/skip").session(owner).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.onboarding").value(false));
        mockMvc.perform(get(pet).session(other)).andExpect(jsonPath("$.onboarding").value(true));
        for (var invalid : List.of(settings.replace("25", "101"), settings.replace("cat", "invalid"),
                settings.replace("Bắp", " "))) {
            mockMvc.perform(put(pet).session(other).cookie(token.cookie()).header("X-XSRF-TOKEN", token.token())
                    .contentType(MediaType.APPLICATION_JSON).content(invalid)).andExpect(status().isBadRequest());
        }
        mockMvc.perform(put(pet).session(other).cookie(token.cookie()).header("X-XSRF-TOKEN", token.token())
                .contentType(MediaType.APPLICATION_JSON).content(settings)).andExpect(status().isOk());
        mockMvc.perform(get(pet).session(other)).andExpect(jsonPath("$.pet.name").value("Bắp"))
                .andExpect(jsonPath("$.pet.edge").value("top")).andExpect(jsonPath("$.pet.percent").value(25));
        mockMvc.perform(get(pet).session(owner)).andExpect(jsonPath("$.pet").doesNotExist());
    }

    @Autowired
    private com.cohortprep.trolyonthi.quizzes.AiQuota privacyQuota;

    private record Student(long id, MockHttpSession session, CsrfContext csrf) {}

    private Student privacyStudent(String email, String secret) throws Exception {
        var token = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/register").cookie(token.cookie()).header("X-XSRF-TOKEN", token.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                        "email", email, "displayName", "Sinh viên riêng tư", "password", secret,
                        "policyVersion", com.cohortprep.trolyonthi.account.Acceptance.VERSION))))
                .andExpect(status().isCreated());
        var result = verifyStudentEmail(email, token);
        return new Student(userRepository.findByEmail(email).orElseThrow().getId(),
                (MockHttpSession) result.getRequest().getSession(false), extractUpdatedCsrf(result, token));
    }

    @Test
    void consentExportAndAnonymousDeletion() throws Exception {
        String secret = "Aa1!" + java.util.UUID.randomUUID();
        String email = "private.owner@example.org";
        var student = privacyStudent(email, secret);
        var other = privacyStudent("private.member@example.org", secret);
        var session = student.session();
        var csrf = student.csrf();
        long id = student.id();
        String url = "/api/v1/account/privacy";
        mockMvc.perform(get(url).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptance.acceptedAt").exists())
                .andExpect(jsonPath("$.allowed").isEmpty());

        String model = "gemini-3.1-flash-lite";
        int before = privacyQuota.balance(id).remaining();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> privacyQuota.reserve(id, model, null))
                .isInstanceOf(com.cohortprep.trolyonthi.common.BadRequestException.class);
        assertThat(privacyQuota.balance(id).remaining()).isEqualTo(before);
        privacyQuota.reserve(id, model, "ai-1");
        sendJson(url + "/ai", session, csrf, Map.of("provider", "Google Gemini", "version", "ai-1"))
                .andExpect(status().isOk());
        privacyQuota.reserve(id, model, null);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> privacyQuota.reserve(id, "grok-4.7", null))
                .isInstanceOf(com.cohortprep.trolyonthi.common.BadRequestException.class);
        mockMvc.perform(delete(url + "/ai").param("provider", "Google Gemini").session(session)
                .cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())).andExpect(status().isOk());
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> privacyQuota.reserve(id, model, null))
                .isInstanceOf(com.cohortprep.trolyonthi.common.BadRequestException.class);

        jdbc.update("INSERT INTO cohorts(owner_id,name,subject_name,join_code) VALUES(?,'Lớp','Toán','PRIVACY')", id);
        long group = jdbc.queryForObject("SELECT id FROM cohorts WHERE join_code='PRIVACY'", Long.class);
        jdbc.update("INSERT INTO cohort_members(cohort_id,user_id,member_role) VALUES(?,?,'OWNER'),(?,?,'MEMBER')",
                group, id, group, other.id());
        var body = Map.of("confirm", true, "password", secret);
        sendJson(url + "/delete", session, csrf, body).andExpect(status().isConflict());
        String move = url + "/cohorts/" + group + "/transfer?next=" + other.id();
        sendJson(move, other.session(), other.csrf(), Map.of()).andExpect(status().isBadRequest());
        sendJson(move, session, csrf, Map.of()).andExpect(status().isOk());
        sendJson(url + "/delete", session, csrf, Map.of("confirm", true, "password", "x")).andExpect(status().isBadRequest());

        String insert = "INSERT INTO personal_quizzes(owner_id,title,source_name,question_count,created_at,bank_set_key) VALUES(?,?,'Toán',1,CURRENT_TIMESTAMP,?)";
        jdbc.update(insert, id, "Riêng", null);
        long source = jdbc.queryForObject("SELECT id FROM personal_quizzes WHERE owner_id=?", Long.class, id);
        jdbc.update("INSERT INTO community_quizzes(source_quiz_id,original_id,owner_id,title,status,submitted_at) VALUES(?,?,?,'Toán','PUBLISHED',CURRENT_TIMESTAMP)", source, source, id);
        long shared = jdbc.queryForObject("SELECT id FROM community_quizzes WHERE owner_id=?", Long.class, id);
        String question = """
                INSERT INTO cohort_questions(author_id,cohort_id,community_id,status,chapter_name,origin,prompt,
                option_a,option_b,option_c,option_d,correct_index,explanation,source_quote,submitted_at)
                VALUES(?,?,?,?,'Toán','MANUAL',?,'A','B','C','D',0,'Vì A','Trích nguồn riêng',CURRENT_TIMESTAMP)
                """;
        jdbc.update(question, id, null, shared, "PUBLISHED", "Câu chung");
        jdbc.update(question, id, group, null, "PUBLISHED", "Câu lớp");
        jdbc.update(question, id, group, null, "PENDING", "Chờ duyệt");
        jdbc.update(question, id, group, null, "PUBLISHED", email);
        long item = jdbc.queryForObject("SELECT id FROM cohort_questions WHERE cohort_id=? AND prompt='Câu lớp'", Long.class, group);
        jdbc.update("INSERT INTO question_reports(question_id,reporter_id,revision,reason,created_at) VALUES(?,?,0,?,CURRENT_TIMESTAMP)", item, id, email);
        jdbc.update(question, other.id(), group, null, "PUBLISHED", "Câu độc lập");
        long second = jdbc.queryForObject("SELECT id FROM cohort_questions WHERE author_id=?", Long.class, other.id());
        jdbc.update(insert, other.id(), "Bản ôn của bạn", item + ".0-" + second);
        long copy = jdbc.queryForObject("SELECT id FROM personal_quizzes WHERE owner_id=?", Long.class, other.id());
        jdbc.update("""
                INSERT INTO quiz_questions(quiz_id,position_index,prompt,option_a,option_b,option_c,option_d,correct_index,explanation,source_quote)
                VALUES(?,0,'Câu lớp','A','B','C','D',0,'Vì A','Trích nguồn riêng')
                """, copy);
        jdbc.update("""
                INSERT INTO quiz_questions(quiz_id,position_index,prompt,option_a,option_b,option_c,option_d,correct_index,explanation,source_quote)
                VALUES(?,1,'Câu độc lập','A','B','C','D',0,'Vì A','Giữ nguyên')
                """, copy);
        jdbc.update("INSERT INTO quiz_attempts(quiz_id,submission_id,correct_count,submitted_at) VALUES(?,'privacy',1,CURRENT_TIMESTAMP)", copy);
        byte[] file = mockMvc.perform(get(url + "/export").session(session)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        var contents = new StringBuilder();
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(file))) {
            while (zip.getNextEntry() != null) contents.append(new String(zip.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
        }
        assertThat(contents.toString()).contains(email, "Câu lớp").doesNotContain("Bản ôn của bạn", "private.member@", "password_hash", "PASSWORD_HASH", "PRIVACY");
        sendJson(url + "/delete", session, csrf, body).andExpect(status().isOk());
        assertThat(userRepository.findByEmail(email)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT owner_id FROM cohorts WHERE id=?", Long.class, group)).isEqualTo(other.id());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM community_quizzes WHERE id=? AND owner_id IS NULL AND source_quiz_id IS NULL AND original_id IS NULL AND status='PUBLISHED'", Integer.class, shared)).isOne();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cohort_questions WHERE cohort_id=? AND author_id IS NULL AND source_quote='Trích dẫn đã được gỡ' AND status='PUBLISHED'", Integer.class, group)).isOne();
        assertThat(jdbc.queryForObject("SELECT prompt FROM cohort_questions WHERE cohort_id=? AND status='PENDING'", String.class, group)).isEqualTo("…");
        assertThat(jdbc.queryForObject("SELECT reason FROM question_reports WHERE question_id=? AND reporter_id IS NULL", String.class, item)).isEqualTo("…");
        assertThat(jdbc.queryForList("SELECT source_quote FROM quiz_questions WHERE quiz_id=? ORDER BY position_index", String.class, copy))
                .containsExactly("", "Giữ nguyên");
        assertThat(jdbc.queryForObject("SELECT correct_count FROM quiz_attempts WHERE quiz_id=?", Integer.class, copy)).isOne();
        String review = "/api/v1/cohorts/" + group + "/bank/review";
        var queue = mockMvc.perform(get(review).session(other.session()))
                .andExpect(jsonPath("$.items[0].canReceiveFeedback").value(false)).andReturn();
        var anonymous = objectMapper.readTree(queue.getResponse().getContentAsByteArray()).at("/items/0");
        String path = review + "/" + anonymous.get("id").asLong();
        int revision = anonymous.get("revision").asInt();
        sendJson(path, other.session(), other.csrf(), Map.of("decision", "REQUEST_CHANGES",
                "revision", revision, "feedback", "Kiểm tra lại")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTHOR_REMOVED"));
        sendJson(path, other.session(), other.csrf(), Map.of("decision", "PUBLISH", "revision", revision))
                .andExpect(status().isNoContent());
        jdbc.update("DELETE FROM community_quizzes WHERE id=?", shared);
        jdbc.update("DELETE FROM users WHERE id=?", other.id());
    }

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.cohortprep.trolyonthi.auth.oauth.GoogleIdTokenVerifier googleVerifier;

    @Test
    void googleRegistrationRequiresConsentAndDeletionRequiresPurposeBoundCode() throws Exception {
        String email = "privacy.google@example.org";
        var csrf = fetchCsrf();
        String identity = java.util.UUID.randomUUID().toString();
        org.mockito.Mockito.when(googleVerifier.verify(identity, null)).thenReturn(
                new com.cohortprep.trolyonthi.auth.oauth.GoogleIdentityClaims("privacy-sub", email, true, "Người học", null, null));
        String google = "/api/v1/auth/oauth/google/";
        mockMvc.perform(post(google + "register").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        mockMvc.perform(post(google + "token").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of("idToken", identity))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));
        assertThat(userRepository.findByEmail(email)).isEmpty();
        var created = mockMvc.perform(post(google + "token").cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(Map.of(
                        "idToken", identity, "policyVersion", com.cohortprep.trolyonthi.account.Acceptance.VERSION))))
                .andExpect(status().isOk()).andReturn();
        var account = userRepository.findByEmail(email).orElseThrow();
        assertThat(account.acceptance().acceptedAt()).isNotNull();
        var student = new Student(account.getId(), (MockHttpSession) created.getRequest().getSession(false),
                extractUpdatedCsrf(created, csrf));
        String url = "/api/v1/account/privacy/delete";
        sendJson(url, student.session(), student.csrf(), Map.of("confirm", true)).andExpect(status().isBadRequest());
        sendJson(url + "/otp", student.session(), student.csrf(), Map.of()).andExpect(status().isOk());
        var code = capturingEmailSender.getLastOtp(email, OtpPurpose.DELETE_ACCOUNT);
        sendJson(url, student.session(), student.csrf(), Map.of("confirm", true, "otp", code)).andExpect(status().isOk());
        assertThat(userRepository.findByEmail(email)).isEmpty();
    }
}
