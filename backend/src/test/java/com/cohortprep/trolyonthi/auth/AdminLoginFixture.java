package com.cohortprep.trolyonthi.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

public final class AdminLoginFixture {
    private AdminLoginFixture() {}

    public static MvcResult login(MockMvc mvc, ObjectMapper json, JdbcTemplate db, Cookie cookie, String csrf, boolean verifyReplay)
            throws Exception {
        db.update("delete from admin_totp");
        String base = "/api/v1/auth/admin/";
        var credentials = json.createObjectNode().put("email", "admin@cohortprep.local")
                .put("password", "AdminTestPassword123!");
        mvc.perform(post(base + "login").cookie(cookie).header("X-XSRF-TOKEN", csrf)
                .contentType("application/json").content(credentials.toString())).andExpect(status().isUnauthorized());
        var challenge = mvc.perform(post(base + "challenge").cookie(cookie).header("X-XSRF-TOKEN", csrf)
                .contentType("application/json").content(credentials.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.backupCodes.length()").value(8)).andReturn();
        var pending = (MockHttpSession) challenge.getRequest().getSession(false);
        mvc.perform(get("/api/v1/admin/overview").session(pending)).andExpect(status().isUnauthorized());
        var data = json.readTree(challenge.getResponse().getContentAsString());
        var seed = decode(data.get("setupKey").asText());
        var otp = AdminFactor.totp(seed, Instant.now().getEpochSecond() / 30);
        var result = mvc.perform(post(base + "login").cookie(cookie).session(pending).header("X-XSRF-TOKEN", csrf)
                .contentType("application/json").content(credentials.put("code", otp).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.emailVerified").value(true)).andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        if (verifyReplay) {
            var backup = data.at("/backupCodes/0").asText();
            var attempts = java.util.List.of(otp, backup, backup);
            for (int i = 0; i < attempts.size(); i++) {
                String attempt = attempts.get(i);
                mvc.perform(post(base + "login").cookie(cookie).header("X-XSRF-TOKEN", csrf)
                        .contentType("application/json").content(credentials.put("code", attempt).toString()))
                        .andExpect(i == 1 ? status().isOk() : status().isUnauthorized());
            }
            assertThat(db.queryForObject("select count(*) from admin_recovery_codes", Integer.class)).isEqualTo(7);
        }
        return result;
    }

    private static byte[] decode(String key) {
        var bytes = new ByteArrayOutputStream();
        int bits = 0, value = 0;
        for (char c : key.toCharArray()) {
            value = (value << 5) | "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c);
            bits += 5;
            if (bits >= 8) {
                bits -= 8;
                bytes.write(value >>> bits);
            }
        }
        return bytes.toByteArray();
    }
}
