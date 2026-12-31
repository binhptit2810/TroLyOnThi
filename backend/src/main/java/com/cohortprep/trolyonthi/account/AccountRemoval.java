package com.cohortprep.trolyonthi.account;

import com.cohortprep.trolyonthi.auth.*;
import com.cohortprep.trolyonthi.auth.dto.OtpDispatchResponse;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.quizzes.ContributionPrivacy;
import com.cohortprep.trolyonthi.users.*;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountRemoval {
    private final JdbcTemplate db;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final EmailOtpService otp;
    private final ApplicationEventPublisher events;
    private final ContributionPrivacy contributions;

    public AccountRemoval(JdbcTemplate db, UserRepository users, PasswordEncoder passwords, EmailOtpService otp,
                          ApplicationEventPublisher events, ContributionPrivacy contributions) {
        this.db = db;
        this.users = users;
        this.passwords = passwords;
        this.otp = otp;
        this.events = events;
        this.contributions = contributions;
    }

    public record Confirmation(boolean confirm, String password, String otp) {}
    public record Member(long id, String name) {}
    public record Owned(long id, String name, List<Member> members) {}

    public List<Owned> owned(long owner) {
        return db.query("SELECT id,name FROM cohorts WHERE owner_id=?", (rs, i) -> {
            long id = rs.getLong(1);
            var members = db.query("""
                    SELECT u.id,u.display_name FROM users u JOIN cohort_members m ON m.user_id=u.id
                    WHERE m.cohort_id=? AND m.member_role='MEMBER' AND u.status='ACTIVE' AND u.id<>?
                    """, (r, j) -> new Member(r.getLong(1), r.getString(2)), id, owner);
            return new Owned(id, rs.getString(2), members);
        }, owner);
    }

    @Transactional
    public void transfer(long owner, long cohort, long next) {
        if (owner == next || db.queryForList("SELECT id FROM cohorts WHERE id=? AND owner_id=? FOR UPDATE",
                Long.class, cohort, owner).isEmpty() || db.queryForList("""
                SELECT m.id FROM cohort_members m JOIN users u ON m.user_id=u.id
                WHERE m.cohort_id=? AND m.user_id=? AND m.member_role='MEMBER' AND u.status='ACTIVE' FOR UPDATE
                """, Long.class, cohort, next).isEmpty()) {
            throw new BadRequestException("INVALID_TRANSFER", "Hãy chọn thành viên đang hoạt động trong lớp của bạn.");
        }
        db.update("UPDATE cohort_members SET member_role='MEMBER' WHERE cohort_id=? AND user_id=?", cohort, owner);
        db.update("UPDATE cohort_members SET member_role='OWNER' WHERE cohort_id=? AND user_id=?", cohort, next);
        db.update("UPDATE cohorts SET owner_id=?,updated_at=CURRENT_TIMESTAMP WHERE id=?", next, cohort);
    }

    private BadRequestException invalid() {
        return new BadRequestException("REAUTH_REQUIRED", "Vui lòng xác nhận lại thông tin để xóa tài khoản.");
    }

    public OtpDispatchResponse sendCode(long id) {
        var user = users.findById(id).filter(u -> !u.hasPassword()).orElseThrow(this::invalid);
        return otp.issueOtp(user, OtpPurpose.DELETE_ACCOUNT, true);
    }

    // Verify outside the deletion transaction so rejected attempts are counted.
    public Long verifyCode(UserPrincipal principal, Confirmation body) {
        if (!body.confirm()) throw invalid();
        if (body.otp() == null) return null;
        return otp.verifyAndConsumeOtp(principal.getEmail(), OtpPurpose.DELETE_ACCOUNT, body.otp());
    }

    @Transactional
    public void erase(UserPrincipal principal, Confirmation body, Long verified) {
        long id = principal.getId();
        User user = users.lockCredentials(id).orElseThrow(this::invalid);
        if (!body.confirm() || user.getRole() != UserRole.STUDENT || user.getStatus() != UserStatus.ACTIVE
                || user.getSessionVersion() != principal.getSessionVersion()) throw invalid();
        if (user.hasPassword()) {
            if (body.password() == null || !passwords.matches(body.password(), user.getPasswordHash())) throw invalid();
        } else if (!user.getId().equals(verified)) throw invalid();

        if (!db.queryForList("SELECT id FROM cohorts WHERE owner_id=? FOR UPDATE", Long.class, id).isEmpty()) {
            throw new ConflictException("TRANSFER_REQUIRED", "Bạn cần chuyển quyền trưởng nhóm trước khi xóa tài khoản.");
        }
        contributions.detach(user);
        db.update("""
                UPDATE lecture_image_objects SET deletion_requested=true WHERE object_key IN
                (SELECT i.object_key FROM lecture_images i JOIN chapters l ON i.chapter_id=l.id
                JOIN courses c ON c.id=l.course_id WHERE c.owner_id=?)
                """, id);
        db.update("DELETE FROM pending_registrations WHERE email=?", user.getEmail());
        db.update("UPDATE admin_audit SET target_id=0 WHERE target_id=? AND action_name IN ('LOCK','UNLOCK')", id);
        if (db.update("DELETE FROM users WHERE id=?", id) != 1) throw invalid();
        events.publishEvent(new LiveSessions.Revocation(id, Long.MAX_VALUE, null));
    }
}
