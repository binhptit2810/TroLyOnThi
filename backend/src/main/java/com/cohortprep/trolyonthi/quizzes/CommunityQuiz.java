package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.users.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "community_quizzes")
class CommunityQuiz {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "source_quiz_id")
    private Long sourceQuizId;
    @Column(name = "original_id")
    private Long originalId;
    @Column(name = "owner_id")
    private Long ownerId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", insertable = false, updatable = false)
    private User owner;
    @Column(length = 180)
    private String title;
    @Column(length = 24)
    private String status;
    private int revision;
    @Column(name = "submitted_at")
    private Instant submittedAt;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Column(name = "reviewer_id")
    private Long reviewerId;
    @Column(length = 1000)
    private String feedback;

    protected CommunityQuiz() {}

    CommunityQuiz(Long user, QuizDto.Summary source, Long originalId) {
        this.originalId = originalId;
        ownerId = user;
        sourceQuizId = source.id();
        title = source.title();
        status = "PENDING";
        submittedAt = Instant.now();
    }

    Long id() { return id; }
    Long originalId() { return originalId; }
    String title() { return title; }
    boolean ownedBy(Long user) { return user.equals(ownerId); }
    boolean is(String state) { return status.equals(state); }
    int revision() { return revision; }
    void hide() { status = "HIDDEN"; }

    void review(Long admin, String changes) {
        BankModerationService.requireRecipient(ownerId, changes);
        reviewerId = admin;
        reviewedAt = Instant.now();
        feedback = changes;
        status = changes == null ? "PUBLISHED" : "NEEDS_REVISION";
    }

    void resubmit(String newTitle) {
        title = newTitle;
        revision++;
        status = "PENDING";
        reviewerId = null;
        reviewedAt = null;
        feedback = null;
        submittedAt = Instant.now();
    }

    ModerationDto.Item moderation(List<QuizDto.Question> questions) {
        return new ModerationDto.Item(id, revision, "Cộng đồng", "Đề cá nhân", title, owner == null ? "Người dùng đã xóa" : owner.getDisplayName(), ownerId != null,
                "PERSONAL", submittedAt, questions, List.of());
    }

    CommunityDto.Submission receipt(List<QuizDto.Question> editable) {
        return new CommunityDto.Submission(id, sourceQuizId, title, status, revision, feedback, editable);
    }
}
