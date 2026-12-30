package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.users.UserRole;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class BankModerationService {
    private final CohortQuestionRepository questions;
    private final QuestionReportRepository reports;

    BankModerationService(CohortQuestionRepository questions, QuestionReportRepository reports) {
        this.questions = questions;
        this.reports = reports;
    }

    private PageRequest page(int number) {
        if (number < 0 || number > Integer.MAX_VALUE / 12) {
            throw new BadRequestException("INVALID_PAGE", "Trang không hợp lệ.");
        }
        return PageRequest.of(number, 12);
    }

    public ModerationDto.Stats stats() {
        return new ModerationDto.Stats(questions.countByStatus("PENDING"), reports.countByResolvedAtIsNull(),
                reports.findTop3ByResolvedAtIsNullOrderByIdDesc().stream().map(QuestionReport::recent).toList());
    }

    public ModerationDto.Queue reviewQueue(int number, String status, String search) {
        if (!List.of("PENDING", "NEEDS_REVISION", "PUBLISHED", "HIDDEN").contains(status)) {
            throw new BadRequestException("INVALID_STATUS", "Trạng thái câu hỏi không hợp lệ.");
        }
        var result = questions.reviewQueue(status, search.strip(), page(number));
        return new ModerationDto.Queue(result.stream().map(q -> q.moderation(List.of())).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    public ModerationDto.Queue reportQueue(int number) {
        var result = questions.reported(page(number));
        var ids = result.stream().map(CohortQuestion::id).toList();
        if (ids.isEmpty()) return new ModerationDto.Queue(List.of(), result.getTotalElements(), result.getTotalPages());
        var issues = reports.findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(ids).stream()
                .collect(Collectors.groupingBy(QuestionReport::questionId,
                        Collectors.mapping(QuestionReport::issue, Collectors.toList())));
        return new ModerationDto.Queue(result.stream()
                .map(q -> q.moderation(issues.getOrDefault(q.id(), List.of()))).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    public ModerationDto.History history(int number) {
        var result = reports.findByResolvedAtIsNotNullOrderByResolvedAtDescIdDesc(page(number));
        return new ModerationDto.History(result.stream().map(QuestionReport::handled).toList(),
                result.getTotalElements(), result.getTotalPages());
    }

    private CohortQuestion lock(UserPrincipal admin, Long id, int revision, String status) {
        if (admin.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("ADMIN_REQUIRED", "Chỉ quản trị viên được xử lý câu hỏi.");
        }
        var item = questions.findLockedById(id).orElseThrow(() ->
                new ResourceNotFoundException("QUESTION_NOT_FOUND", "Không tìm thấy câu hỏi."));
        if (!item.inState(status) || item.revision() != revision) {
            throw new ConflictException("QUESTION_CHANGED", "Câu hỏi đã được cập nhật. Hãy tải lại danh sách.");
        }
        return item;
    }

    @Transactional
    public void review(UserPrincipal admin, Long id, ModerationDto.Review data) {
        var item = lock(admin, id, data.revision(), "PENDING");
        String feedback = null;
        if (data.decision() == ModerationDto.Decision.REQUEST_CHANGES) {
            if (data.feedback() == null || QuizService.clean(data.feedback()).isEmpty()) {
                throw new BadRequestException("MISSING_FEEDBACK", "Hãy ghi rõ nội dung cần sửa cho người gửi.");
            }
            feedback = data.feedback().strip();
        }
        item.review(admin.getId(), feedback);
    }

    @Transactional
    public void resolve(UserPrincipal admin, Long id, ModerationDto.Resolve data) {
        var item = lock(admin, id, data.revision(), "PUBLISHED");
        // Reporting and resolution take the same question lock. Never close unseen reports.
        var open = reports.findByQuestionIdInAndResolvedAtIsNullOrderByIdDesc(List.of(id));
        if (open.isEmpty() || !open.getFirst().issue().id().equals(data.latestReportId())) {
            throw new ConflictException("REPORTS_CHANGED", "Danh sách báo lỗi đã thay đổi. Hãy tải lại để xem.");
        }
        switch (data.resolution()) {
            case EDIT -> {
                var q = data.question();
                if (q == null || q.equals(item.snapshot())) {
                    throw new BadRequestException("NO_CHANGES", "Hãy chỉnh sửa câu hỏi trước khi lưu.");
                }
                CohortBankService.validateQuestion(q, QuizService.clean(q.quote()));
                item.correct(q);
            }
            case HIDE -> item.hide();
            case KEEP -> { /* The reports were reviewed and the question is correct. */ }
        }
        open.forEach(report -> report.resolve(admin.getId(), data.resolution()));
    }
}
