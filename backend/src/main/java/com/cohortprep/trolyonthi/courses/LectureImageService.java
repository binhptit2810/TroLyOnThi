package com.cohortprep.trolyonthi.courses;

import com.cohortprep.trolyonthi.common.BadRequestException;
import com.cohortprep.trolyonthi.common.ResourceNotFoundException;
import com.cohortprep.trolyonthi.courses.dto.LectureImageResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LectureImageService {

    public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final int MAX_REDIRECTS = 2;

    private final CourseService courseService;
    private final ChapterRepository chapterRepository;
    private final LectureImageRepository lectureImageRepository;
    private final HttpClient httpClient;
    private final LectureImageStorage storage;

    public LectureImageService(
            CourseService courseService,
            ChapterRepository chapterRepository,
            LectureImageRepository lectureImageRepository,
            LectureImageStorage storage
    ) {
        this.storage = storage;
        this.courseService = courseService;
        this.chapterRepository = chapterRepository;
        this.lectureImageRepository = lectureImageRepository;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Transactional
    public LectureImageResponse uploadImage(Long ownerId, Long courseId, Long chapterId, MultipartFile file) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_IMAGE", "Vui lòng chọn tệp ảnh hợp lệ để tải lên.");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new BadRequestException("IMAGE_TOO_LARGE", "Kích thước ảnh vượt quá giới hạn 5 MB.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("IMAGE_READ_FAILED", "Không thể đọc dữ liệu tệp ảnh.");
        }

        String detectedType = detectSafeImageMimeType(bytes);
        if (detectedType == null) {
            throw new BadRequestException(
                    "UNSUPPORTED_IMAGE_TYPE",
                    "Chỉ hỗ trợ định dạng ảnh PNG, JPEG, WebP hoặc GIF."
            );
        }

        String safeName = sanitizeFileName(file.getOriginalFilename(), detectedType);
        return store(courseId, chapter, detectedType, safeName, bytes);
    }

    @Transactional
    public LectureImageResponse importImageFromUrl(Long ownerId, Long courseId, Long chapterId, String rawUrl) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        URI currentUri = parseAndValidatePublicHttpUri(rawUrl);

        try {
            HttpResponse<InputStream> response = null;
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                HttpRequest request = HttpRequest.newBuilder(currentUri)
                        .timeout(Duration.ofSeconds(8))
                        .header("User-Agent", "TroLyOnThi/1.0")
                        .header("Accept", "image/png,image/jpeg,image/webp,image/gif,image/*;q=0.8")
                        .GET()
                        .build();
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
                int status = response.statusCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    closeQuietly(response.body());
                    String location = response.headers().firstValue("Location").orElse(null);
                    if (location == null || hop == MAX_REDIRECTS) {
                        throw new BadRequestException("IMAGE_IMPORT_FAILED", "Không thể tải ảnh từ đường dẫn này.");
                    }
                    currentUri = parseAndValidatePublicHttpUri(currentUri.resolve(location).toString());
                    continue;
                }
                break;
            }

            if (response == null || response.statusCode() < 200 || response.statusCode() >= 300) {
                if (response != null) {
                    closeQuietly(response.body());
                }
                throw new BadRequestException("IMAGE_IMPORT_FAILED", "Trang nguồn từ chối hoặc không tìm thấy ảnh.");
            }

            byte[] bytes = readLimitedBytes(response.body(), MAX_IMAGE_BYTES);
            String detectedType = detectSafeImageMimeType(bytes);
            if (detectedType == null) {
                throw new BadRequestException(
                        "UNSUPPORTED_IMAGE_TYPE",
                        "Đường dẫn không trả về ảnh hợp lệ (PNG, JPEG, WebP, GIF)."
                );
            }

            String path = currentUri.getPath();
            String candidateName = (path != null && path.contains("/"))
                    ? path.substring(path.lastIndexOf('/') + 1)
                    : "imported-image";
            String safeName = sanitizeFileName(candidateName, detectedType);

            return store(courseId, chapter, detectedType, safeName, bytes);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BadRequestException("IMAGE_IMPORT_FAILED", "Quá trình tải ảnh từ trang nguồn bị gián đoạn.");
        } catch (IOException ex) {
            throw new BadRequestException("IMAGE_IMPORT_FAILED", "Không thể tải ảnh từ trang nguồn.");
        }
    }

    private LectureImageResponse store(Long courseId, Chapter chapter, String type, String name, byte[] bytes) {
        LectureImage image = new LectureImage(chapter, type, name, bytes);
        storage.externalize(image);
        return LectureImageResponse.from(courseId, chapter.getId(), lectureImageRepository.saveAndFlush(image));
    }

    public record ImageContent(String contentType, byte[] bytes) {}

    @Transactional(readOnly = true)
    public ImageContent getOwnedImage(Long ownerId, Long courseId, Long chapterId, Long imageId) {
        Chapter chapter = getOwnedChapter(ownerId, courseId, chapterId);
        LectureImage image = lectureImageRepository.findByIdAndChapterId(imageId, chapter.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "LECTURE_IMAGE_NOT_FOUND",
                        "Không tìm thấy ảnh trong bài giảng này."
                ));
        return new ImageContent(image.getContentType(), storage.read(image));
    }

    private Chapter getOwnedChapter(Long ownerId, Long courseId, Long chapterId) {
        Course course = courseService.getOwnedCourse(courseId, ownerId);
        return chapterRepository.findByIdAndCourseId(chapterId, course.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CHAPTER_NOT_FOUND",
                        "Không tìm thấy bài học trong môn này."
                ));
    }

    private URI parseAndValidatePublicHttpUri(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("INVALID_IMAGE_URL", "Đường dẫn ảnh không hợp lệ.");
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException ex) {
            throw new BadRequestException("INVALID_IMAGE_URL", "Đường dẫn ảnh không đúng định dạng URL.");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw new BadRequestException("INVALID_IMAGE_URL", "Chỉ cho phép tải ảnh qua giao thức HTTP/HTTPS.");
        }

        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("INVALID_IMAGE_URL", "Đường dẫn ảnh thiếu tên miền.");
        }

        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")) {
            throw new BadRequestException("BLOCKED_IMAGE_HOST", "Không cho phép tải ảnh từ địa chỉ nội bộ.");
        }

        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new BadRequestException("INVALID_IMAGE_URL", "Không thể phân giải tên miền nguồn ảnh.");
            }
            for (InetAddress address : addresses) {
                if (isPrivateOrLocalAddress(address)) {
                    throw new BadRequestException("BLOCKED_IMAGE_HOST", "Không cho phép tải ảnh từ địa chỉ mạng nội bộ.");
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("IMAGE_IMPORT_FAILED", "Không thể kết nối tới máy chủ nguồn ảnh.");
        }

        return uri;
    }

    private static boolean isPrivateOrLocalAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] raw = address.getAddress();
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            // Carrier-grade NAT 100.64.0.0/10
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) {
                return true;
            }
        } else if (raw.length == 16) {
            int b0 = raw[0] & 0xFF;
            // IPv6 Unique Local fc00::/7
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private static byte[] readLimitedBytes(InputStream input, int maxBytes) throws IOException {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new BadRequestException("IMAGE_TOO_LARGE", "Ảnh từ trang nguồn vượt quá giới hạn 5 MB.");
                }
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    private static void closeQuietly(InputStream in) {
        if (in != null) {
            try {
                in.close();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }

    /**
     * Xác nhận định dạng ảnh thật theo magic bytes (chặn file HTML/SVG/script giả mạo đuôi ảnh).
     */
    static String detectSafeImageMimeType(byte[] data) {
        if (data == null || data.length < 12) {
            return null;
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "image/png";
        }
        // JPEG: FF D8 FF
        if ((data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        // GIF: GIF87a / GIF89a
        if (data[0] == 'G' && data[1] == 'I' && data[2] == 'F' && data[3] == '8'
                && (data[4] == '7' || data[4] == '9') && data[5] == 'a') {
            return "image/gif";
        }
        // WebP: RIFF....WEBP
        if (data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private static String sanitizeFileName(String originalName, String mimeType) {
        String ext = switch (mimeType) {
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            default -> ".img";
        };
        if (originalName == null || originalName.isBlank()) {
            return "lecture-image" + ext;
        }
        String cleaned = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (cleaned.length() > 180) {
            cleaned = cleaned.substring(0, 180);
        }
        if (!cleaned.contains(".")) {
            cleaned = cleaned + ext;
        }
        return cleaned;
    }
}
