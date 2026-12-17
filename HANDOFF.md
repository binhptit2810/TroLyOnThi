# HANDOFF.md — Tài liệu bàn giao công việc giữa Antigravity & OpenAI Codex

> **Quy tắc cập nhật:** Cập nhật tệp này sau **mỗi task nhỏ hoặc checkpoint quan trọng** (không đợi hoàn thành cả tính năng). Tuyệt đối **không** ghi mật khẩu, API key, Client Secret hay dữ liệu nhạy cảm vào đây.

---

## 1. Thông tin phiên gần nhất

- **Cập nhật lúc:** `2026-12-17 08:36 (+07:00)` — Hoàn thành trọn bộ task ngày 17/12: **`T07 / F03`** (Rich Text Editor + tự động chuyển đổi ảnh dán) và **`T08 / F20`** (tải tệp `PDF/DOCX/TXT` ≤ 10 MB, trích xuất văn bản tiếng Việt sạch & cảnh báo PDF ảnh scan `R07`), giữ nguyên toàn bộ thay đổi Học vui V3 chưa commit của Codex.
- **AI thực hiện gần nhất:** Antigravity
- **Nhiệm vụ hiện tại:** Đã hoàn thành cả `T07 / F03` và `T08 / F20` (toàn bộ task ngày `17/12/2026`); sẵn sàng chuyển sang `T09 / F19` & `T10 / F17` (ngày `18/12/2026`), hoặc cập nhật Google Sheet / commit theo yêu cầu người dùng.
- **Thiết kế đã duyệt** — Dùng bộ **Học vui V3** trên [Stitch Trợ lý ôn thi AI](https://stitch.withgoogle.com/projects/3867180787174139674) làm tham chiếu. Đã xác minh Canvas còn 23 màn hình V3 và 1 bảng Design System. Đã gỡ có thể hoàn tác 23 bản gốc và 3 phương án thử, giữ tệp nguồn trên Stitch.
- **Git** — Đã commit và push trọn bộ Học vui V3 (Codex) + `AGENTS.md`/`HANDOFF.md` + `T07 / F03` + `T08 / F20` (Antigravity) lên nhánh `master` (`origin/master`), working tree sạch.
- **Specification & Implementation Plan liên quan:**
  - Kiến trúc nền & hướng dẫn chạy: `README.md`, `compose.yaml`, `.env.example`
  - Lược đồ DB hiện hành: `backend/src/main/resources/db/migration/V1..V7`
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
- **Phạm vi** — `App.tsx` bổ sung `/create-quiz`, `/mock-exam`, `/exam-schedule` dưới dạng `ComingSoonPage`. Chưa có nghiệp vụ cho ba trang này. Codex không sửa backend, OTP, OAuth phía máy chủ, API, schema hay dependency.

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
- **Thiết lập bàn giao Antigravity ↔ Codex (16/12/2026 — chưa commit):** Tạo `AGENTS.md` và `HANDOFF.md` ở thư mục gốc.

---

## 3. Các công việc chưa hoàn thành (Ưu tiên gần nhất)

- **Tuần 2 (`17/12/2026 – 18/12/2026`, trước kỳ nghỉ ôn thi PTIT `21–25/12/2026`):**
  - ~~`T07 / F03`~~ & ~~`T08 / F20`~~ *(đã hoàn thành code, test & Docker build ngày 17/12/2026; chưa cập nhật Google Sheet và chưa commit)*.
  - `T09 / F19` *(ưu tiên kế tiếp — hạn 18/12/2026)*: Hoàn thiện lớp học phần & gắn nối với kho đề lớp (bản nền API `V2` & UI `/study-together` đã có).
  - `T10 / F17` *(hạn 18/12/2026)*: Rà soát hoàn thiện tìm kiếm, lọc và khóa/mở khóa tài khoản trên `/admin/users`.
- **Tuần 3–6 (`28/12/2026 – 15/01/2027`):** `T11–T30` (sinh & duyệt câu hỏi AI, kho đề lớp, đóng góp/duyệt/báo lỗi, làm bài & thi thử bấm giờ, kết quả/lịch sử, sổ câu sai, thảo luận/phòng ôn tập, tiến độ, hồ sơ/lịch thi, test E2E & deploy v1.0).

---

## 4. Các file đã thay đổi ở checkpoint gần nhất

- **Đã commit & push trong đợt bàn giao 17/12/2026 (`master`):**
  - **Tài liệu điều phối:** `AGENTS.md`, `HANDOFF.md`.
  - **Học vui V3 (Codex):** `frontend/index.html`, `frontend/public/hoc-vui/*.svg`, `frontend/src/{App.tsx,main.tsx,shared/components/ToastProvider.tsx,shared/components/Alerts.tsx,styles/global.css,shared/components/*Layout.tsx,shared/components/ComingSoonPage.tsx}`, các trang trong `features/` và `features/cohorts/useCohorts.ts`.
  - **`T07 / F03` & `T08 / F20` (Antigravity):** `backend/pom.xml`, `backend/src/main/resources/application.yml`, `backend/src/main/resources/db/migration/{V6__add_chapter_lecture_content.sql,V7__add_lecture_images.sql}`, `backend/src/main/java/com/cohortprep/trolyonthi/courses/{Chapter.java,ChapterController.java,ChapterService.java,LectureHtmlSanitizer.java,LectureImage.java,LectureImageRepository.java,LectureImageService.java,LectureDocumentExtractorService.java,dto/ChapterResponse.java,dto/ChapterLectureResponse.java,dto/UpdateChapterLectureRequest.java,dto/LectureImageResponse.java,dto/ImportLectureImageRequest.java,dto/LectureDocumentExtractionResponse.java}`, `backend/src/test/java/com/cohortprep/trolyonthi/TroLyOnThiIntegrationTests.java`, `frontend/src/{App.tsx,shared/api/httpClient.ts,styles/global.css}`, `frontend/src/features/courses/{types.ts,api/coursesApi.ts,utils/lectureHtml.ts,pages/ChapterLecturePage.tsx,pages/CoursesPage.tsx}`.
- **Commit gần nhất đã push (`bdfc820`):** `frontend/components.json`, `frontend/tsconfig*.json`, `frontend/vite.config.ts`, `frontend/package*.json`, `frontend/src/shared/components/{Aurora,BlurText,AnimatedContent,ClickSpark,GlareHover}.*`, `frontend/src/shared/components/AuthLayout.tsx`, `frontend/src/features/auth/components/AuthSubmitButton.tsx`, `frontend/src/features/auth/pages/{LoginPage,RegisterPage}.tsx`, `frontend/src/styles/global.css`.
- **Commit trước đó (`b94e341`):** Flyway `V4` & `V5`, `backend/.../auth/oauth/*`, `backend/.../account/*`, `backend/.../auth/PendingRegistration*`, `frontend/src/features/account/*`, `frontend/src/features/auth/pages/AccountLinkPage.tsx`, bộ test `GoogleOAuthAccountLinkingTests` & `NimbusGoogleIdTokenVerifierTest`.

---

## 5. Các quyết định kỹ thuật quan trọng

- **Multi-provider Auth không viết lại module cũ:** Giữ `users.password_hash` nullable + thêm bảng `auth_providers` (`V4`) và `AuthSessionService` dùng chung cho `LOCAL`/`GOOGLE`.
- **Pending Registration (`V5`):** Không chèn dòng `users` trước khi xác thực OTP; tránh rác DB và chặn Pre-hijacking.
- **Tách cổng quản trị & chặn OAuth cho `ADMIN`:** Admin chỉ đăng nhập qua `/admin` bằng tài khoản LOCAL.
- **Frontend không dùng Tailwind:** Toàn bộ UI dùng Vanilla CSS (`frontend/src/styles/global.css`); mọi component lấy từ `@react-bits` dùng biến thể **`-TS-CSS`**.
- **MySQL thật hiện sạch:** Volume `mysql_data` còn 4 tài khoản thật đã xác thực (`admin@cohortprep.local` `0 môn · 0 lớp` và 3 tài khoản sinh viên thật).

---

## 6. Kết quả build và test gần nhất

| Kiểm tra | Lệnh | Kết quả | Thời điểm |
|---|---|---|---|
| Backend Unit + Integration + Security | `Set-Location backend; .\mvnw.cmd clean test -B` | **PASS** `18/18` (`0` failures/errors, gồm test `T07` & `T08`) | `2026-12-17` (`T08`) |
| Frontend Typecheck | `Set-Location frontend; npm run typecheck` | **PASS** (`0` lỗi TS) | `2026-12-17` (`T08`) |
| Frontend Production Build | `Set-Location frontend; npm run build` | **PASS** (`vite build` ~`8.45s`, cảnh báo chunk >500 kB) | `2026-12-17` (`T08`) |
| Flyway `V1–V7` + MySQL 8.4 | `docker compose up -d --build backend frontend` | **PASS** (`V1–V7` `success=1`, `backend` healthy, `frontend` live cổng `3000`) | `2026-12-17` (`T08`) |
| Toast và hiệu ứng | Chrome, API và clipboard mô phỏng | **PASS** tạo môn, chuyển trang, đóng sớm, lặp cùng thông báo, tự ẩn 3 giây, giảm chuyển động, lỗi sao chép | 2026-12-16 |
| Chrome V3 | Frontend Docker, API mô phỏng | **PASS** 8/8 SVG qua Image.decode(), kiểm tra CSS icon tiêu đề, 22 URL × 4 kích thước (360×800, 390×844, 1366×700, 1440×1024), mở môn, chọn lớp, nhập mã (mở form), Tổng quan trống/lỗi/thử lại | 2026-12-16 |

---

## 7. Những lỗi / hạn chế đang tồn tại

- Backend tc15 đăng nhập Google đồng thời từng trả LINK_REQUIRED thay vì AUTHENTICATED. Cần kiểm tra độ ổn định riêng.
- `frontend/package.json` chưa cài script `lint` (ESLint).
- `AuthRateLimiter` dùng in-memory `ConcurrentHashMap` (đủ cho triển khai 1 instance hiện tại; cần chuyển Redis nếu scale nhiều node).
- Google OAuth trên Google Cloud đang ở chế độ `Testing` (chỉ tài khoản có trong danh sách Test users mới đăng nhập được cho đến khi Publish app).
- Tiện ích Mochi cài trên Chrome cá nhân người dùng có đọc query param `?token=` tại `/oauth/link` (không làm lỗi app; có thể cân nhắc đổi sang `#challenge=` hoặc cookie `HttpOnly` khi tinh chỉnh bảo mật sau).

---

## 8. Blocker hiện tại

- **Không có blocker.** Cả 3 container Docker (`mysql`, `backend`, `frontend`) đều đang chạy khỏe trên `http://localhost:3000`.

---

## 9. Bước tiếp theo cần thực hiện

1. Cập nhật Google Sheet (`T07 / F03`, `T08 / F20`, rủi ro `R07` → `Đã xử lý`) khi cần đồng bộ bảng tiến độ.
2. Tiếp tục task ngày `18/12/2026`: **`T09 / F19`** (hoàn thiện lớp học phần) và **`T10 / F17`** (rà soát hoàn thiện quản trị tài khoản `/admin/users`), cập nhật lại Mục 1–9 của `HANDOFF.md` sau mỗi checkpoint.
