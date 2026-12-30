package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.courses.LectureHtmlSanitizer;
import com.cohortprep.trolyonthi.courses.dto.StudyLesson;
import com.cohortprep.trolyonthi.pets.PetDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.regex.Pattern;

/** Per-question search over a single owned course. Retain only the most useful passages. */
final class CourseExcerpt {
    private static final int MAX_CANDIDATES = 128;
    private static final int BLOCK_SIZE = 650;
    private static final Pattern NUMBER = Pattern.compile("(?iu)\\bb[àa]i\\s+(?:s[ốo]\\s+)?0*(\\d{1,6})\\b");
    private record Block(int lesson, int start, int score, String text) {}
    private static final Comparator<Block> ORDER = Comparator.comparingInt(Block::score).reversed()
            .thenComparingInt(Block::start).thenComparingInt(Block::lesson);

    private final PriorityQueue<Block> bestPerLesson = new PriorityQueue<>(ORDER.reversed());
    private final PriorityQueue<Block> extra = new PriorityQueue<>(ORDER.reversed());
    private final Set<String> query;
    private final Set<String> history = new HashSet<>();
    private final Set<Integer> requested = new HashSet<>();
    private int lessonCount;
    private int blockCount;

    CourseExcerpt(PetDto.Chat chat) {
        query = LessonExcerpt.terms(chat.question());
        var numbers = NUMBER.matcher(chat.question());
        while (numbers.find()) requested.add(Integer.parseInt(numbers.group(1)));
        for (var turn : chat.history()) history.addAll(LessonExcerpt.terms(turn.question()));
        if (query.isEmpty() && !chat.history().isEmpty()) {
            history.addAll(LessonExcerpt.terms(chat.history().getLast().answer()));
        }
    }

    void read(StudyLesson lesson) {
        int number = ++lessonCount;
        String text = QuizService.clean(LectureHtmlSanitizer.extractPlainText(lesson.content()));
        if (text.isEmpty()) return;
        String title = "Bài " + number + " · " + lesson.sessionName() + " · " + lesson.chapterName();
        int titleScore = score(title) * 2 + (requested.contains(number) ? 100_000 : 0);
        Block best = null;
        for (int start = 0; start < text.length();) {
            int end = LessonExcerpt.boundary(text, start, BLOCK_SIZE);
            String passage = text.substring(start, end);
            var block = new Block(number, start, titleScore + score(passage), title + "\n" + passage);
            if (best == null || ORDER.compare(block, best) < 0) {
                if (best != null) retain(extra, best);
                best = block;
            } else {
                retain(extra, block);
            }
            blockCount++;
            start = end;
        }
        // A single very long lesson must not crowd other lessons out of a course summary.
        retain(bestPerLesson, best);
    }

    private static void retain(PriorityQueue<Block> queue, Block block) {
        queue.add(block);
        if (queue.size() > MAX_CANDIDATES) queue.poll();
    }

    private int score(String text) {
        int score = 0;
        for (var term : LessonExcerpt.terms(text)) {
            if (query.contains(term)) score += 8;
            else if (history.contains(term)) score++;
        }
        return score;
    }

    LessonExcerpt select(int limit) {
        var selected = new ArrayList<Block>();
        for (var queue : java.util.List.of(bestPerLesson, extra)) {
            for (var block : queue.stream().sorted(ORDER).toList()) {
                if (block.text().length() > limit) continue;
                selected.add(block);
                limit -= block.text().length();
            }
        }
        selected.sort(Comparator.comparingInt(Block::lesson).thenComparingInt(Block::start));
        return new LessonExcerpt(selected.stream().map(Block::text).toList(), selected.size() < blockCount);
    }
}
