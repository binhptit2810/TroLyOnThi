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

        // Member leaves cohort, owner deletes cohort
        mockMvc.perform(delete("/api/v1/cohorts/{cohortId}/leave", cohortId)
                        .session(sessionB)
                        .cookie(csrfB.cookie())
                        .header("X-XSRF-TOKEN", csrfB.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/cohorts").session(sessionB)).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/v1/cohorts").session(sessionA)).andExpect(jsonPath("$[0].memberCount").value(1));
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

        mockMvc.perform(get("/api/v1/auth/me").session(sessionA))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"))
                .andExpect(jsonPath("$.lockReason").doesNotExist());

        mockMvc.perform(get("/api/v1/cohorts").session(sessionA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"))
                .andExpect(jsonPath("$.lockReason").doesNotExist());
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

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfRetry.cookie())
                        .header("X-XSRF-TOKEN", csrfRetry.token())
                        .contentType(MediaType.APPLICATION_JSON)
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

        // 2. Save Vietnamese lecture content
        String lectureV1 = "Chuẩn 1NF: Mọi thuộc tính đều chứa giá trị nguyên tố.\nChuẩn 2NF: Đạt 1NF và không có phụ thuộc hàm bộ phận.";
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", lectureV1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(true))
                .andExpect(jsonPath("$.lectureContent").value(lectureV1))
                .andExpect(jsonPath("$.charCount").value(lectureV1.length()))
                .andExpect(jsonPath("$.lectureUpdatedAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/study-streak").session(ownerSession))
                .andExpect(jsonPath("$.current").value(1)).andExpect(jsonPath("$.studiedToday").value(true));
        mockMvc.perform(get("/api/v1/study-streak").session(otherSession)).andExpect(jsonPath("$.current").value(0));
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
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", lectureV2))))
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
                        .content("{\"lectureContent\":\"Ghi đè trái phép\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COURSE_ACCESS_DENIED"));

        // 6. Validation: reject > 500,000 characters
        String oversized = "a".repeat(500_001);
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", oversized))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // 7. Rich HTML XSS sanitization preserves formatting while stripping script/onclick
        String dirtyHtml = "<h2>Chuẩn hóa</h2><script>alert(1)</script><p onclick=\"evil()\"><strong>1NF</strong></p>";
        MvcResult sanitizedRes = mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession)
                        .cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", dirtyHtml))))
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
        String richText = "<p>A &amp; B &lt; C</p><img src='" + imgUrl + "'>";
        mockMvc.perform(put("/api/v1/courses/{courseId}/chapters/{chapterId}/lecture", courseId, chapterId)
                        .session(ownerSession).cookie(ownerCsrf.cookie())
                        .header("X-XSRF-TOKEN", ownerCsrf.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("lectureContent", richText))))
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
                        .content("{\"lectureContent\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasLecture").value(false))
                .andExpect(jsonPath("$.lectureContent").value(""))
                .andExpect(jsonPath("$.charCount").value(0))
                .andExpect(jsonPath("$.lectureUpdatedAt").doesNotExist());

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
}
