package com.cohortprep.trolyonthi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cohortprep.trolyonthi.auth.AdminBootstrapInitializer;
import com.cohortprep.trolyonthi.users.UserRepository;
import com.cohortprep.trolyonthi.users.UserRole;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TroLyOnThiIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AdminBootstrapInitializer adminBootstrapInitializer;

    @Autowired
    private UserRepository userRepository;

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

        // Unauthenticated request to admin overview must fail with 401
        mockMvc.perform(get("/api/v1/admin/overview"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // Admin login and access to overview succeeds
        CsrfContext csrf = fetchCsrf();
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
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
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        // Duplicate email (different casing) rejected with 409
        mockMvc.perform(post("/api/v1/auth/register")
                        .cookie(csrf1.cookie())
                        .header("X-XSRF-TOKEN", csrf1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "displayName": "Trùng Email",
                                  "email": "minh.anh@student.edu.vn",
                                  "password": "StudentPassword123!"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"));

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
                .andReturn();

        MockHttpSession session1 = (MockHttpSession) login1.getRequest().getSession(false);
        assertThat(session1).isNotNull();
        csrf1 = extractUpdatedCsrf(login1, csrf1);

        // Verify /auth/me keeps valid session
        mockMvc.perform(get("/api/v1/auth/me").session(session1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Nguyễn Minh Anh"))
                .andExpect(jsonPath("$.role").value("STUDENT"));

        // Student cannot access admin endpoint
        mockMvc.perform(get("/api/v1/admin/overview").session(session1))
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

        // 6. Register & Login Student 2 -> verify strict ownership isolation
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

        MvcResult login2 = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrf2.cookie())
                        .header("X-XSRF-TOKEN", csrf2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "bao.long@student.edu.vn",
                                  "password": "AnotherPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session2 = (MockHttpSession) login2.getRequest().getSession(false);
        csrf2 = extractUpdatedCsrf(login2, csrf2);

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
}
