package com.cohortprep.trolyonthi.pets;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.quizzes.QuizService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PetService {
    private final PetRepository pets;
    private final QuizService quizzes;
    private final PetCourseGuide guide;

    PetService(PetRepository pets, QuizService quizzes, PetCourseGuide guide) {
        this.pets = pets;
        this.quizzes = quizzes;
        this.guide = guide;
    }

    PetDto.Profile get(Long owner) {
        return pets.findById(owner).map(StudentPet::profile).orElse(new PetDto.Profile(true, null));
    }

    @Transactional
    PetDto.Profile skip(Long owner) {
        return pets.findById(owner).orElseGet(() -> pets.save(new StudentPet(owner, null))).profile();
    }

    @Transactional
    PetDto.Profile save(Long owner, PetDto.Settings settings) {
        return pets.save(new StudentPet(owner, settings)).profile();
    }

    PetDto.Reply chat(Long owner, PetDto.Chat data) {
        if (pets.findById(owner).filter(StudentPet::active).isEmpty()) {
            throw new BadRequestException("PET_INACTIVE", "Hãy bật bạn đồng hành trong Tài khoản trước khi trò chuyện.");
        }
        if ((data.courseId() == null) != (data.chapterId() == null)
                || (data.studyCourseId() != null && data.courseId() != null)) {
            throw new BadRequestException("INVALID_LESSON", "Vui lòng mở lại bài học.");
        }
        String context = data.chapterId() == null ? "" : quizzes.source(owner, data.courseId(), data.chapterId());
        if (data.chapterId() != null && context.isBlank()) {
            throw new BadRequestException("EMPTY_LESSON", "Bài học chưa có văn bản. Hãy lưu bài hoặc bỏ chọn gửi bài học.");
        }
        var guidance = guide.resolve(owner, data);
        if (guidance.reply() != null) return guidance.reply();
        return new PetDto.Reply(quizzes.chat(owner, data, context, guidance.titles()), List.of(), guidance.studyCourse());
    }
}
