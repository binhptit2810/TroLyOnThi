package com.cohortprep.trolyonthi.quizzes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.cohortprep.trolyonthi.courses.ChapterService;
import com.cohortprep.trolyonthi.courses.dto.StudyLesson;
import com.cohortprep.trolyonthi.pets.PetDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class CourseExcerptTest {
    private static PetDto.Chat chat(String text) {
        return new PetDto.Chat("test", text, null, null, List.of(), 78L);
    }

    @Test
    void combinesLessonsAndKeepsTitlesButNotHtmlOrImageUrls() throws Exception {
        var chat = chat("Tóm tắt các bài đã lưu");
        var search = new CourseExcerpt(chat);
        search.read(new StudyLesson("Buổi A", "Bài mở đầu", "<p>Giá trị 712</p><img src=\"private.png\">"));
        search.read(new StudyLesson("Buổi A", "Chưa ghi", null));
        search.read(new StudyLesson("Buổi B", "Ứng dụng", "Mã PT-84"));
        var result = search.select(5000);
        assertThat(result.partial()).isFalse();
        assertThat(result.passages()).containsExactly("Bài 1 · Buổi A · Bài mở đầu\nGiá trị 712",
                "Bài 3 · Buổi B · Ứng dụng\nMã PT-84");
        var mapper = new ObjectMapper();
        var messages = TutorPrompt.messages(mapper, chat, result, List.of("Cơ sở dữ liệu"));
        var input = mapper.readTree(messages.getLast().get("content"));
        assertThat(input.path("trichDoan").size()).isEqualTo(2);
        assertThat(input.toString()).doesNotContain("private.png", "studyCourseId");
    }

    @Test
    void findsMatchingMaterialPastTheCandidateLimitAndPreservesUnicode() {
        var search = new CourseExcerpt(chat("Mã thí nghiệm trọng lực ghi ở đâu?"));
        search.read(new StudyLesson("Mở đầu", "Ví dụ", "🎓".repeat(90000)));
        search.read(new StudyLesson("Buổi cuối", "Thực hành", "Mã thí nghiệm trọng lực là G-842."));
        var result = search.select(5000);
        assertThat(result.partial()).isTrue();
        assertThat(String.join("", result.passages())).contains("G-842").hasSizeLessThanOrEqualTo(5000);
        assertThat(result.passages()).noneMatch(p -> Character.isHighSurrogate(p.charAt(p.length() - 1)));
    }

    @Test
    void aSingleLargeLessonCannotDisplaceTheOtherLessons() {
        var search = new CourseExcerpt(chat("Tóm tắt nội dung quản lý kho"));
        search.read(new StudyLesson("A", "Quản lý kho", "Quản lý kho. ".repeat(12000)));
        search.read(new StudyLesson("B", "Giao nhận", "Cần biên nhận."));
        assertThat(String.join("", search.select(5000).passages())).contains("Cần biên nhận.");
    }

    @Test
    void selectsRequestedLessonNumberEvenWhenOtherMaterialIsLong() {
        var search = new CourseExcerpt(chat("Tóm tắt bài số 17"));
        for (int i = 1; i <= 20; i++) search.read(new StudyLesson("Buổi chung", "Mục " + i, "Ghi chú ".repeat(100)));
        assertThat(String.join("", search.select(5000).passages())).contains("Bài 17 · Buổi chung · Mục 17");
    }

    @Test
    void emptyCourseDoesNotCallProviderAndOnlySelectedCourseIsRead() {
        var client = mock(QuizAiClient.class);
        var chapters = mock(ChapterService.class);
        var service = new QuizService(chapters, null, client, mock(AiQuota.class));
        when(client.requireModel("test")).thenReturn(new QuizDto.Model("test", "Test", true, 5000));
        doAnswer(call -> {
            Consumer<StudyLesson> read = call.getArgument(2);
            read.accept(new StudyLesson("Buổi A", "Hình", "<img src='test'>"));
            return null;
        }).when(chapters).readStudyLessons(eq(13L), eq(78L), any());
        assertThat(service.chat(13L, chat("Tóm tắt"), "", List.of())).contains("chưa có bài");
        verify(chapters).readStudyLessons(eq(13L), eq(78L), any());
        verify(client, never()).chat(any(), any(), anyList());
    }
}
