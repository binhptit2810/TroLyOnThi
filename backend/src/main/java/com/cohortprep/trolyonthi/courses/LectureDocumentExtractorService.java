package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.dto.LectureDocumentExtractionResponse;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

@Service
public class LectureDocumentExtractorService {

    public static final long MAX_DOCUMENT_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final int MAX_XML_UNCOMPRESSED_BYTES = 15 * 1024 * 1024; // Chống ZIP bomb
    private static final int MAX_EXTRACTED_CHARS = 200_000;

    private final CourseService courseService;
    private final ChapterRepository chapterRepository;

    public LectureDocumentExtractorService(CourseService courseService, ChapterRepository chapterRepository) {
        this.courseService = courseService;
        this.chapterRepository = chapterRepository;
    }

    @Transactional(readOnly = true)
    public LectureDocumentExtractionResponse extractDocument(
            Long ownerId,
            Long courseId,
            Long chapterId,
            MultipartFile file
    ) {
        Course course = courseService.getOwnedCourse(courseId, ownerId);
        chapterRepository.findByIdAndCourseId(chapterId, course.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CHAPTER_NOT_FOUND",
                        "Không tìm thấy chương trong môn học này."
                ));

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_DOCUMENT", "Vui lòng chọn tệp tài liệu PDF, DOCX hoặc TXT.");
        }
        if (file.getSize() > MAX_DOCUMENT_BYTES) {
            throw new BadRequestException(
                    "DOCUMENT_TOO_LARGE",
                    "Kích thước tệp vượt quá giới hạn 10 MB."
            );
        }

        String originalName = file.getOriginalFilename() == null ? "tai-lieu" : file.getOriginalFilename().trim();
        String lowerName = originalName.toLowerCase(Locale.ROOT);

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("DOCUMENT_READ_FAILED", "Không thể đọc dữ liệu tệp tài liệu.");
        }

        String fileType;
        Integer pageCount = null;
        String rawText;
        boolean possiblyScanned = false;
        String warning = null;

        if (lowerName.endsWith(".pdf")) {
            if (!isPdfMagic(bytes)) {
                throw new BadRequestException(
                        "UNSUPPORTED_DOCUMENT_TYPE",
                        "Tệp không phải định dạng PDF hợp lệ."
                );
            }
            fileType = "PDF";
            PdfExtraction pdfResult = extractPdf(bytes);
            pageCount = pdfResult.pageCount();
            rawText = pdfResult.text();
            int minExpectedChars = Math.min(200, Math.max(40, pageCount * 20));
            if (pageCount > 0 && rawText.length() < minExpectedChars) {
                possiblyScanned = true;
                warning = "Tệp PDF này có thể là ảnh scan hoặc chứa rất ít lớp chữ ("
                        + rawText.length()
                        + " ký tự / "
                        + pageCount
                        + " trang). Bạn nên dán hoặc gõ bổ sung nội dung văn bản vào trình soạn thảo để AI sinh câu hỏi chính xác.";
            }
        } else if (lowerName.endsWith(".docx")) {
            if (!isZipMagic(bytes)) {
                throw new BadRequestException(
                        "UNSUPPORTED_DOCUMENT_TYPE",
                        "Tệp không phải định dạng DOCX hợp lệ."
                );
            }
            fileType = "DOCX";
            rawText = extractDocx(bytes);
            if (rawText.isBlank()) {
                warning = "Không tìm thấy nội dung văn bản trong tệp DOCX này. Bạn có thể dán trực tiếp văn bản vào bài giảng.";
            }
        } else if (lowerName.endsWith(".txt") || lowerName.endsWith(".md")) {
            if (containsBinaryNullByte(bytes)) {
                throw new BadRequestException(
                        "UNSUPPORTED_DOCUMENT_TYPE",
                        "Tệp TXT chứa dữ liệu nhị phân không hợp lệ."
                );
            }
            fileType = "TXT";
            rawText = extractTxt(bytes);
        } else {
            throw new BadRequestException(
                    "UNSUPPORTED_DOCUMENT_TYPE",
                    "Chỉ hỗ trợ trích xuất tệp định dạng PDF, DOCX hoặc TXT (tối đa 10 MB)."
            );
        }

        String normalizedText = normalizeExtractedText(rawText);
        if (normalizedText.length() > MAX_EXTRACTED_CHARS) {
            normalizedText = normalizedText.substring(0, MAX_EXTRACTED_CHARS).trim();
            String truncateMsg = "Tài liệu rất dài nên hệ thống đã trích xuất 200.000 ký tự đầu tiên.";
            warning = warning == null ? truncateMsg : warning + " " + truncateMsg;
        }

        String extractedHtml = convertPlainTextToCleanHtml(normalizedText);
        int charCount = normalizedText.length();
        int wordCount = normalizedText.isBlank() ? 0 : normalizedText.split("\\s+").length;

        return new LectureDocumentExtractionResponse(
                originalName,
                fileType,
                file.getSize(),
                pageCount,
                normalizedText,
                extractedHtml,
                charCount,
                wordCount,
                possiblyScanned,
                warning
        );
    }

    private record PdfExtraction(int pageCount, String text) {
    }

    private PdfExtraction extractPdf(byte[] bytes) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            if (document.isEncrypted()) {
                throw new BadRequestException(
                        "PDF_ENCRYPTED",
                        "Tệp PDF đang được bảo vệ bằng mật khẩu nên không thể trích xuất tự động."
                );
            }
            int pages = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);
            return new PdfExtraction(pages, text == null ? "" : text);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException(
                    "PDF_PARSE_FAILED",
                    "Không thể đọc nội dung tệp PDF. Vui lòng kiểm tra tệp có bị hỏng hay không."
            );
        }
    }

    private String extractDocx(byte[] bytes) {
        byte[] documentXml = null;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equalsIgnoreCase(entry.getName())) {
                    documentXml = readLimitedZipEntry(zis, MAX_XML_UNCOMPRESSED_BYTES);
                    break;
                }
            }
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException(
                    "DOCX_PARSE_FAILED",
                    "Không thể giải nén tệp DOCX. Vui lòng kiểm tra định dạng tệp."
            );
        }

        if (documentXml == null) {
            throw new BadRequestException(
                    "DOCX_PARSE_FAILED",
                    "Tệp DOCX không hợp lệ (thiếu word/document.xml)."
            );
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setExpandEntityReferences(false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(documentXml));
            List<String> paragraphs = new ArrayList<>();
            NodeList pNodes = doc.getElementsByTagNameNS("*", "p");
            for (int i = 0; i < pNodes.getLength(); i++) {
                StringBuilder line = new StringBuilder();
                collectDocxParagraphText(pNodes.item(i), line);
                String trimmed = line.toString().trim();
                if (!trimmed.isEmpty()) {
                    paragraphs.add(trimmed);
                }
            }
            return String.join("\n\n", paragraphs);
        } catch (ParserConfigurationException | SAXException | IOException ex) {
            throw new BadRequestException(
                    "DOCX_PARSE_FAILED",
                    "Không thể phân tích nội dung XML của tệp DOCX."
            );
        }
    }

    private static void collectDocxParagraphText(Node node, StringBuilder out) {
        NodeList children = node.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            String localName = child.getLocalName();
            if ("t".equals(localName)) {
                out.append(child.getTextContent());
            } else if ("tab".equals(localName)) {
                out.append(' ');
            } else if ("br".equals(localName) || "cr".equals(localName)) {
                out.append('\n');
            } else if (child.hasChildNodes()) {
                collectDocxParagraphText(child, out);
            }
        }
    }

    private static byte[] readLimitedZipEntry(ZipInputStream zis, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = zis.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new BadRequestException(
                        "DOCUMENT_TOO_LARGE",
                        "Nội dung giải nén của tệp DOCX quá lớn."
                );
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static String extractTxt(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        return text;
    }

    private static String normalizeExtractedText(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String cleaned = raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "");
        String[] rawLines = cleaned.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        int emptyStreak = 0;
        for (String line : rawLines) {
            String trimmedLine = line.replaceAll("[ \\t]+", " ").trim();
            if (trimmedLine.isEmpty()) {
                emptyStreak++;
                if (emptyStreak <= 1 && !sb.isEmpty()) {
                    sb.append("\n\n");
                }
            } else {
                if (!sb.isEmpty() && emptyStreak == 0) {
                    sb.append('\n');
                }
                sb.append(trimmedLine);
                emptyStreak = 0;
            }
        }
        return sb.toString().trim();
    }

    private static String convertPlainTextToCleanHtml(String plainText) {
        if (plainText == null || plainText.isBlank()) {
            return "";
        }
        String escaped = plainText
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
        String[] blocks = escaped.split("\\n{2,}");
        StringBuilder html = new StringBuilder();
        for (String block : blocks) {
            String trimmed = block.trim();
            if (!trimmed.isEmpty()) {
                html.append("<p>").append(trimmed.replace("\n", "<br />")).append("</p>");
            }
        }
        return html.toString();
    }

    private static boolean isPdfMagic(byte[] bytes) {
        return bytes.length >= 5
                && bytes[0] == '%'
                && bytes[1] == 'P'
                && bytes[2] == 'D'
                && bytes[3] == 'F'
                && bytes[4] == '-';
    }

    private static boolean isZipMagic(byte[] bytes) {
        return bytes.length >= 4
                && bytes[0] == 'P'
                && bytes[1] == 'K'
                && (bytes[2] == 3 || bytes[2] == 5 || bytes[2] == 7)
                && (bytes[3] == 4 || bytes[3] == 6 || bytes[3] == 8);
    }

    private static boolean containsBinaryNullByte(byte[] bytes) {
        int limit = Math.min(bytes.length, 4096);
        for (int i = 0; i < limit; i++) {
            if (bytes[i] == 0) {
                return true;
            }
        }
        return false;
    }
}
