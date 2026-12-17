package com.cohortprep.trolyonthi.courses;

import java.util.regex.Pattern;

/**
 * Làm sạch HTML bài giảng ở phía server (defense-in-depth chống XSS) và hỗ trợ trích văn bản thuần
 * để đếm ký tự/từ chính xác mà vẫn tương thích hoàn toàn với bài giảng văn bản thuần.
 */
public final class LectureHtmlSanitizer {

    private static final Pattern DANGEROUS_BLOCK_TAGS = Pattern.compile(
            "(?is)<(script|style|iframe|object|embed|form|svg|math|noscript)\\b[^>]*>.*?</\\1>"
    );
    private static final Pattern DANGEROUS_SINGLE_TAGS = Pattern.compile(
            "(?is)<(script|style|iframe|object|embed|form|svg|link|meta|base)\\b[^>]*/?>"
    );
    private static final Pattern EVENT_HANDLER_ATTR = Pattern.compile(
            "(?i)\\s+on[a-z]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)"
    );
    private static final Pattern DANGEROUS_URI = Pattern.compile(
            "(?i)(javascript|vbscript)\\s*:"
    );
    private static final Pattern DATA_HTML_URI = Pattern.compile(
            "(?i)data\\s*:\\s*text/html"
    );
    private static final Pattern IMG_TAG = Pattern.compile("(?i)<img\\b[^>]*>");
    private static final Pattern HTML_TAG = Pattern.compile("(?s)<[^>]+>");

    private LectureHtmlSanitizer() {
    }

    public static String sanitize(String rawContent) {
        if (rawContent == null) {
            return null;
        }
        String cleaned = rawContent;
        cleaned = DANGEROUS_BLOCK_TAGS.matcher(cleaned).replaceAll("");
        cleaned = DANGEROUS_SINGLE_TAGS.matcher(cleaned).replaceAll("");
        cleaned = EVENT_HANDLER_ATTR.matcher(cleaned).replaceAll("");
        cleaned = DANGEROUS_URI.matcher(cleaned).replaceAll("");
        cleaned = DATA_HTML_URI.matcher(cleaned).replaceAll("");
        cleaned = cleaned.trim();

        if (!hasMeaningfulContent(cleaned)) {
            return null;
        }
        return cleaned;
    }

    public static boolean hasMeaningfulContent(String content) {
        if (content == null || content.isBlank()) {
            return false;
        }
        if (IMG_TAG.matcher(content).find()) {
            return true;
        }
        return !extractPlainText(content).isBlank();
    }

    public static String extractPlainText(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        if (!content.contains("<")) {
            return content.trim();
        }
        String text = HTML_TAG.matcher(content).replaceAll(" ");
        text = text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
        return text.replaceAll("\\s+", " ").trim();
    }
}
