package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.cohorts.CohortMember;
import com.cohortprep.trolyonthi.cohorts.CohortMemberRepository;
import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ConflictException;
import com.cohortprep.trolyonthi.common.ForbiddenException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CohortBankService {
    private static final int SET_SIZE = 10;
    private final CohortMemberRepository members;
    private final CohortQuestionRepository questions;
    private final QuizRepository quizzes;
    private final QuizService quizService;
    private final QuestionReportRepository reports;

    CohortBankService(CohortMemberRepository members, CohortQuestionRepository questions,
                      QuizRepository quizzes, QuizService quizService, QuestionReportRepository reports) {
        this.members = members;
        this.questions = questions;
        this.quizzes = quizzes;
        this.quizService = quizService;
        this.reports = reports;
    }

    private CohortMember requireMember(Long user, Long cohortId, boolean write) {
        // Serialize concurrent submissions and starts by the same member.
        var member = write ? members.findLockedByCohortIdAndUserId(cohortId, user)
                : members.findByCohortIdAndUserId(cohortId, user);
        return member.orElseThrow(() -> new ForbiddenException("NOT_COHORT_MEMBER",
                "Bạn cần là thành viên của lớp học phần này."));
    }

    private String chapterName(String name) {
        return Normalizer.normalize(QuizService.clean(name), Normalizer.Form.NFC);
    }

    @Transactional(readOnly = true)
    public BankDto.Bank list(Long user, Long cohortId, String chapter) {
        requireMember(user, cohortId, false);
        return catalogue(cohortId, chapterName(chapter));
    }

    private BankDto.Bank catalogue(Long cohortId, String filter) {
        var chapters = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
        for (var item : questions.published(cohortId)) {
            chapters.computeIfAbsent(item.getChapter(), k -> new ArrayList<>())
                    .add(BankDto.key(item.getId(), item.getRevision()));
        }
        var sets = new ArrayList<BankDto.SetInfo>();
        chapters.forEach((name, ids) -> {
            if (!filter.isBlank() && !name.equalsIgnoreCase(filter)) return;
            for (int i = 0; i < ids.size(); i += SET_SIZE) {
                var batch = ids.subList(i, Math.min(ids.size(), i + SET_SIZE));
                String key = String.join("-", batch);
                sets.add(new BankDto.SetInfo(key, name, i / SET_SIZE + 1, batch.size()));
            }
        });
        return new BankDto.Bank(List.copyOf(chapters.keySet()), sets);
    }

    @Transactional
    public QuizDto.Summary open(Long user, Long cohortId, String key) {
        var member = requireMember(user, cohortId, true);
        // Match an entire published set. Never accept arbitrary question IDs from a learner.
        var set = catalogue(cohortId, "").sets().stream().filter(s -> s.key().equals(key)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BANK_SET_NOT_FOUND",
                        "Bộ đề đã thay đổi hoặc chưa công bố. Hãy tải lại kho đề."));
        return quizzes.findByOwnerIdAndBankCohortIdAndBankSetKey(user, cohortId, key)
                .orElseGet(() -> {
                    var ids = BankDto.questionIds(set.key());
                    var items = questions.findByCohortIdAndStatusAndIdInOrderById(cohortId, "PUBLISHED", ids);
                    if (!BankDto.matches(items, key)) {
                        throw new ConflictException("BANK_SET_CHANGED", "Bộ đề đã thay đổi. Hãy tải lại kho đề.");
                    }
                    return quizzes.saveAndFlush(PersonalQuiz.forCohort(user, cohortId,
                            member.getCohort().getName(), set, items.stream().map(CohortQuestion::snapshot).toList()));
                }).summary();
    }

    @Transactional(readOnly = true)
    public List<BankDto.Receipt> mine(Long user, Long cohortId) {
        requireMember(user, cohortId, false);
        return questions.mine(cohortId, user).stream().map(CohortQuestion::receipt).toList();
    }

    @Transactional
    public BankDto.Receipt contribute(Long user, Long cohortId, BankDto.Contribution data) {
        requireMember(user, cohortId, true);
        var chapter = chapterName(data.chapter());
        var q = data.question();
        var lecture = data.lecture();
        String source = lecture == null ? QuizService.clean(q.quote())
                : quizService.source(user, lecture.courseId(), lecture.chapterId());
        validateContribution(user, cohortId, chapter, q, source);
        return questions.saveAndFlush(new CohortQuestion(cohortId, user, chapter, data)).receipt();
    }

    @Transactional
    public BankDto.Receipt revise(Long user, Long cohortId, Long id, BankDto.Revision data) {
        requireMember(user, cohortId, true);
        var item = questions.findLockedById(id).filter(q -> q.inCohort(cohortId) && q.byAuthor(user))
                .orElseThrow(() -> new ResourceNotFoundException("CONTRIBUTION_NOT_FOUND", "Không tìm thấy câu đã gửi."));
        if (!item.inState("NEEDS_REVISION") || item.revision() != data.revision()) {
            throw new ConflictException("CONTRIBUTION_CHANGED", "Câu hỏi đã thay đổi. Hãy tải lại danh sách.");
        }
        var chapter = chapterName(data.chapter());
        var q = data.question();
        if (item.fromLecture() && !item.snapshot().quote().equals(q.quote())) {
            throw new BadRequestException("INVALID_QUOTE", "Cần giữ nguyên trích dẫn bài giảng đã xác minh.");
        }
        validateContribution(user, cohortId, chapter, q, QuizService.clean(q.quote()));
        item.resubmit(chapter, q);
        return item.receipt();
    }

    private void validateContribution(Long user, Long cohortId, String chapter, QuizDto.Question q, String source) {
        if (chapter.isEmpty() || chapter.length() > 120) {
            throw new BadRequestException("INVALID_CONTRIBUTION", "Hãy điền tên chương.");
        }
        validateQuestion(q, source);
        if (questions.existsByCohortIdAndAuthorIdAndChapterIgnoreCaseAndPromptIgnoreCaseAndStatusIn(
                cohortId, user, chapter, QuizService.clean(q.prompt()), List.of("PENDING", "PUBLISHED"))) {
            throw new ConflictException("DUPLICATE_CONTRIBUTION", "Bạn đã gửi câu hỏi này vào chương đã chọn.");
        }
    }

    static void validateQuestion(QuizDto.Question q, String source) {
        if (QuizService.clean(q.prompt()).isEmpty() || QuizService.clean(q.explanation()).isEmpty()
                || q.options().stream().anyMatch(o -> QuizService.clean(o).isEmpty())) {
            throw new BadRequestException("INVALID_CONTRIBUTION", "Hãy điền đủ nội dung câu hỏi.");
        }
        QuizService.validate(new QuizDto.Draft(List.of(q)), source);
    }

    @Transactional
    public void report(Long user, Long cohortId, Long quizId, int index, BankDto.Report data) {
        if (cohortId != null) requireMember(user, cohortId, true);
        var quiz = quizzes.findByIdAndOwnerId(quizId, user)
                .filter(q -> cohortId == null ? q.summary().community() : cohortId.equals(q.summary().bankCohortId()))
                .orElseThrow(() -> new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy đề trong kho này."));
        var ids = BankDto.questionIds(quiz.bankSetKey());
        if (index < 0 || index >= ids.size() || QuizService.clean(data.reason()).isEmpty()) {
            throw new BadRequestException("INVALID_REPORT", "Hãy chọn câu hỏi và nhập lý do báo lỗi.");
        }
        var question = questions.findLockedById(ids.get(index))
                .filter(q -> (cohortId == null ? q.inCommunity() : q.inCohort(cohortId)) && q.inState("PUBLISHED")
                        && q.key().equals(quiz.bankSetKey().split("-")[index]))
                .orElseThrow(() -> new ConflictException("QUESTION_CHANGED",
                        "Câu này đã được sửa hoặc ẩn. Hãy mở bản mới trong kho đề."));
        if (reports.existsByQuestionIdAndRevisionAndReporterId(question.id(), question.revision(), user)) {
            throw new ConflictException("ALREADY_REPORTED", "Bạn đã báo lỗi cho phiên bản này của câu hỏi.");
        }
        reports.save(new QuestionReport(question, user, data.reason().strip()));
    }
}
