package com.cohortprep.trolyonthi.pets;

import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.CourseService;
import com.cohortprep.trolyonthi.courses.dto.CourseSummaryResponse;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PetCourseGuide {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}+#]+");
    private static final Pattern NUMBER = Pattern.compile(
            "(?:(?:toi |minh )?muon )?(?:on |chon |hoc )?(?:mon (?:hoc )?(?:so |thu )?)?(\\d{1,5})");
    private final CourseService courses;

    PetCourseGuide(CourseService courses) {
        this.courses = courses;
    }

    record Guidance(PetDto.Reply reply, List<String> titles, PetDto.StudyCourse studyCourse) {}

    @Transactional(readOnly = true)
    Guidance resolve(Long owner, PetDto.Chat chat) {
        var mine = courses.listMyCourses(owner);
        String question = normalize(chat.question());
        boolean plan = contains(question, "ke hoach", "lich on", "lich hoc", "lo trinh", "phan bo", "sap xep");
        boolean inventory = inventory(question);
        var selected = matching(mine, question);
        if (chat.studyCourseId() != null) {
            // Never infer permission to read lecture text from the question or previous turns.
            var active = mine.stream().filter(c -> c.id().equals(chat.studyCourseId())).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("COURSE_NOT_FOUND", "Hãy chọn lại môn học để ôn tập."));
            if (question.equals("xem cac bai trong mon nay")) return outline(owner, active);
            if (inventory && !plan && selected.isEmpty()) return catalog(mine);
            if (selected.size() == 1 && isSelection(question, selected.getFirst())) {
                return outline(owner, selected.getFirst());
            }
            if (contains(question, "danh sach bai", "danh sach buoi", "bao nhieu bai", "bao nhieu buoi")) {
                return outline(owner, active);
            }
            return new Guidance(null, titles(owner, mine, List.of(active)), studyCourse(active));
        }
        if (inventory && !plan && selected.isEmpty()) return catalog(mine);

        if (selected.isEmpty() && !chat.history().isEmpty()) {
            var last = chat.history().getLast();
            String previous = normalize(last.question());
            var number = NUMBER.matcher(question.replace("mon dau tien", "mon 1"));
            if (inventory(previous) && last.answer().startsWith("Bạn có ") && number.matches()) {
                int index = Integer.parseInt(number.group(1)) - 1;
                if (index < 0 || index >= mine.size()) return catalog(mine);
                return outline(owner, mine.get(index));
            }
            if (!inventory && (plan || contains(question, "mon nay", "mon do", "mon vua roi", "cac bai",
                    "nhung bai", "buoi nay", "bai nao", "buoi nao", "bai dau tien", "phan vua hoc", "hoi minh"))) {
                for (var turn : chat.history().reversed()) {
                    String prior = normalize(turn.question());
                    if (inventory(prior)) break;
                    selected = matching(mine, prior);
                    if (selected.isEmpty()) selected = matching(mine, normalize(turn.answer()));
                    if (!selected.isEmpty()) break;
                }
            }
        }

        if (selected.size() == 1 && !plan) {
            var course = selected.getFirst();
            if (isSelection(question, course)
                    || contains(question, "bai nao", "bai gi", "buoi nao", "bao nhieu bai", "bao nhieu buoi",
                            "may bai", "may buoi", "danh sach bai", "danh sach buoi", "co nhung gi", "xem cac bai")) {
                return outline(owner, course);
            }
        }

        if (chat.courseId() != null && selected.isEmpty()) {
            selected = mine.stream().filter(c -> c.id().equals(chat.courseId())).toList();
        }
        if (selected.isEmpty() && !inventory && !(plan && contains(question, "mon", "cua toi", "cua minh", "tat ca"))) {
            return new Guidance(null, List.of(), null);
        }
        return new Guidance(null, titles(owner, mine, selected), null);
    }

    private static boolean isSelection(String question, CourseSummaryResponse course) {
        String name = shortName(course);
        return question.equals(name) || question.equals(normalize(course.name()))
                || question.equals("mon " + name) || question.equals("on " + name)
                || question.equals("on mon " + name) || question.equals("hoc " + name)
                || question.equals("chon mon " + name) || question.equals("doi sang " + name);
    }

    private static PetDto.StudyCourse studyCourse(CourseSummaryResponse course) {
        return new PetDto.StudyCourse(course.id(), course.name());
    }

    private List<String> titles(Long owner, List<CourseSummaryResponse> mine, List<CourseSummaryResponse> selected) {
        var relevant = selected.isEmpty() ? mine : selected;
        var titles = new ArrayList<String>();
        if (mine.isEmpty()) titles.add("Tài khoản chưa có môn học.");
        for (var course : relevant) {
            titles.add(course.name() + " · " + counts(course));
            if (selected.size() == 1) {
                for (var row : courses.outline(owner, course.id())) {
                    titles.add(row.sessionName() + " / " + (row.chapterId() == null ? "Chưa có bài" : row.chapterName()));
                }
            }
        }
        int remaining = 2000;
        int end = 0;
        while (end < titles.size() && titles.get(end).length() <= remaining) {
            remaining -= titles.get(end).length();
            end++;
        }
        return List.copyOf(titles.subList(0, end));
    }

    private Guidance catalog(List<CourseSummaryResponse> mine) {
        String answer = mine.isEmpty()
                ? "Bạn chưa có môn học nào. Vào Môn học và chọn Thêm môn học để bắt đầu nhé."
                : "Bạn có " + mine.size() + " môn học. Chọn môn bằng tên hoặc số thứ tự. Khi bạn hỏi, mình sẽ tự tìm trong các bài đã lưu của môn đó.";
        var links = mine.stream().map(c -> new PetDto.StudyLink(c.id(), null, c.name(), counts(c))).toList();
        return new Guidance(new PetDto.Reply(answer, links, null), List.of(), null);
    }

    private Guidance outline(Long owner, CourseSummaryResponse course) {
        var links = courses.outline(owner, course.id()).stream().map(row ->
                row.chapterId() == null
                        ? new PetDto.StudyLink(course.id(), null, row.sessionName(), "Chưa có bài học")
                        : new PetDto.StudyLink(course.id(), row.chapterId(), row.chapterName(), row.sessionName())).toList();
        String answer = course.name() + " · " + counts(course) + ". "
                + (course.chapterCount() == 0 ? "Hãy thêm bài học trong Môn học để bắt đầu nhé."
                : "Bạn cứ hỏi ngay tại đây. Mình sẽ tự tìm nội dung trong các bài đã lưu của môn này.");
        var studyCourse = studyCourse(course);
        return new Guidance(new PetDto.Reply(answer, links, studyCourse), List.of(), studyCourse);
    }

    private static String counts(CourseSummaryResponse course) {
        return course.sessionCount() + " buổi · " + course.chapterCount() + " bài học";
    }

    private static boolean inventory(String text) {
        return text.equals("mon hoc") || text.equals("on mon")
                || contains(text, "nhung mon", "cac mon", "danh sach mon", "mon hoc cua", "mon cua toi",
                        "co mon", "mon nao", "mon hoc nao", "may mon", "bao nhieu mon", "mon gi", "mon hoc gi",
                        "mon cua minh", "mon trong he thong", "mon hoc trong he thong", "mon hoc co trong",
                        "mon co trong", "mon da tao", "mon da luu", "mon dang hoc", "mon hoc hien co",
                        "hom nay nen on gi", "hom nay nen hoc gi", "nen hoc gi hom nay", "nen on gi hom nay");
    }

    private static List<CourseSummaryResponse> matching(List<CourseSummaryResponse> mine, String text) {
        var matches = mine.stream().filter(c -> {
            String name = shortName(c);
            return !name.isBlank() && contains(text, name);
        }).toList();
        // Prefer "Toán rời rạc" over "Toán" when the longer title is the one requested.
        return matches.stream().filter(c -> matches.stream().noneMatch(other ->
                !shortName(other).equals(shortName(c)) && contains(shortName(other), shortName(c)))).toList();
    }

    private static String shortName(CourseSummaryResponse course) {
        return normalize(course.name().replaceFirst(" · Mẫu AI$", ""));
    }

    private static boolean contains(String text, String... phrases) {
        String padded = " " + text + " ";
        for (String phrase : phrases) if (padded.contains(" " + phrase + " ")) return true;
        return false;
    }

    private static String normalize(String text) {
        String decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return SEPARATORS.matcher(MARKS.matcher(decomposed).replaceAll("").replace('đ', 'd')).replaceAll(" ").strip();
    }
}
