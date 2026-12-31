package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.common.TooManyRequestsException;
import com.cohortprep.trolyonthi.courses.ChapterService;
import com.cohortprep.trolyonthi.courses.LectureHtmlSanitizer;
import com.cohortprep.trolyonthi.pets.PetDto;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Semaphore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class QuizService {
    private final ChapterService chapters;
    private final QuizRepository repository;
    private final QuizAiClient ai;
    private final AiQuota quota;
    private final Semaphore slots = new Semaphore(4);
    private final Set<Long> pending = new HashSet<>();
    private final Map<Long, Integer> attempts = new HashMap<>();
    private long window;

    QuizService(ChapterService chapters, QuizRepository repository, QuizAiClient ai, AiQuota quota) {
        this.quota = quota;
        this.chapters = chapters;
        this.repository = repository;
        this.ai = ai;
    }

    public AiQuota.Balance balance(Long user) {
        return quota.balance(user);
    }

    public List<QuizDto.Model> models() {
        return ai.models();
    }

    public String source(Long user, Long courseId, Long chapterId) {
        var lecture = chapters.getChapterLecture(user, courseId, chapterId);
        return clean(LectureHtmlSanitizer.extractPlainText(lecture.lectureContent()));
    }

    // Do not keep a database transaction open while waiting for the provider.
    public QuizDto.Draft generate(Long user, QuizDto.Generate data) {
        if (data.count() != 5 && data.count() != 10) {
            throw new BadRequestException("INVALID_COUNT", "Chọn 5 hoặc 10 câu hỏi.");
        }
        var text = source(user, data.courseId(), data.chapterId());
        var model = ai.requireModel(data.model());
        if (data.source().length() > model.maxChars() || !text.contains(data.source())) {
            throw new BadRequestException("SOURCE_CHANGED", "Nguồn không còn phù hợp. Vui lòng tải lại bài học.");
        }
        return withAiSlot(user, () -> {
            quota.reserve(user, data.model(), data.consentVersion());
            var draft = ai.generate(data);
            validate(draft, data.source());
            return draft;
        });
    }

    public String chat(Long user, PetDto.Chat data, String context, List<String> titles) {
        var model = ai.requireModel(data.model());
        int limit = Math.min(5000, model.maxChars());
        return withAiSlot(user, () -> {
            if (data.studyCourseId() == null) {
                var selected = LessonExcerpt.select(context, data, limit);
                quota.reserve(user, data.model(), data.consentVersion());
                return ai.chat(data, selected, titles);
            }
            var search = new CourseExcerpt(data);
            chapters.readStudyLessons(user, data.studyCourseId(), search::read);
            var excerpt = search.select(limit);
            if (excerpt.passages().isEmpty()) {
                return "Môn này chưa có bài nào lưu nội dung văn bản. Hãy lưu nội dung ít nhất một bài rồi hỏi lại nhé.";
            }
            quota.reserve(user, data.model(), data.consentVersion());
            return ai.chat(data, excerpt, titles);
        });
    }

    private <T> T withAiSlot(Long user, java.util.function.Supplier<T> request) {
        acquire(user);
        try {
            return request.get();
        } finally {
            synchronized (this) {
                pending.remove(user);
                slots.release();
            }
        }
    }

    private synchronized void acquire(Long user) {
        long minute = System.currentTimeMillis() / 60000;
        if (minute != window) {
            attempts.clear();
            window = minute;
        }
        if (pending.contains(user) || attempts.getOrDefault(user, 0) >= 5 || !slots.tryAcquire()) {
            throw new TooManyRequestsException("QUIZ_BUSY", "Đang có nhiều yêu cầu. Vui lòng thử lại sau một phút.");
        }
        pending.add(user);
        attempts.merge(user, 1, Integer::sum);
    }

    static String clean(String value) {
        return value.replaceAll("(?U)\\s+", " ").strip();
    }

    static void validate(QuizDto.Draft draft, String source) {
        var prompts = new HashSet<String>();
        for (var question : draft.questions()) {
            var quote = clean(question.quote());
            if (quote.length() < 10 || !source.contains(quote)) {
                throw new BadRequestException("INVALID_QUOTE",
                        "Có trích dẫn không khớp bài giảng. Hãy kiểm tra nguồn hoặc tạo lại.");
            }
            if (!prompts.add(clean(question.prompt()).toLowerCase(Locale.ROOT))
                    || question.options().stream().map(s -> clean(s).toLowerCase(Locale.ROOT)).distinct().count() != 4) {
                throw new BadRequestException("DUPLICATE_QUESTION", "Câu hỏi hoặc lựa chọn bị trùng. Hãy chỉnh sửa hoặc tạo lại.");
            }
        }
    }

    @Transactional
    public QuizDto.Summary save(Long user, QuizDto.Save data) {
        var lecture = chapters.getChapterLecture(user, data.courseId(), data.chapterId());
        validate(data.draft(), clean(LectureHtmlSanitizer.extractPlainText(lecture.lectureContent())));
        return repository.saveAndFlush(new PersonalQuiz(user, lecture.name(), data)).summary();
    }

    @Transactional(readOnly = true)
    public List<QuizDto.Summary> list(Long user) {
        return repository.personalLibrary(user).stream().map(PersonalQuiz::summary).toList();
    }

    @Transactional(readOnly = true)
    public QuizDto.Detail detail(Long user, Long id) {
        return repository.personalSource(id, user)
                .orElseThrow(() -> new ResourceNotFoundException("QUIZ_NOT_FOUND", "Không tìm thấy bộ đề.")).detail();
    }
}
