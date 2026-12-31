package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.CourseRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class PersonalQuizService {
    private final QuizRepository quizzes;
    private final CourseRepository courses;

    PersonalQuizService(QuizRepository quizzes, CourseRepository courses) {
        this.quizzes = quizzes;
        this.courses = courses;
    }

    public QuizDto.Summary create(Long user, QuizDto.Edit data) {
        if (data.courseId() != null && !courses.existsByIdAndOwnerId(data.courseId(), user)) {
            throw new ResourceNotFoundException("COURSE_NOT_FOUND", "Không tìm thấy môn học.");
        }
        return quizzes.saveAndFlush(PersonalQuiz.manual(user, data, validate(data.draft(), List.of()))).summary();
    }

    public QuizDto.Summary edit(Long user, Long id, QuizDto.Edit data) {
        var source = owned(user, id);
        var questions = validate(data.draft(), source.detail().questions());
        return quizzes.saveAndFlush(source.replace(data.title(), questions)).summary();
    }

    public void delete(Long user, Long id) {
        owned(user, id).retire();
    }

    private PersonalQuiz owned(Long user, Long id) {
        return quizzes.lockPersonal(id, user).orElseThrow(() ->
                new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy đề hoặc đề đã được cập nhật."));
    }

    static List<QuizDto.Question> validate(QuizDto.EditDraft draft, List<QuizDto.Question> source) {
        var questions = draft.questions().stream().map(QuizDto.EditQuestion::question).toList();
        var quotes = new java.util.ArrayList<>(source.stream().map(QuizDto.Question::quote).toList());
        for (var q : questions) {
            if (!q.quote().isEmpty() && !quotes.remove(q.quote())) {
                throw new BadRequestException("INVALID_QUOTE", "Chỉ giữ được trích dẫn từ đề gốc.");
            }
        }
        validateContent(questions);
        return questions;
    }

    static void validateContent(List<QuizDto.Question> questions) {
        var prompts = new HashSet<String>();
        for (var q : questions) {
            var prompt = QuizService.clean(q.prompt()).toLowerCase(Locale.ROOT);
            if (prompt.isEmpty() || !prompts.add(prompt) || q.options().stream()
                    .map(s -> QuizService.clean(s).toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty()).distinct().count() != 4) {
                throw new BadRequestException("DUPLICATE_QUESTION", "Kiểm tra câu hỏi và bốn phương án không trùng nhau.");
            }
        }
    }
}
