# HANDOFF.md — Tài liệu bàn giao công việc giữa Antigravity & OpenAI Codex

> **Quy tắc cập nhật:** Cập nhật tệp này sau **mỗi task nhỏ hoặc checkpoint quan trọng** (không đợi hoàn thành cả tính năng). Tuyệt đối **không** ghi mật khẩu, API key, Client Secret hay dữ liệu nhạy cảm vào đây.

---

## 1. Thông tin phiên gần nhất

- **Cập nhật lúc:** `2026-12-17 10:50 (+07:00)` — Codex bổ sung Môn học → Buổi học (Session) → Bài học (Lesson) theo yêu cầu.
- **AI thực hiện gần nhất:** OpenAI Codex
- **Nhiệm vụ hiện tại:** V9 đã áp dụng tại localhost:3000. Đối chiếu ngay trước và sau migration có 7 bài thuộc 4 môn, 5 bài có nội dung và 15 ảnh. CRC tổng hợp của bài và ảnh không đổi. Mốc 21 ảnh trước đây thuộc phiên khác. Giữ `APP_CLOUDINARY_ENABLED=true`, `APP_CLOUDINARY_MIGRATE_EXISTING=false`.
- **Thiết kế đã duyệt** — Dùng bộ **Học vui V3** trên [Stitch Trợ lý ôn thi AI](https://stitch.withgoogle.com/projects/3867180787174139674) làm tham chiếu. Đã xác minh Canvas còn 23 màn hình V3 và 1 bảng Design System. Đã gỡ có thể hoàn tác 23 bản gốc và 3 phương án thử, giữ tệp nguồn trên Stitch.
- **Git** — Đã commit và push trọn bộ Học vui V3 (Codex) + `AGENTS.md`/`HANDOFF.md` + `T07 / F03` + `T08 / F20` (Antigravity) lên nhánh `master` (`origin/master` cùng trỏ tới `9ecb668` khi rà soát). Checkpoint kế tiếp trên `master` gồm các bản sửa T07/T08, Cloudinary T08.1 và cấu trúc buổi học F03 (V8–V9). Kiểm tra `git log -1` và `git status -sb` khi tiếp nhận.
- **Specification & Implementation Plan liên quan:**
  - Kiến trúc nền & hướng dẫn chạy: `README.md`, `compose.yaml`, `.env.example`
  - Lược đồ DB hiện hành: `backend/src/main/resources/db/migration/V1..V9`
  - Backlog 25 tính năng (`F01–F25`) & 30 task (`T01–T30`): Google Sheet `1TT9LfiCjl84Y1X7ChczwClmUBtPZI0DlMf6r-pjXS_A`
  - Giao diện tham chiếu: Google Stitch project **"Trợ lý ôn thi AI"**

---

## 2. Các công việc đã hoàn thành

### Phần Antigravity vừa hoàn thành (`T07 / F03` — 17/12/2026)

- **Database Migrations (`V6` & `V7`):**
  - `V6__add_chapter_lecture_content.sql`: thêm `lecture_content MEDIUMTEXT NULL` và `lecture_updated_at DATETIME(6) NULL` vào `chapters`.
  - `V7__add_lecture_images.sql`: tạo bảng `lecture_images` (`MEDIUMBLOB`, `FK chapter_id ON DELETE CASCADE`) lưu ảnh dán/tải lên của bài giảng ngay trong MySQL `mysql_data`.
- **Backend API (`courses/`):**
  - Cập nhật `application.yml` (`spring.servlet.multipart.max-file-size: 10MB`), `Chapter.java`, `ChapterResponse.java`, `ChapterLectureResponse.java`, `UpdateChapterLectureRequest.java` (tối đa `500.000` ký tự HTML).
  - Thêm `LectureHtmlSanitizer.java` (lọc `<script>`, `<iframe>`, `on*`, `javascript:` phía server + trích văn bản thuần để đếm chữ), `LectureImage.java`, `LectureImageRepository.java`, `LectureImageService.java` (xác thực magic bytes PNG/JPEG/WebP/GIF ≤ 5 MB, chặn SSRF địa chỉ nội bộ khi import ảnh từ URL ngoài).
  - Endpoints mới trong `ChapterController.java`: `GET`/`PUT /api/v1/courses/{courseId}/chapters/{chapterId}/lecture`, `POST .../lecture/images` (multipart), `POST .../lecture/images/from-url`, `GET .../lecture/images/{imageId}` (kèm `X-Content-Type-Options: nosniff` và kiểm tra quyền sở hữu).
- **Frontend Rich Text Editor (`features/courses/`):**
  - Cập nhật `httpClient.ts` hỗ trợ `FormData` kèm CSRF `X-XSRF-TOKEN`.
  - Tạo `utils/lectureHtml.ts` (DOM allowlist sanitizer + chuyển đổi `data:image` sang `File` + đếm từ/ký tự/ảnh) và trang riêng `pages/ChapterLecturePage.tsx` tại route `/courses/:courseId/chapters/:chapterId/lecture`.
  - Thanh công cụ định dạng đầy đủ phía trên: tiêu đề (`H1`/`H2`/`H3`/trích dẫn), cỡ chữ, đậm/nghiêng/gạch chân/gạch ngang/code, màu chữ, tô sáng (highlight), danh sách, căn lề, chèn ảnh từ máy, kéo–thả ảnh, xóa định dạng, hoàn tác/làm lại, phím tắt `Ctrl+S`.
  - Smart Paste: khi copy–paste nội dung từ trang web khác hoặc ảnh chụp màn hình, tự giữ định dạng an toàn và tự động chuyển ảnh (`data:image` hoặc `https://...`) về lưu nội bộ trên server.
  - Cập nhật `CoursesPage.tsx` điều hướng sang trang soạn bài giảng và bổ sung CSS `.lecture-*` trong `frontend/src/styles/global.css`.
- **Kiểm thử:** `18/18` test Backend PASS (gồm XSS sanitizer, upload PNG, phân quyền ảnh, chặn file giả mạo, chặn SSRF), Frontend `typecheck` & `build` PASS, Docker `backend` + `frontend` + Flyway `V1–V7` trên MySQL 8.4 PASS.

### Phần Antigravity vừa hoàn thành (`T08 / F20` — 17/12/2026)

- **Backend trích xuất tài liệu (`courses/`):**
  - Bổ sung `org.apache.pdfbox:pdfbox:3.0.4` vào `backend/pom.xml` (cho `.pdf`); xử lý `.docx` bằng `ZipInputStream` + XML parser vô hiệu hóa XXE & chống ZIP-bomb (`15 MB` cap); xử lý `.txt`/`.md` UTF-8 có bỏ BOM và chặn byte nhị phân.
  - Tạo `LectureDocumentExtractionResponse.java` và `LectureDocumentExtractorService.java` (giới hạn ≤ 10 MB, kiểm tra magic bytes `%PDF-` / `PK`, nhận diện PDF ảnh scan `possiblyScanned` kèm cảnh báo tiếng Việt xử lý rủi ro `R07`, cắt an toàn ở `200.000` ký tự, xuất kèm HTML sạch).
  - Thêm endpoint `POST /api/v1/courses/{courseId}/chapters/{chapterId}/lecture/extract-document` trong `ChapterController.java` (có kiểm tra quyền sở hữu môn học).
- **Frontend (`ChapterLecturePage.tsx`):**
  - Thêm nút **Tải PDF/DOCX/TXT** trên thanh công cụ và hỗ trợ kéo–thả tệp `.pdf`/`.docx`/`.txt` trực tiếp vào vùng soạn thảo.
  - Tự chèn nếu bài giảng đang trống, hoặc hiện thanh chọn **Chèn vào cuối / Thay thế toàn bộ / Bỏ qua** nếu bài giảng đã có nội dung; hiển thị `WarningAlert` rõ ràng nếu PDF là ảnh scan.
- **Kiểm thử:** Bổ sung test `TXT`, `DOCX`, `PDF`, PDF ảnh scan, chặn file giả mạo và phân quyền trong `TroLyOnThiIntegrationTests.java` (`18/18` PASS), Frontend `typecheck` & `build` PASS, rebuild Docker `backend` + `frontend` healthy trên `http://localhost:3000`.

### Phần Codex bàn giao cho Antigravity

- **Giao diện** — Áp dụng Học vui V3 cho xác thực, Tổng quan, Môn học và chương, Ôn tập chung, Tài khoản và quản trị. Giữ React Bits có sẵn. Bảng người dùng chuyển sang thẻ trên điện thoại. CSS tại `frontend/src/styles/global.css`.
- **Tổng quan** — `OverviewPage.tsx` tải môn từ API, tính tổng số chương và hiển thị lớp. “Tiếp tục ôn tập” dùng `courses[0]` do chưa có lịch sử học gần nhất. Có trạng thái tải, trống, lỗi và thử lại.
- **Lớp học phần** — `StudentLayout` dùng `features/cohorts/useCohorts.ts` và chia sẻ danh sách qua `Outlet`. Dùng `useStudentCohorts()` trong trang con. `/study-together#lop-{id}` mở đúng lớp, `#tham-gia` mở phần nhập mã. Sao chép mã thất bại hiển thị lỗi.
- **Thông báo** — `main.tsx` bọc ứng dụng bằng `ToastProvider`. Dùng `const notify = useToast()` rồi gọi `notify(message)` sau khi thao tác thành công. Áp dụng cho xác thực, tài khoản, môn, chương, lớp và quản lý người dùng. Thông báo góc trên phải tồn tại qua chuyển trang, có nút đóng và tự ẩn sau 3 giây tính từ thông báo mới nhất. Giữ lỗi tại biểu mẫu.
- **Hiệu ứng** — Tiêu đề, thẻ, linh vật, nút và hộp thoại có chuyển động CSS hỗ trợ `prefers-reduced-motion`. Đã sửa 6 SVG thiếu `xmlns` và hiển thị icon tiêu đề trên màn hình nhỏ.
- **Phạm vi** — `App.tsx` bổ sung `/create-quiz`, `/mock-exam`, `/exam-schedule` dưới dạng `ComingSoonPage`. Chưa có nghiệp vụ cho ba trang này. Trong giai đoạn V3, Codex không sửa backend, OTP, OAuth phía máy chủ, API, schema hay dependency.

### Nền tảng có sẵn trước khi Codex triển khai V3
- **`T01–T03` (Tuần 1):** Chốt backlog `F01–F25`, dựng khung Backend (Spring Boot 3.5.16 + Java 21) + Frontend (React 19 + TS + Vite 6) + Docker Compose (MySQL 8.4 + `mysql_data`) + Flyway `V1–V2` (`users`, `courses`, `chapters`, `cohorts`, `cohort_members`).
- **`T04 / F01` & `T05 / F02` (15/12/2026):** Hoàn thiện đăng ký/đăng nhập/đăng xuất, phân quyền RBAC Admin, tách cổng đăng nhập `/admin`, xác thực email OTP & quên mật khẩu qua Brevo API v3 (Flyway `V3`), khung quản lý người dùng `/admin/users` (khóa/mở khóa tài khoản).
- **`T06 / F18` (16/12/2026 — commit `b94e341`):**
  - Triển khai đầy đủ **Google OAuth 2.0** (Authorization Code + PKCE `S256` + `state` + `nonce` + cookie `COHORTPREP_OAUTH_STATE` + xác minh RS256 JWKS bằng `NimbusJwtDecoder`).
  - Triển khai **Account Linking an toàn** (Flyway `V4`: `auth_providers`, `oauth_authorization_requests`, `account_link_challenges`), trang `/oauth/link` và trang quản lý bảo mật `/account` (liên kết/hủy Google, đặt mật khẩu qua Brevo OTP `SET_PASSWORD`, chống hủy phương thức cuối).
  - Nâng cấp đăng ký LOCAL sang **Pending Registration** (Flyway `V5`: `pending_registrations`) — chỉ tạo bản ghi `users` sau khi nhập đúng OTP, triệt tiêu tài khoản rác `Chờ xác thực` và chặn Account Pre-hijacking.
  - Cấu hình Google Cloud Console (project `trolyonthi`, client `TroLyOnThi Local Web`) vào `.env` cục bộ (không push lên Git) và kiểm chứng live trên Chrome + MySQL 8.4.
  - Đã cập nhật tiến độ `T06` / `F18` thành `Hoàn thành` trên Google Sheet.
- **Tích hợp React Bits & Animation trang Auth (16/12/2026 — commit `bdfc820`):**
  - Cấu hình `frontend/components.json` (`@react-bits`), path alias `@/*` (`tsconfig`, `vite.config.ts`) và MCP `shadcn` cục bộ.
  - Gắn 5 component `@react-bits/*-TS-CSS` (`Aurora`, `BlurText`, `AnimatedContent`, `GlareHover`, `ClickSpark`) đồng bộ cho `AuthLayout`, `LoginPage` và `RegisterPage` qua `AuthSubmitButton.tsx`.
- **Thiết lập bàn giao Antigravity ↔ Codex (16/12/2026 — đã commit trong 9ecb668):** Tạo `AGENTS.md` và `HANDOFF.md` ở thư mục gốc.

---

## 3. Các công việc chưa hoàn thành (Ưu tiên gần nhất)

- **Tuần 2 (`17/12/2026 – 18/12/2026`, trước kỳ nghỉ ôn thi PTIT `21–25/12/2026`):**
  - ~~`T07 / F03`~~ & ~~`T08 / F20`~~ *(đã hoàn thành code, test & Docker build ngày 17/12/2026; chưa cập nhật Google Sheet, đã sửa lỗi sau rà soát)*.
  - `T09 / F19` *(ưu tiên kế tiếp — hạn 18/12/2026)*: Hoàn thiện lớp học phần & gắn nối với kho đề lớp (bản nền API `V2` & UI `/study-together` đã có).
  - `T10 / F17` *(hạn 18/12/2026)*: Rà soát hoàn thiện tìm kiếm, lọc và khóa/mở khóa tài khoản trên `/admin/users`.
- **Tuần 3–6 (`28/12/2026 – 15/01/2027`):** `T11–T30` (sinh & duyệt câu hỏi AI, kho đề lớp, đóng góp/duyệt/báo lỗi, làm bài & thi thử bấm giờ, kết quả/lịch sử, sổ câu sai, thảo luận/phòng ôn tập, tiến độ, hồ sơ/lịch thi, test E2E & deploy v1.0).

---

## 4. Các file đã thay đổi ở checkpoint gần nhất
- **Môn → Buổi → Bài** — Flyway V9, `CourseSession`, repository và DTO, `CourseController`, `CourseService`, `ChapterService`, DTO chương và môn, test tích hợp. Frontend `CoursesPage`, `CourseDialog`, `ChapterLecturePage`, API và types môn học, CSS, Tổng quan và nhãn liên quan.

- **T08.1** — `V8__lecture_image_object_storage.sql`, `LectureImage`, `LectureImageService`, `ChapterController`, `CloudinaryImageClient`, `LectureImageStorage`, `LectureImageJobs`, `ImageStorageException`, `GlobalExceptionHandler`, `CloudinaryImageStorageTests`, `application.yml`, `compose.yaml`, `.env.example`, `README.md` mục 3.1.

- **Codex sau 9ecb668** — `frontend/src/App.tsx` dùng data router của React Router để hỗ trợ `useBlocker`, giữ nguyên route. `StudentLayout.tsx`, `features/courses/{components/LectureExitDialog.tsx,pages/ChapterLecturePage.tsx,utils/lectureHtml.ts}`, `styles/global.css`, `frontend/nginx.conf`. Backend thay đổi `LectureImageRepository`, thêm `LectureImageCleanup`, mở rộng `TroLyOnThiIntegrationTests`. Không thêm dependency hay migration.


- **Đã commit & push trong đợt bàn giao 17/12/2026 (`master`):**
  - **Tài liệu điều phối:** `AGENTS.md`, `HANDOFF.md`.
  - **Học vui V3 (Codex):** `frontend/index.html`, `frontend/public/hoc-vui/*.svg`, `frontend/src/{App.tsx,main.tsx,shared/components/ToastProvider.tsx,shared/components/Alerts.tsx,styles/global.css,shared/components/*Layout.tsx,shared/components/ComingSoonPage.tsx}`, các trang trong `features/` và `features/cohorts/useCohorts.ts`.
  - **`T07 / F03` & `T08 / F20` (Antigravity):** `backend/pom.xml`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/db/migration/{V6__add_chapter_lecture_content.sql,V7__add_lecture_images.sql}`, `backend/src/main/java/com/cohortprep/trolyonthi/courses/{Chapter.java,ChapterController.java,ChapterService.java,LectureHtmlSanitizer.java,LectureImage.java,LectureImageRepository.java,LectureImageService.java,LectureDocumentExtractorService.java,dto/ChapterResponse.java,dto/ChapterLectureResponse.java,dto/UpdateChapterLectureRequest.java,dto/LectureImageResponse.java,dto/ImportLectureImageRequest.java,dto/LectureDocumentExtractionResponse.java}`, `backend/src/test/java/com/cohortprep/trolyonthi/TroLyOnThiIntegrationTests.java`, `frontend/src/{App.tsx,shared/api/httpClient.ts,styles/global.css}`, `frontend/src/features/courses/{types.ts,api/coursesApi.ts,utils/lectureHtml.ts,pages/ChapterLecturePage.tsx,pages/CoursesPage.tsx}`.
- **Commit gần nhất đã push (`bdfc820`):** `frontend/components.json`, `frontend/tsconfig*.json`, `frontend/vite.config.ts`, `frontend/package*.json`, `frontend/src/shared/components/{Aurora,BlurText,AnimatedContent,ClickSpark,GlareHover}.*`, `frontend/src/shared/components/AuthLayout.tsx`, `frontend/src/features/auth/components/AuthSubmitButton.tsx`, `frontend/src/features/auth/pages/{LoginPage,RegisterPage}.tsx`, `frontend/src/styles/global.css`.
- **Commit trước đó (`b94e341`):** Flyway `V4` & `V5`, `backend/.../auth/oauth/*`, `backend/.../account/*`, `backend/.../auth/PendingRegistration*`, `frontend/src/features/account/*`, `frontend/src/features/auth/pages/AccountLinkPage.tsx`, bộ test `GoogleOAuthAccountLinkingTests` & `NimbusGoogleIdTokenVerifierTest`.

---

## 5. Các quyết định kỹ thuật quan trọng
- **F03 mở rộng** — Mỗi môn có nhiều `course_sessions`. Dùng `chapters` cho bài học để giữ nguyên ID, nội dung và đường dẫn ảnh. V9 gom các chương cũ vào một buổi “Bài học đã có” cho mỗi môn có dữ liệu. FK kép đảm bảo bài và buổi cùng môn. Giữ thứ tự bài theo vị trí toàn môn. API cũ thiếu sessionId dùng buổi đầu hoặc tự tạo “Nội dung chung”. Xóa buổi xóa các bài trực thuộc qua FK, có xác nhận trên giao diện.

- **Đã áp dụng** — Tránh mã hóa HTML hai lần, tách từ giữa các khối, hỏi lưu/bỏ/ở lại khi điều hướng trong ứng dụng hoặc đăng xuất. Tải lại và đóng tab dùng cảnh báo trình duyệt. Nginx cho phép request 12 MiB, tệp vẫn tối đa 10 MiB.
- **Dọn ảnh** — Mỗi ngày 03:15 giờ Việt Nam, xóa ảnh khi cả ảnh và chương chứa ảnh đều cũ hơn 7 ngày và không chương nào lưu đường dẫn tới ID ảnh. Không giữ được ảnh chỉ có trong bản nháp chưa lưu quá thời hạn. Có thể cần tối ưu truy vấn khi số ảnh và chương tăng.
- **T08.1** — Bật `APP_CLOUDINARY_ENABLED` để ghi ảnh mới vào Cloudinary. API kiểm tra chủ sở hữu, giữ URL cũ. Bảng `lecture_image_objects` theo dõi dọn đối tượng sau rollback hoặc xóa cascade. Bật `APP_CLOUDINARY_MIGRATE_EXISTING` riêng sau khi xác minh kết nối và sao lưu để chuyển tối đa 20 ảnh mỗi đợt. Giữ BLOB nếu dữ liệu đọc lại không khớp. Không ghi khóa thật vào tài liệu.



- **Multi-provider Auth không viết lại module cũ:** Giữ `users.password_hash` nullable + thêm bảng `auth_providers` (`V4`) và `AuthSessionService` dùng chung cho `LOCAL`/`GOOGLE`.
- **Pending Registration (`V5`):** Không chèn dòng `users` trước khi xác thực OTP; tránh rác DB và chặn Pre-hijacking.
- **Tách cổng quản trị & chặn OAuth cho `ADMIN`:** Admin chỉ đăng nhập qua `/admin` bằng tài khoản LOCAL.
- **Frontend không dùng Tailwind:** Toàn bộ UI dùng Vanilla CSS (`frontend/src/styles/global.css`); mọi component lấy từ `@react-bits` dùng biến thể **`-TS-CSS`**.
- **MySQL thật hiện sạch:** Volume `mysql_data` còn 4 tài khoản thật đã xác thực (`admin@cohortprep.local` `0 môn · 0 lớp` và 3 tài khoản sinh viên thật).

---

## 6. Kết quả build và test gần nhất

| Kiểm tra | Lệnh | Kết quả | Thời điểm |
|---|---|---|---|
| Môn, buổi và bài | Maven H2, TypeScript, Vite, MySQL 8.4 và Docker | PASS 20/20, typecheck, build (cảnh báo JS ~750 kB), Flyway V9 thành công. | 2026-12-17 |
| Chrome E2E | Stack thử riêng với backend thật và MySQL trong RAM, tắt OTP và Cloudinary riêng cho test | PASS tạo môn, 2 buổi, 3 bài, lưu, tìm không dấu, thu gọn, chuyển bài giữ nội dung, xóa buổi. Không tràn ngang ở 1366/390/360 px. Đã dừng và gỡ stack thử. | 2026-12-17 |
| Cloudinary thật | Dùng CloudinaryImageClient trong image Docker với PNG thử 1×1 | Upload authenticated thành công, đọc có chữ ký đúng từng byte, đọc không chữ ký bị 401, xóa ảnh thử thành công. Chưa thử từ UI bằng phiên sinh viên. | 2026-12-17 |
| T08.1 | Maven H2, Docker Compose | PASS 20/20 gồm ký URL authenticated, quyền, chuyển ảnh, dọn ảnh và retry với Cloudinary mô phỏng. Flyway V8 MySQL 8.4 thành công, backend healthy. Đã thử tài khoản thật sau kiểm thử mô phỏng. | 2026-12-17 |
| Sau rà soát 9ecb668 | Maven H2 / TypeScript / Vite / Docker | PASS 18/18 gồm vòng đời ảnh, tệp 10 MiB và vượt 1 byte. Typecheck và build đạt, JS ~755 kB có cảnh báo. Nginx chuyển tiếp multipart 10 MiB đến bước xác thực (403 khi không có phiên). | 2026-12-17 |
| Chrome sau sửa | API mô phỏng | PASS lưu và mở lại ký tự đặc biệt, đếm từ, hủy, quay lại, chặn đăng xuất, lỗi lưu, lưu khi rời, bỏ thay đổi và 22 URL × 4 kích thước. | 2026-12-17 |
| Backend Unit + Integration + Security | `Set-Location backend; .\mvnw.cmd clean test -B` | **PASS** `18/18` (`0` failures/errors, gồm test `T07` & `T08`) | `2026-12-17` (`T08`) |
| Frontend Typecheck | `Set-Location frontend; npm run typecheck` | **PASS** (`0` lỗi TS) | `2026-12-17` (`T08`) |
| Frontend Production Build | `Set-Location frontend; npm run build` | **PASS** (`vite build` ~`8.45s`, cảnh báo chunk >500 kB) | `2026-12-17` (`T08`) |
| Flyway `V1–V7` + MySQL 8.4 | `docker compose up -d --build backend frontend` | **PASS** (`V1–V7` `success=1`, `backend` healthy, `frontend` live cổng `3000`) | `2026-12-17` (`T08`) |
| Toast và hiệu ứng | Chrome, API và clipboard mô phỏng | **PASS** tạo môn, chuyển trang, đóng sớm, lặp cùng thông báo, tự ẩn 3 giây, giảm chuyển động, lỗi sao chép | 2026-12-16 |
| Chrome V3 | Frontend Docker, API mô phỏng | **PASS** 8/8 SVG qua Image.decode(), kiểm tra CSS icon tiêu đề, 22 URL × 4 kích thước (360×800, 390×844, 1366×700, 1440×1024), mở môn, chọn lớp, nhập mã (mở form), Tổng quan trống/lỗi/thử lại | 2026-12-16 |

---

## 7. Những lỗi / hạn chế đang tồn tại

- Kiểm thử dọn ảnh chạy với H2. Không kích hoạt xóa thủ công trên MySQL thật. Chưa kiểm thử upload 10 MiB với phiên đăng nhập thật.
- Backend tc15 đăng nhập Google đồng thời từng trả LINK_REQUIRED thay vì AUTHENTICATED. Cần kiểm tra độ ổn định riêng.
- `frontend/package.json` chưa cài script `lint` (ESLint).
- `AuthRateLimiter` dùng in-memory `ConcurrentHashMap` (đủ cho triển khai 1 instance hiện tại; cần chuyển Redis nếu scale nhiều node).
- Google OAuth trên Google Cloud đang ở chế độ `Testing` (chỉ tài khoản có trong danh sách Test users mới đăng nhập được cho đến khi Publish app).
- Tiện ích Mochi cài trên Chrome cá nhân người dùng có đọc query param `?token=` tại `/oauth/link` (không làm lỗi app; có thể cân nhắc đổi sang `#challenge=` hoặc cookie `HttpOnly` khi tinh chỉnh bảo mật sau).

---

## 8. Blocker hiện tại

- Google Drive trả UNAUTHORIZED, trình duyệt chưa kết nối. Cần ghi T08.1 vào Sheet sau khi xác thực lại. Cả 3 container Docker (`mysql`, `backend`, `frontend`) đều đang chạy khỏe trên `http://localhost:3000`.

---

## 9. Bước tiếp theo cần thực hiện

1. Nếu cần chuyển 21 ảnh cũ, sao lưu trước và thực hiện theo README mục 3.1. Cập nhật Google Sheet cho T08.1 và (`T07 / F03`, `T08 / F20`, rủi ro `R07` → `Đã xử lý`) khi cần đồng bộ bảng tiến độ.
2. Tiếp tục task ngày `18/12/2026`: **`T09 / F19`** (hoàn thiện lớp học phần) và **`T10 / F17`** (rà soát hoàn thiện quản trị tài khoản `/admin/users`), cập nhật lại Mục 1–9 của `HANDOFF.md` sau mỗi checkpoint.
