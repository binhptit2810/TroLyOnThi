package com.cohortprep.trolyonthi.pets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.cohortprep.trolyonthi.courses.CourseService;
import com.cohortprep.trolyonthi.courses.dto.CourseOutlineRow;
import com.cohortprep.trolyonthi.courses.dto.CourseSummaryResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

class PetCourseGuideTest {
    private final CourseService courses = mock(CourseService.class);
    private final PetCourseGuide guide = new PetCourseGuide(courses);
    private final CourseSummaryResponse db = new CourseSummaryResponse(11L, "Cơ sở dữ liệu · Mẫu AI", 2, 1, null, null);
    private final CourseSummaryResponse math = new CourseSummaryResponse(12L, "Toán", 0, 0, null, null);

    private PetCourseGuide.Guidance ask(String text, PetDto.Turn... history) {
        return guide.resolve(1L, new PetDto.Chat("local", text, null, null, List.of(history), null));
    }

    @Test
    void inventoryReflectsADeletionAndDoesNotTrustPreviousAnswers() {
        when(courses.listMyCourses(1L)).thenReturn(List.of(db, math)).thenReturn(List.of(math));
        String question = "ôn những môn học có ttrong hệ thôngas";
        var result = ask(question, new PetDto.Turn("Môn học", "Bạn có Hóa học"));
        assertThat(result.reply().links()).extracting(PetDto.StudyLink::title).containsExactly(db.name(), math.name());
        assertThat(result.titles()).isEmpty();
        assertThat(ask("mon cua minh").reply().links()).extracting(PetDto.StudyLink::title).containsExactly(math.name());
    }

    @Test
    void numbersAndVietnameseAliasesResolveAgainstOwnedTitlesOnly() {
        when(courses.listMyCourses(1L)).thenReturn(List.of(db, math));
        when(courses.outline(1L, 11L)).thenReturn(List.of(new CourseOutlineRow("Buổi A", 91L, "Khóa chính"),
                new CourseOutlineRow("Buổi B", null, null)));
        var history = new PetDto.Turn("Môn của mình", ask("Môn của mình").reply().answer());
        var detail = ask("1", history).reply();
        assertThat(detail.links()).extracting(PetDto.StudyLink::title).containsExactly("Khóa chính", "Buổi B");
        assertThat(ask("co so du lieu").reply()).isEqualTo(detail);
        assertThat(ask("Môn thứ 2", history).reply().answer()).contains("0 bài học");
        assertThat(ask("2", new PetDto.Turn("Hỏi mình", "1+1 bằng mấy?")).reply()).isNull();
        assertThat(ask("Lập kế hoạch cho môn này", new PetDto.Turn("1", detail.answer())).titles())
                .contains("Buổi A / Khóa chính").noneMatch(t -> t.contains("Toán"));
        assertThat(ask("Hỏi mình một câu về môn này", new PetDto.Turn("1", detail.answer()),
                new PetDto.Turn("Giải thích nhé", "Bạn muốn ôn gì?")).titles()).contains("Buổi A / Khóa chính");
        assertThat(ask("Lập kế hoạch ôn các môn của mình", new PetDto.Turn("1", detail.answer())).titles())
                .extracting(title -> title.split(" · ")[0]).containsExactly("Cơ sở dữ liệu", "Toán");
    }

    @Test
    void onlyRelevantMetadataReachesTutorAndItIsBounded() {
        when(courses.listMyCourses(1L)).thenReturn(List.of(db, math));
        when(courses.outline(1L, 11L)).thenReturn(java.util.Collections.nCopies(100,
                new CourseOutlineRow("Lý thuyết", 91L, "Khóa chính và khóa ngoại")));
        var titles = ask("Giúp mình lập kế hoạch ôn Cơ sở dữ liệu").titles();
        assertThat(String.join("", titles)).contains("Khóa chính").doesNotContain("Toán").hasSizeLessThanOrEqualTo(2000);
        assertThat(ask("Giải thích vòng lặp for").titles()).isEmpty();
        assertThat(ask("Lên lịch ôn các môn của mình").titles()).hasSize(2);
        verify(courses, times(1)).outline(1L, 11L);
    }
}
