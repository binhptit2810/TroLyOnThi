package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.progress.StudyStreakService;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttemptService {
    private final QuizRepository quizzes;
    private final AttemptRepository attempts;

    private final StudyStreakService streaks;

    AttemptService(QuizRepository quizzes, AttemptRepository attempts, StudyStreakService streaks) {
        this.streaks = streaks;
        this.quizzes = quizzes;
        this.attempts = attempts;
    }

    @Transactional(readOnly = true)
    public AttemptDto.Practice practice(Long userId, Long quizId) {
        var quiz = quizzes.findByIdAndOwnerId(quizId, userId).orElseThrow(this::notFound);
        var questions = quiz.detail().questions().stream()
                .map(q -> new AttemptDto.Prompt(q.prompt(), q.options())).toList();
        return new AttemptDto.Practice(quiz.summary(), UUID.randomUUID(), questions);
    }

    @Transactional
    public AttemptDto.Summary submit(Long userId, Long quizId, AttemptDto.Submit data) {
        // Serialize retries for this quiz. Each new practice has its own submission ID.
        var quiz = quizzes.findLockedByIdAndOwnerId(quizId, userId).orElseThrow(this::notFound);
        var previous = attempts.findByQuizAndSubmissionId(quiz, data.submissionId().toString());
        if (previous.isPresent()) return previous.get().summary();

        var questions = quiz.detail().questions();
        if (questions.isEmpty() || data.answers().size() != questions.size()) {
            throw new BadRequestException("INVALID_ANSWERS", "Số câu trả lời không khớp với bộ đề.");
        }
        int correct = 0;
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).correctIndex().equals(data.answers().get(i))) correct++;
        }
        var summary = attempts.saveAndFlush(new QuizAttempt(quiz, data, correct)).summary();
        if (data.answers().stream().anyMatch(answer -> answer >= 0)) {
            streaks.record(userId, summary.submittedAt());
        }
        return summary;
    }

    @Transactional(readOnly = true)
    public List<AttemptDto.Summary> history(Long userId) {
        return attempts.findAllByQuizOwnerIdOrderByIdDesc(userId).stream().map(QuizAttempt::summary).toList();
    }

    @Transactional(readOnly = true)
    public AttemptDto.Result result(Long userId, Long id) {
        return attempts.findByIdAndQuizOwnerId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("ATTEMPT_NOT_FOUND", "Không tìm thấy lượt làm bài."))
                .result();
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy bộ đề.");
    }
}
