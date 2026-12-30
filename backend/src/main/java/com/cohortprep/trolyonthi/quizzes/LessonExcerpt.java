package com.cohortprep.trolyonthi.quizzes;

import com.cohortprep.trolyonthi.pets.PetDto;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Select passages locally, before sending any lesson text to the chosen provider. */
record LessonExcerpt(List<String> passages, boolean partial) {
    private static final int PASSAGES = 5;
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final Set<String> COMMON = Set.of("ban", "minh", "toi", "hay", "giup", "cho", "voi",
            "gi", "la", "cua", "trong", "ve", "nay", "do", "va", "nhu", "nao", "bai", "hoc", "duoc",
            "giai", "thich", "them", "mot", "vi", "du", "tom", "tat", "noi", "dung", "hoi", "cau",
            "cac", "thanh", "ngan", "de", "on", "thi", "nhung");

    static LessonExcerpt select(String text, PetDto.Chat chat, int limit) {
        if (text.isBlank()) return new LessonExcerpt(List.of(), false);
        if (text.length() <= limit) return new LessonExcerpt(List.of(text), false);

        var query = terms(chat.question());
        var previous = new HashSet<String>();
        for (var turn : chat.history()) previous.addAll(terms(turn.question()));
        // A short answer like "B" may refer to an exercise proposed by the tutor.
        if (query.isEmpty() && !chat.history().isEmpty()) previous.addAll(terms(chat.history().getLast().answer()));

        var blocks = new ArrayList<String>();
        var matches = new ArrayList<Match>();
        for (int start = 0; start < text.length();) {
            int end = boundary(text, start, limit / PASSAGES);
            String block = text.substring(start, end);
            int hits = 0;
            int priorHits = 0;
            for (var term : terms(block)) {
                if (query.contains(term)) hits++;
                if (previous.contains(term)) priorHits++;
            }
            if (hits + priorHits > 0) matches.add(new Match(blocks.size(), hits, priorHits));
            blocks.add(block);
            start = end;
        }

        var selected = new TreeSet<Integer>();
        matches.stream().sorted(Comparator.comparingInt(Match::hits).thenComparingInt(Match::priorHits).reversed())
                .limit(PASSAGES).forEach(m -> selected.add(m.index()));
        // For a broad summary, sample across the lesson, including its conclusion.
        for (int i = 0; selected.size() < PASSAGES && i < PASSAGES; i++) {
            selected.add(i * (blocks.size() - 1) / (PASSAGES - 1));
        }
        return new LessonExcerpt(selected.stream().map(blocks::get).toList(), true);
    }

    static int boundary(String text, int start, int size) {
        int end = start + size;
        if (end >= text.length()) return text.length();
        int space = -1;
        for (int i = end - 1; i > start + size * 2 / 3; i--) {
            if (text.charAt(i) != ' ') continue;
            if (".?!".indexOf(text.charAt(i - 1)) >= 0) return i + 1;
            if (space < 0) space = i + 1;
        }
        if (space > 0) return space;
        return Character.isHighSurrogate(text.charAt(end - 1)) ? end - 1 : end;
    }

    static Set<String> terms(String text) {
        String normalized = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        var words = WORD.matcher(MARKS.matcher(normalized).replaceAll("").replace('đ', 'd'));
        var terms = new HashSet<String>();
        String previous = "";
        while (words.find()) {
            String word = words.group();
            if (COMMON.contains(word)) {
                previous = "";
                continue;
            }
            if (word.length() > 1) terms.add(word);
            if (!previous.isEmpty()) terms.add(previous + " " + word);
            previous = word;
        }
        return terms;
    }

    private record Match(int index, int hits, int priorHits) {}
}
