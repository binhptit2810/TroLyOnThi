package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.progress.StudyStreakService;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.quizzes.AttemptDto.QuestionState;
import com.cohortprep.trolyonthi.common.ConflictException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptService {
    private final QuizRepository quizzes;
    private final AttemptRepository attempts;

    private final StudyStreakService streaks;
    private final CohortQuestionRepository bank;

    AttemptService(QuizRepository quizzes, AttemptRepository attempts, StudyStreakService streaks,
                   CohortQuestionRepository bank) {
        this.bank = bank;
        this.streaks = streaks;
        this.quizzes = quizzes;
        this.attempts = attempts;
    }

    @Transactional(readOnly = true)
    public AttemptDto.Practice practice(Long userId, Long quizId) {
        var quiz = quizzes.findByIdAndOwnerId(quizId, userId).orElseThrow(this::notFound);
        var states = questionStates(userId, quiz.bankSetKey());
        if (states.contains(QuestionState.WITHDRAWN)) throw withdrawn();
        var questions = quiz.detail().questions().stream()
                .map(q -> new AttemptDto.Prompt(q.prompt(), q.options())).toList();
        var draft = quiz.draft();
        return new AttemptDto.Practice(quiz.summary(), draft == null ? UUID.randomUUID() : draft.submissionId(),
                questions, states, draft);
    }

    @Transactional
    public void saveDraft(Long userId, Long quizId, AttemptDto.Draft data) {
        var quiz = quizzes.findLockedByIdAndOwnerId(quizId, userId).orElseThrow(this::notFound);
        requirePublished(quiz);
        checkDraft(quiz, data.submissionId());
        if (attempts.findByQuizAndSubmissionId(quiz, data.submissionId().toString()).isPresent()) {
            throw new ConflictException("ALREADY_SUBMITTED", "Bài đã nộp. Hãy tải lại trang.");
        }
        if (data.answers().size() != quiz.summary().count() || data.currentIndex() >= data.answers().size()) {
            throw new BadRequestException("INVALID_DRAFT", "Bản nháp không khớp với bộ đề.");
        }
        quiz.saveDraft(data);
    }

    private void checkDraft(PersonalQuiz quiz, UUID id) {
        var draft = quiz.draft();
        if (draft != null && !draft.submissionId().equals(id)) {
            throw new ConflictException("OTHER_DRAFT", "Đề đã có bản nháp khác. Hãy tải lại trang.");
        }
    }

    @Transactional
    public AttemptDto.Summary submit(Long userId, Long quizId, AttemptDto.Submit data) {
        // Serialize retries for this quiz. Each new practice has its own submission ID.
        var quiz = quizzes.findLockedByIdAndOwnerId(quizId, userId).orElseThrow(this::notFound);
        var previous = attempts.findByQuizAndSubmissionId(quiz, data.submissionId().toString());
        if (previous.isPresent()) {
            return previous.get().summary(!questionStates(userId, quiz.bankSetKey()).contains(QuestionState.WITHDRAWN));
        }
        requirePublished(quiz);

        var questions = quiz.detail().questions();
        if (questions.isEmpty() || data.answers().size() != questions.size()) {
            throw new BadRequestException("INVALID_ANSWERS", "Số câu trả lời không khớp với bộ đề.");
        }
        int correct = 0;
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).correctIndex().equals(data.answers().get(i))) correct++;
        }
        checkDraft(quiz, data.submissionId());
        quiz.clearDraft();
        var summary = attempts.saveAndFlush(new QuizAttempt(quiz, data, correct)).summary(true);
        if (data.answers().stream().anyMatch(answer -> answer >= 0)) {
            streaks.record(userId, summary.submittedAt());
        }
        return summary;
    }

    @Transactional(readOnly = true)
    public List<AttemptDto.Summary> history(Long userId) {
        var history = attempts.findAllByQuizOwnerIdOrderByIdDesc(userId);
        var ids = history.stream().map(QuizAttempt::bankSetKey).filter(Objects::nonNull).distinct()
                .flatMap(key -> BankDto.questionIds(key).stream()).distinct().toList();
        var current = visibleQuestions(userId, ids);
        return history.stream().map(a -> a.summary(a.bankSetKey() == null
                || Arrays.stream(a.bankSetKey().split("-")).allMatch(current::containsKey))).toList();
    }

    @Transactional(readOnly = true)
    public AttemptDto.Result result(Long userId, Long id) {
        var attempt = attempts.findByIdAndQuizOwnerId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("ATTEMPT_NOT_FOUND", "Không tìm thấy lượt làm bài."));
        return attempt.result(questionStates(userId, attempt.bankSetKey()));
    }

    private List<QuestionState> questionStates(Long user, String key) {
        if (key == null) return List.of();
        var current = visibleQuestions(user, BankDto.questionIds(key));
        return Arrays.stream(key.split("-")).map(k -> current.getOrDefault(k, QuestionState.WITHDRAWN)).toList();
    }

    // Only IDs from the learner's accessible snapshots. Query in batches for long histories.
    private Map<String, QuestionState> visibleQuestions(Long user, List<Long> ids) {
        var current = new HashMap<String, QuestionState>();
        for (int i = 0; i < ids.size(); i += 500) {
            for (var q : bank.visibility(user, ids.subList(i, Math.min(i + 500, ids.size())))) {
                current.put(BankDto.key(q.getId(), q.getRevision()),
                        q.getReportId() == null ? QuestionState.AVAILABLE : QuestionState.REPORTED);
            }
        }
        return current;
    }

    // Old links and an in-progress submission must respect subsequent moderation.
    private void requirePublished(PersonalQuiz quiz) {
        var cohort = quiz.summary().bankCohortId();
        if (quiz.bankSetKey() == null) return;
        var ids = BankDto.questionIds(quiz.bankSetKey());
        var published = bank.findByCohortIdAndStatusAndIdInOrderById(cohort, "PUBLISHED", ids);
        if (!BankDto.matches(published, quiz.bankSetKey())) throw withdrawn();
    }

    private ResourceNotFoundException withdrawn() {
        return new ResourceNotFoundException("BANK_SET_WITHDRAWN",
                "Bộ đề có câu đã được sửa hoặc ẩn. Vui lòng chọn lại đề trong kho.");
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy bộ đề.");
    }
}
