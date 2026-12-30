package com.cohortprep.trolyonthi.courses;

import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.safety.Cleaner;
import org.jsoup.safety.Safelist;

/**
 * Làm sạch HTML bài giảng ở phía server (defense-in-depth chống XSS) và hỗ trợ trích văn bản thuần
 * để đếm ký tự/từ chính xác mà vẫn tương thích hoàn toàn với bài giảng văn bản thuần.
 */
public final class LectureHtmlSanitizer {

    private static final Cleaner CLEANER = new Cleaner(new Safelist()
            .addTags("p", "br", "div", "span", "h1", "h2", "h3", "h4", "strong", "b", "em", "i",
                    "u", "s", "strike", "sub", "sup", "mark", "code", "pre", "blockquote", "ul", "ol",
                    "li", "hr", "table", "thead", "tbody", "tr", "th", "td", "img", "a", "font",
                    "figure", "figcaption")
            .addAttributes(":all", "style")
            .addAttributes("a", "href").addProtocols("a", "href", "http", "https")
            .addAttributes("font", "color", "size")
            .addAttributes("td", "colspan", "rowspan").addAttributes("th", "colspan", "rowspan")
            .addAttributes("img", "src", "alt"));
    private static final Pattern STYLE = Pattern.compile(
            "(?i)(font-size|color|background-color|text-align|font-weight|font-style|text-decoration)\\s*:\\s*"
            + "([a-z0-9#.% -]{1,60}|rgba?\\([0-9.,% ]{1,60}\\))");
    private static final Pattern IMAGE = Pattern.compile(
            "(?i)/api/v1/courses/[0-9]+/chapters/[0-9]+/lecture/images/[0-9]+|https?://[^\\s]+"
            + "|data:image/(png|jpe?g|gif|webp);base64,[a-z0-9+/]+=*");
    private static final Pattern IMG_TAG = Pattern.compile("(?i)<img\\b[^>]*>");
    private static final Pattern HTML_TAG = Pattern.compile("(?s)<[^>]+>");

    private LectureHtmlSanitizer() {
    }

    public static String sanitize(String rawContent) {
        if (rawContent == null) {
            return null;
        }
        if (!rawContent.contains("<")) return rawContent.isBlank() ? null : rawContent.trim();
        var input = Jsoup.parseBodyFragment(rawContent);
        input.select("script,style,iframe,object,embed,form,svg,math,noscript,template").remove();
        var doc = CLEANER.clean(input);
        doc.outputSettings().prettyPrint(false);
        for (var img : doc.select("img")) {
            if (!IMAGE.matcher(img.attr("src")).matches()) img.remove();
        }
        for (var node : doc.select("[style]")) {
            String css = java.util.Arrays.stream(node.attr("style").split(";")).map(String::strip)
                    .filter(value -> STYLE.matcher(value).matches())
                    .collect(java.util.stream.Collectors.joining("; "));
            if (css.isEmpty()) node.removeAttr("style");
            else node.attr("style", css);
        }
        String cleaned = doc.body().html().trim();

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
