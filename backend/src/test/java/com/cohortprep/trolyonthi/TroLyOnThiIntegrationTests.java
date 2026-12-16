package com.cohortprep.trolyonthi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cohortprep.trolyonthi.auth.AdminBootstrapInitializer;
import com.cohortprep.trolyonthi.auth.EmailSender;
import com.cohortprep.trolyonthi.auth.OtpPurpose;
import com.cohortprep.trolyonthi.auth.PendingRegistrationRepository;
import com.cohortprep.trolyonthi.users.UserRepository;
import com.cohortprep.trolyonthi.users.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TroLyOnThiIntegrationTests.CapturingEmailSenderConfig.class)
class TroLyOnThiIntegrationTests {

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
    private ObjectMapper objectMapper;

    @Autowired
    private AdminBootstrapInitializer adminBootstrapInitializer;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PendingRegistrationRepository pendingRegistrationRepository;

    @Autowired
    private CapturingEmailSender capturingEmailSender;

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
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "  admin@cohortprep.local ",
                                  "password": "AdminTestPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession adminSession = (MockHttpSession) loginRes.getRequest().getSession(false);
        assertThat(adminSession).isNotNull();

        mockMvc.perform(get("/api/v1/admin/overview").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAdminAccounts").value(1))
                .andExpect(jsonPath("$.totalStudentAccounts").isNumber());
    }

    @Test
    void emailOtpVerificationCooldownAndPasswordResetWorkEndToEnd() throws Exception {
        CsrfContext csrf = fetchCsrf();
        String email = "otp.flow@student.edu.vn";

        // 1. Register stores ONLY a pending registration (NO row in users table yet!) and dispatches OTP
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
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

        assertThat(userRepository.findByEmail(email)).isPresent();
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

        // Logout before password reset flow
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(verifiedSession)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());

        // 6. Forgot password -> Reset password with OTP
        CsrfContext resetCsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .cookie(resetCsrf.cookie())
                        .header("X-XSRF-TOKEN", resetCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cooldownSeconds").value(60));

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
        assertThat(joinCode).hasSize(6);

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

        // Non-owner cannot delete cohort
        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}", cohortId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isForbidden());

        // Member leaves cohort, owner deletes cohort
        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}/leave", cohortId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}", cohortId)
                        .session(sessionA)
                        .cookie(csrfA.cookie())
                        .header("X-XSRF-TOKEN", csrfA.token()))
                .andExpect(status().isNoContent());

        // 3. Admin Users API: student blocked, admin lists & locks/unlocks Student A
        mockMvc.perform(get("/api/v1/admin/users").session(sessionA))
                .andExpect(status().isForbidden());

        CsrfContext csrfAdmin = fetchCsrf();
        MvcResult loginAdmin = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@cohortprep.local\",\"password\":\"AdminTestPassword123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) loginAdmin.getRequest().getSession(false);
        long adminId = objectMapper.readTree(loginAdmin.getResponse().getContentAsString()).get("id").asLong();
        csrfAdmin = extractUpdatedCsrf(loginAdmin, csrfAdmin);

        mockMvc.perform(get("/api/v1/admin/users?search=lan.cohort").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("lan.cohort@student.edu.vn"))
                .andExpect(jsonPath("$[0].emailVerified").value(true))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());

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
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", studentAId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"));

        mockMvc.perform(get("/api/v1/auth/me").session(sessionA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

        CsrfContext csrfRetry = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfRetry.cookie())
                        .header("X-XSRF-TOKEN", csrfRetry.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lan.cohort@student.edu.vn\",\"password\":\"Password123!\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));

        // Admin re-enables Student A -> login succeeds again
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", studentAId)
                        .session(adminSession)
                        .cookie(csrfAdmin.cookie())
                        .header("X-XSRF-TOKEN", csrfAdmin.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfRetry.cookie())
                        .header("X-XSRF-TOKEN", csrfRetry.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lan.cohort@student.edu.vn\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk());
    }
}
