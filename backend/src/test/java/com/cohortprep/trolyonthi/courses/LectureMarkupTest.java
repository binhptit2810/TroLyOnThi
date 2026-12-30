package com.cohortprep.trolyonthi.courses;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class LectureMarkupTest {
    @Test void permitsOnlyEditorMarkupAndSafeUrls() {
        var cleaned = LectureHtmlSanitizer.sanitize("""
                <p style="color: red; position: fixed" onclick="ignored">Hello</p>
                <svg><title>removed</title></svg><a href="javascript:void(0)">link</a>
                <img src="data:text/html,ignored"><a href="https://example.org">safe</a>
                <img src="/api/v1/courses/1/chapters/2/lecture/images/3" onerror="ignored">
                """);
        assertThat(cleaned).contains("color: red", "Hello", "https://example.org", "/lecture/images/3")
                .doesNotContain("onclick", "onerror", "javascript", "data:", "position", "removed");
        assertThat(LectureHtmlSanitizer.sanitize(cleaned)).isEqualTo(cleaned);
    }
}
