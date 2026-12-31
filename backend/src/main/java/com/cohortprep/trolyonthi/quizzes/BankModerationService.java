package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.cohorts.CohortMemberRepository;
import com.cohortprep.trolyonthi.cohorts.CohortMemberRole;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.users.UserRole;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BankModerationService {
    private final CohortQuestionRepository questions;
    private final QuestionReportRepository reports;
    private final CohortMemberRepository members;
    private final CommunityQuizRepository sets;
    private final CommunityService community;
    private final com.cohortprep.trolyonthi.admin.AdminAudit audit;

    BankModerationService(CohortQuestionRepository questions, QuestionReportRepository reports,
                          CohortMemberRepository members, CommunityQuizRepository sets, CommunityService community,
                          com.cohortprep.trolyonthi.admin.AdminAudit audit) {
        this.audit = audit;
        this.questions = questions;
        this.reports = reports;
        this.members = members;
        this.sets = sets;
        this.community = community;
    }

    static PageRequest page(int number) {
        if (number < 0 || number > Integer.MAX_VALUE / 12) {
            throw new BadRequestException("INVALID_PAGE", "Trang không hợp lệ.");
        }
        return PageRequest.of(number, 12);
    }

    public ModerationDto.Stats stats() {
        return new ModerationDto.Stats(sets.countByStatus("PENDING"), reports.countCommunityOpen(),
                reports.recentCommunity(PageRequest.of(0, 3)).stream().map(QuestionReport::recent).toList());
    }

    // Scope comes only from the route. Admin privileges never grant access to a class.
    private void requireManager(UserPrincipal user, Long cohortId) {
        if (cohortId == null && user.getRole() == UserRole.ADMIN) return;
        if (cohortId != null && user.getRole() == UserRole.STUDENT
                && members.findByCohortIdAndUserId(cohortId, user.getId())
                .filter(m -> m.getMemberRole() == CohortMemberRole.OWNER
                        && m.getCohort().getOwner().getId().equals(user.getId())).isPresent()) return;
        throw new ForbiddenException("NOT_BANK_MANAGER", "Bạn không có quyền duyệt nội dung của kho đề này.");
    }

    public ModerationDto.Queue reviewQueue(UserPrincipal user, Long cohortId, int number, String status, String search) {
        requireManager(user, cohortId);
        if (!List.of("PENDING", "NEEDS_REVISION", "PUBLISHED", "HIDDEN").contains(status)) {
            throw new BadRequestException("INVALID_STATUS", "Trạng thái câu hỏi không hợp lệ.");
        }
        if (cohortId == null) return community.reviewQueue(status, search.strip(), page(number));
        var result = questions.reviewQueue(cohortId, status, search.strip(), page(number));
        return new ModerationDto.Queue(result.stream().map(q -> q.moderation(List.of())).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    public ModerationDto.Queue reportQueue(UserPrincipal user, Long cohortId, int number) {
        requireManager(user, cohortId);
        var result = questions.reported(cohortId, page(number));
        var ids = result.stream().map(CohortQuestion::id).toList();
        if (ids.isEmpty()) return new ModerationDto.Queue(List.of(), result.getTotalElements(), result.getTotalPages());
        var issues = reports.findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(ids).stream()
                .collect(Collectors.groupingBy(QuestionReport::questionId,
                        Collectors.mapping(QuestionReport::issue, Collectors.toList())));
        return new ModerationDto.Queue(result.stream()
                .map(q -> q.moderation(issues.getOrDefault(q.id(), List.of()))).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    public ModerationDto.History history(UserPrincipal user, Long cohortId, int number) {
        requireManager(user, cohortId);
        var result = reports.history(cohortId, page(number));
        return new ModerationDto.History(result.stream().map(QuestionReport::handled).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    private CohortQuestion lock(Long cohortId, Long id, int revision, String status) {
        var item = questions.findLockedById(id)
                .filter(q -> cohortId == null ? q.inCommunity() : q.inCohort(cohortId)).orElseThrow(() ->
                new ResourceNotFoundException("QUESTION_NOT_FOUND", "Không tìm thấy câu hỏi."));
        if (!item.inState(status) || item.revision() != revision) {
            throw new ConflictException("QUESTION_CHANGED", "Câu hỏi đã được cập nhật. Hãy tải lại danh sách.");
        }
        return item;
    }

    static void requireRecipient(Long author, String feedback) {
        if (feedback != null && author == null) {
            throw new ConflictException("AUTHOR_REMOVED", "Tài khoản người gửi đã bị xóa. Không thể gửi góp ý.");
        }
    }

    @Transactional
    public void review(UserPrincipal user, Long cohortId, Long id, ModerationDto.Review data) {
        requireManager(user, cohortId);
        String feedback = null;
        if (data.decision() == ModerationDto.Decision.REQUEST_CHANGES) {
            if (data.feedback() == null || QuizService.clean(data.feedback()).isEmpty()) {
                throw new BadRequestException("MISSING_FEEDBACK", "Hãy ghi rõ nội dung cần sửa cho người gửi.");
            }
            feedback = data.feedback().strip();
        }
        if (cohortId == null) {
            community.review(user.getId(), id, data.revision(), feedback);
            audit.record(user.getId(), data.decision().name(), id);
        } else lock(cohortId, id, data.revision(), "PENDING").review(user.getId(), feedback);
    }

    // A membership read can precede the question lock. Re-read reports committed while waiting.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void resolve(UserPrincipal user, Long cohortId, Long id, ModerationDto.Resolve data) {
        requireManager(user, cohortId);
        var item = lock(cohortId, id, data.revision(), "PUBLISHED");
        // Reporting and resolution take the same question lock. Never close unseen reports.
        var open = reports.findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(List.of(id));
        if (open.isEmpty() || !open.getFirst().issue().id().equals(data.latestReportId())) {
            throw new ConflictException("REPORTS_CHANGED", "Danh sách báo lỗi đã thay đổi. Hãy tải lại để xem.");
        }
        switch (data.resolution()) {
            case EDIT -> {
                var original = item.snapshot();
                var q = data.question() == null ? null : data.question().question();
                if (q == null || q.equals(original)) {
                    throw new BadRequestException("NO_CHANGES", "Hãy chỉnh sửa câu hỏi trước khi lưu.");
                }
                // A manually authored community question may have no reference or explanation.
                if (item.inCommunity() && (original.quote().isEmpty() || original.explanation().isEmpty())) {
                    PersonalQuizService.validateContent(List.of(q));
                    if ((!original.quote().isEmpty() || !q.quote().isEmpty()) && QuizService.clean(q.quote()).length() < 10) {
                        throw new BadRequestException("INVALID_QUOTE", "Nguồn tham khảo cần ít nhất 10 ký tự.");
                    }
                } else {
                    CohortBankService.validateQuestion(q, QuizService.clean(q.quote()));
                }
                item.correct(q);
            }
            case HIDE -> {
                item.hide();
                if (item.inCommunity()) {
                    var set = sets.findLockedById(item.communityId()).orElseThrow();
                    if (questions.countByCommunityIdAndStatus(set.id(), "PUBLISHED") == 0) set.hide();
                }
            }
            case KEEP -> { /* The reports were reviewed and the question is correct. */ }
        }
        if (cohortId == null) audit.record(user.getId(), data.resolution().name(), id);
        open.forEach(report -> report.resolve(user.getId(), data.resolution()));
    }
}
