package com.cohortprep.trolyonthi.quizzes;

import static org.mockito.Mockito.*;

import com.cohortprep.trolyonthi.progress.StudyStreakService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AttemptStreakTest {
    @Test
    void onlyNewAttemptsWithAnswersCountEvenWhenIncorrect() {
        var quizzes = mock(QuizRepository.class);
        var attempts = mock(AttemptRepository.class);
        var streaks = mock(StudyStreakService.class);
        var service = new AttemptService(quizzes, attempts, streaks, mock(CohortQuestionRepository.class));
        var question = new QuizDto.Question("Câu hỏi", List.of("A", "B", "C", "D"), 0, "Đáp án A", "Nguồn bài học");
        var quiz = new PersonalQuiz(2L, "Bài 1",
                new QuizDto.Save(1L, 1L, "Đề ôn", new QuizDto.Draft(List.of(question))));
        when(quizzes.findLockedByIdAndOwnerId(3L, 2L)).thenReturn(Optional.of(quiz));
        when(attempts.saveAndFlush(any(QuizAttempt.class))).thenAnswer(call -> call.getArgument(0));
        service.submit(2L, 3L, new AttemptDto.Submit(UUID.randomUUID(), List.of(-1)));
        verifyNoInteractions(streaks);
        var answered = new AttemptDto.Submit(UUID.randomUUID(), List.of(2));
        var result = service.submit(2L, 3L, answered);
        when(attempts.findByQuizAndSubmissionId(quiz, answered.submissionId().toString()))
                .thenReturn(Optional.of(new QuizAttempt(quiz, answered, 0)));
        service.submit(2L, 3L, answered);
        verify(streaks).record(2L, result.submittedAt());
        verifyNoMoreInteractions(streaks);
    }
}
