package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.common.BadRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;

@Embeddable
public record Acceptance(@Column(length = 40) String policyVersion, Instant acceptedAt) {
    // Privacy policy and terms are published together as one version.
    public static final String VERSION = "2026-12-31-draft-1";

    public static Acceptance accept(String version) {
        return new Acceptance(version, Instant.now()).requireCurrent();
    }

    public Acceptance requireCurrent() {
        if (!VERSION.equals(policyVersion) || acceptedAt == null) throw missing();
        return this;
    }

    public static BadRequestException missing() {
        return new BadRequestException("CONSENT_REQUIRED", "Hãy đọc và đồng ý với chính sách và điều khoản tại trang đăng ký.");
    }
}
