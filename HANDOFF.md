# HANDOFF.md — Tài liệu bàn giao công việc giữa Antigravity & OpenAI Codex

## 31/12/2026 · F17/F18 · Passkey Admin
- Đã được đồng ý thêm Yubico webauthn-server-core 2.10.1, Flyway V24 admin_passkeys (FK admin_totp). Mật khẩu luôn kiểm tra, sau đó Passkey hoặc TOTP/mã dự phòng. Challenge một lần gắn phiên + tài khoản + phiên bản, 180 giây. Chỉ định RP và origin theo APP_FRONTEND_BASE_URL. Không lưu khóa riêng.
- Tổng quan quản trị > Thêm Passkey, xác nhận bằng mã mới. Gỡ cũng yêu cầu xác thực lại. Hỗ trợ tối đa 5 khóa. Trình duyệt quyết định hiển thị QR khi chọn thiết bị khác, camera điện thoại và Bluetooth. Xem README. Chưa đăng ký thay Admin thật.
- Maven 49/49 H2 (mở rộng kiểm thử quyền, CSRF, options), TS/build đạt (cảnh báo JS >500 kB). Edge WebAuthn ảo + MySQL 8.4 cp-qa24 đã thử đăng ký, login, từ chối dùng lại, gỡ và đăng nhập dự phòng. Đã dọn QA. Chưa thử điện thoại thật, Bluetooth hoặc VPS. Docker chính V24 localhost:3000 healthy, frontend đã có Passkey, API chưa đăng nhập 401. Chưa push.

## 31/12/2026 · F17/F18 · Đặt lại 2FA cục bộ
- Theo yêu cầu chủ dự án, đã thu hồi khóa TOTP, mã dự phòng và tăng phiên bản phiên cho duy nhất Admin mẫu trên Docker localhost. Xác minh ngay sau giao dịch còn 0 khóa và 0 mã. Không lưu thông tin xác thực. Chủ tài khoản tự đăng nhập lại và thiết lập khóa mới. Không lặp lại thao tác reset.
- QR Google Authenticator chỉ dùng lúc thiết lập. Đăng nhập bằng cách quét QR trên điện thoại cần phương thức riêng như Passkey/WebAuthn, giữ lại TOTP.

## 31/12/2026 · F17/F18 · Thiết lập 2FA Admin bằng QR
- /admin/login hiển thị QR và khóa nhập tay cùng lúc khi có setupKey. Dùng qrcode.react 4.2.0 theo đồng ý của chủ dự án, tạo SVG cục bộ, không gửi khóa cho bên thứ ba. Giữ xác nhận 6 số, 8 mã dự phòng, thời hạn 5 phút. Không thay API/DB, không thiết lập lại Admin thật.
- 49/49 Maven H2, typecheck và build đạt (Vite cảnh báo JS >500 kB). Docker frontend đã cập nhật. Edge dùng phản hồi challenge giả lập và khóa ngẫu nhiên, đọc lại QR khớp URI TOTP, kiểm tra 375/768/1366px, nút xác nhận và đăng nhập đã thiết lập không hiện QR. Chưa quét bằng điện thoại thật. Chưa push.

## 31/12/2026 · T15/F11 và T16/F21 · Nghiệm thu bổ sung
- Sheet “Task theo tuần” dòng 24–25 là hai việc hạn 31/12. Chức năng chính có từ 30/12. Anti đồng bộ T15, T16 và F11, F21 thành Hoàn thành, tránh cộng lại giờ cũ. Sheet vẫn ghi Chưa bắt đầu. Giữ phân quyền đã chốt ở mục 45, trưởng nhóm duyệt và xử lý trong lớp, Admin duyệt cả đề và xử lý từng câu cộng đồng.
- T15 chặn gửi góp ý khi tác giả đã xóa tài khoản, vẫn duyệt được. T16 sửa đáp án câu thủ công cộng đồng không cần tự thêm lời giải hay nguồn. Nguồn bổ sung tối thiểu 10 ký tự. Kiểm tra 4 phương án phân biệt, đóng báo lỗi, điểm và đáp án cũ giữ nguyên.
- Maven H2 49/49 (mở rộng 2 luồng tích hợp), typecheck và build đạt, Vite cảnh báo JS >500 kB. Docker localhost:3000 healthy, GET health và hai trang Admin 200, API review/reports chưa đăng nhập 401. Chưa kiểm thử UI đăng nhập bằng trình duyệt lượt này. Không migration, chưa push.

## 31/12/2026 · F01/F04/F09/F18/F19 · Phương án B
- Docker chính đã cập nhật localhost:3000, MySQL từ V22 lên V23 thành công, ba dịch vụ healthy. Không thử xóa trên dữ liệu thật.
- /account cho học viên, quyền AI theo nhà cung cấp (một lần, ghi nhớ, rút lại), xuất ZIP, chuyển quyền cho thành viên, xóa sau xác thực mật khẩu hoặc OTP DELETE_ACCOUNT. Cloudinary xếp hàng qua lecture_image_objects, job mỗi giờ thử lại khi đúng cấu hình.
- Giữ câu lớp/đề đã công bố trong phạm vi cũ, bỏ tác giả, liên kết và nguồn cả ở bản luyện, ẩn danh báo lỗi, giữ điểm người khác. Lọc tên, email và điện thoại có thể bỏ sót văn bản tự do. Chuyển nội dung nghi vấn về PENDING.
- 49/49 Maven H2, typecheck và build đạt. MySQL 8.4 QA V23, Edge đăng ký/đăng nhập, rút quyền Groq, ZIP, xóa rồi 401, trang tài khoản 375px đạt. Google, OTP và Cloudinary dùng test double, không gọi AI thật. Cần duyệt pháp lý và bổ sung đầu mối, thời hạn lưu trước khi công bố.
- Đã dọn Docker thử cp-qa23 (tmpfs, 31935) sau khi hệ thống xét duyệt hoạt động lại. Hai commit triển khai d25472d, 6695425. Chưa push.

## 31/12/2026 · F01/F18 · Quyền riêng tư
- V23, bản nháp /privacy, /terms, đăng ký LOCAL/Google lưu đồng ý theo phiên bản, tài khoản cũ không hồi tố. H2 47 pass, typecheck/build đạt. Tiếp theo quyền AI, xuất và xóa theo phương án B. Chưa duyệt pháp lý.

## 30/12/2026 · F17, F18 · Xác thực hai lớp, nhật ký và kiểm tra quyền
- V22, /admin/login yêu cầu TOTP. Lần đầu nhập khóa thủ công và lưu riêng 8 mã dự phòng trong 5 phút. Chưa thiết lập hộ Admin thật. Dev giữ khóa mã hóa trong admin_keys. Khi chạy prod cần APP_ADMIN_TOTP_KEY ổn định và Brevo, xem README 3.3.
- Nhật ký Tổng quan Admin ghi khóa/mở khóa, duyệt/yêu cầu sửa đề và xử lý câu hỏi cộng đồng trong giao dịch. Không thu nội dung nhóm lớp. Bổ sung khóa khi xử lý OTP đồng thời, lọc kéo thả HTML.
- Java 21/H2 47/47, TypeScript và build đạt (cảnh báo JS >500 kB). Test duyệt route Spring bảo vệ khi chưa đăng nhập, các luồng chéo tài khoản/ID theo nhóm nghiệp vụ ở README 3.4. Không thay thế đánh giá bảo mật độc lập.
- Docker tạm MySQL 8.4 + Chromium đã thử TOTP và dùng lại mã dự phòng bị từ chối, khóa/mở khóa không khôi phục phiên, đổi mật khẩu giữ phiên hiện tại, quota ban đầu 50 và xem nhật ký. Đã dọn môi trường thử. Localhost 3000 chạy V22. Chưa thử email thật, AI bên ngoài hay VPS.

## 30/12/2026 · F04, F20 · Hạn mức và kiểm tra quyền
- V21 đếm chung chat và tạo đề theo ngày Việt Nam, APP_AI_DAILY_LIMIT=50. Tính khi chuyển sang nhà cung cấp, gồm lỗi. Giữ giới hạn phút. UI hiển thị số còn lại.
- jsoup theo đồng ý của chủ dự án. Lọc định dạng khi đọc/ghi. Rà route ID và bổ sung test truy cập chéo môn/buổi/bài. H2 45/45, typecheck và build đạt.

## 30/12/2026 · F01, F02, F17, F18 · Bảo vệ phiên và OTP
- V20 thu hồi phiên sau giao dịch đổi mật khẩu, đặt lại hoặc khóa. Đổi mật khẩu giữ phiên hiện tại. Guard kiểm tra phiên cả trên /auth/me.
- OTP gộp hạn mức gửi và nhập theo IP, email. Nginx ghi đè IP, backend trực tiếp bỏ qua forwarded. Profile prod/production từ chối khởi động khi tắt xác minh hoặc thiếu Brevo. Java 21/H2 đạt 43/43.

## 30/12/2026 · T08/F20, F06, F03 · Tự lưu và thùng rác (API)
- Flyway V19. PUT practice lưu câu hiện tại và lựa chọn theo đề cá nhân, nộp xóa nháp cùng giao dịch. PUT lecture bắt buộc version, autoSave không ghi chuỗi. Bản cũ trả 409.
- GET /api/v1/courses/trash, POST /api/v1/courses/trash/{kind}/{id}/restore. Ẩn cả cây khỏi JPA và AI, giữ mục đã xóa riêng. Dọn hàng giờ sau 30 ngày.
- Java 21/H2 đạt 41/41, gồm kiểm tra ghi muộn, tab cũ, chuỗi, quyền, khôi phục, hết hạn và giữ ảnh được bài trong thùng rác tham chiếu.
- Giao diện tự lưu bài giảng sau 900 ms, giữ con trỏ, báo xung đột và giữ văn bản để sao chép. Đề lưu tuần tự khi đổi câu hoặc đáp án. Thùng rác ở Môn học. Typecheck và build đạt, Vite cảnh báo gói JS lớn.
- MySQL 8.4 riêng đạt đăng nhập phiên mới, chuỗi 0, nguồn AI trả 404 khi xóa, khôi phục theo cây và nộp xóa nháp. Chromium đóng hẳn rồi đăng nhập mới vẫn giữ câu và đáp án, bài giảng, báo xung đột hai tab và khôi phục 2 buổi/2 bài. Docker localhost:3000 đã áp dụng V19.

> **Quy tắc cập nhật:** Cập nhật tệp này sau **mỗi task nhỏ hoặc checkpoint quan trọng** (không đợi hoàn thành cả tính năng). Tuyệt đối **không** ghi mật khẩu, API key, Client Secret hay dữ liệu nhạy cảm vào đây.

---

## 1. Thông tin phiên gần nhất

- **Bàn giao gần nhất** — 30/12/2026, mục 46–47 quản lý đề cá nhân và bản công bố. Mục 43 trở đi thay thế quyền duyệt mô tả ở mục 40–42.
- **Docker hiện tại** — `localhost:3000` đã áp dụng V18. Không dùng dữ liệu thử trên DB chính. Giữ `APP_CLOUDINARY_ENABLED=true`, `APP_CLOUDINARY_MIGRATE_EXISTING=false`.
- **Thiết kế đã duyệt** — Dùng bộ **Học vui V3** trên [Stitch Trợ lý ôn thi AI](https://stitch.withgoogle.com/projects/3867180787174139674) làm tham chiếu. Đã xác minh Canvas còn 23 màn hình V3 và 1 bảng Design System. Đã gỡ có thể hoàn tác 23 bản gốc và 3 phương án thử, giữ tệp nguồn trên Stitch.
- **Git** — V17 đã push ở `945bca9`. V18 commit cục bộ sau mỗi mốc, chưa push theo yêu cầu. Mẫu cũ `docs/design/` vẫn giữ cục bộ.
- **Specification & Implementation Plan liên quan:**
  - Kiến trúc nền & hướng dẫn chạy: `README.md`, `compose.yaml`, `.env.example`
  - Lược đồ DB hiện hành: `backend/src/main/resources/db/migration/V1..V18`
  - Backlog 30 tính năng (`F01–F30`) và 44 task (`T01–T44`) trên Google Sheet `1TT9LfiCjl84Y1X7ChczwClmUBtPZI0DlMf6r-pjXS_A`
  - Giao diện tham chiếu: Google Stitch project **"Trợ lý ôn thi AI"**

---


## 2. Các công việc đã hoàn thành

### Codex ngày 18/12/2026

- **T09/F19** — Kiểm tra mã 6 chữ/số trên cả UI và API, nhận chữ thường và bỏ khoảng trắng hai đầu. Kiểm tra số thành viên, rời lớp, chủ lớp giải tán kèm xác nhận. Hiển thị ngày tham gia thay số bộ đề giả. Liên kết `/question-bank?cohortId=…` giữ lớp, cho chọn lại trong danh sách của người dùng, báo khi lớp không còn, quay về đúng thẻ lớp. Nội dung kho đề thuộc F09 và còn dùng ComingSoonPage.
- **T10/F17** — Tìm tên/email và lọc vai trò, trạng thái tại DB. Hỗ trợ xóa bộ lọc, xác nhận theo email và tải lại danh sách theo bộ lọc hiện tại sau khóa/mở. Không cho tự khóa. Phiên cũ bị từ chối 403 và hủy khi truy cập API dữ liệu trong lúc tài khoản bị khóa.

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
  - `T07 / F03` và `T08` đã hoàn thành ngày 17/12/2026. `F20` còn tiêu chí chọn nguồn sinh đề AI theo bản Excel. Xem mục 10 trước khi đồng bộ Sheet.
  - T09/F19 và T10/F17 đã kiểm thử xong. Chờ cập nhật Sheet theo mục 11.
- **Tuần 3–6 (`28/12/2026 – 15/01/2027`):** `T11–T30` (sinh & duyệt câu hỏi AI, kho đề lớp, đóng góp/duyệt/báo lỗi, làm bài & thi thử bấm giờ, kết quả/lịch sử, sổ câu sai, thảo luận/phòng ôn tập, tiến độ, hồ sơ/lịch thi, test E2E & deploy v1.0).

---

## 4. Các file đã thay đổi ở checkpoint gần nhất

- **18/12** — Backend `JoinCohortRequest`, `AdminService`, `UserService`, `UserRepository`, mới `auth/ActiveSessionGuard.java`, mở rộng `TroLyOnThiIntegrationTests`. Frontend `App.tsx`, `useCohorts`, `StudyTogetherPage`, mới `CohortBankPage.tsx`, `AdminUsersPage`, `global.css`. Không thêm dependency hay migration.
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

- T10 kiểm tra trạng thái hiện tại trong DB với mỗi yêu cầu MVC `/api/v1/**` ngoài `/auth/**` có UserPrincipal. Các luồng xác thực giữ kiểm tra riêng. Chưa có cơ chế thu hồi toàn bộ phiên ngay tại lúc khóa nếu người dùng không gửi yêu cầu trong khoảng bị khóa.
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
| T09 + T10 | Maven clean test, npm typecheck và build, Docker Compose up --build --wait | PASS 20/20, mở rộng ca tích hợp hiện có. Typecheck, build đạt. Vite cảnh báo JS 752 kB. Docker chính đang chạy tại localhost:3000. | 2026-12-18 |
| Chrome E2E | Hai sinh viên và một admin trong Docker riêng, MySQL 8.4 RAM, tắt OTP và Cloudinary ở môi trường thử | PASS tạo, tham gia, kiểm số thành viên, vào và trở về từ kho đề, rời, vào lại, giải tán, URL cũ. Tìm, lọc kết hợp, khóa, 403 phiên cũ, mở khóa và kiểm tra danh sách. Không tràn trang tại các bước kiểm tra 360 và 1366 px. Đã dọn môi trường thử. | 2026-12-18 |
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

- Google Drive của Codex yêu cầu xác thực lại. Đã đối chiếu kế hoạch bằng bản Excel và lần đồng bộ của Anti trong mục 10. Chưa đọc được thay đổi trực tuyến sau lần đó.

---

## 9. Bước tiếp theo cần thực hiện

1. Anti đồng bộ T09 và T10 theo mục 11, sau đó cập nhật T11–T12 theo mục 15. Khi triển khai F09, kiểm tra thành viên ở Service cho mọi truy vấn bộ đề.
2. Nếu cần chuyển ảnh cũ đang lưu trong MySQL lên Cloudinary, đếm lại ảnh còn lưu trong MySQL, sao lưu trước và thực hiện theo `README.md` mục 3.1.

## 10. Bàn giao cập nhật Google Sheet ngày 18/12/2026

Đối chiếu [bảng tiến độ](https://docs.google.com/spreadsheets/d/1TT9LfiCjl84Y1X7ChczwClmUBtPZI0DlMf6r-pjXS_A/edit) theo **mã ở cột A**. Địa chỉ dưới đây lấy từ bản Excel “Trợ lý ôn thi”, có thể lệch nếu Sheet đã sắp xếp lại. Chỉ bổ sung phần còn thiếu, giữ ghi chú cũ, công thức, hạn và giờ ước tính. Chưa có số giờ thực tế để điền cột I của Task theo tuần.

### Trạng thái đề xuất sau khi đối chiếu

| Tab và mã | Ô trong bản Excel | Giá trị và ghi chú cần bổ sung |
|---|---|---|
| Task theo tuần · T07 | E8, K8 | **Hoàn thành** ngày 17/12. Môn → Buổi → nhiều Bài, sửa và lưu bài giảng, chuyển bài trong môn, giữ ID và nội dung cũ. 9ecb668 và 7199f7c. |
| Tính năng · F03 | E4 | **Hoàn thành**. Đã kiểm tra tạo, sửa, lưu và mở lại nội dung. |
| Task theo tuần · T08 | E9, K9 | **Hoàn thành** ngày 17/12 cho nhập PDF/DOCX/TXT ≤ 10 MiB, trích xuất tiếng Việt, nối hoặc thay nội dung và cảnh báo PDF scan. 9ecb668 và 7199f7c. |
| Tính năng · F20 | E21, xem K21 | Đề xuất **Đang code** nếu vẫn yêu cầu chọn bài làm nguồn sinh đề AI. Ngày 18/12, `/create-quiz` còn dùng `ComingSoonPage`. Chờ kiểm thử chọn nguồn khi tích hợp AI, kể cả khi % task xong đã là 100%. |
| Task theo tuần · T08.1 | K của T08 nếu chưa có dòng riêng | Cloudinary cho ảnh mới đã bật trên Docker cục bộ ngày 17/12. Đã thử dịch vụ thật qua backend. Còn thử qua UI sinh viên và chuyển ảnh cũ nếu được yêu cầu. Ghi dưới T08 để tránh tăng tổng 30 task. |
| Rủi ro · R07 | D8, F8 | **Đã xử lý** theo phương án cảnh báo PDF nghi là bản scan và cho dán văn bản bổ sung. Chưa có OCR. |
| Kế hoạch tuần · tuần 2 | L3, M3 | Demo tạo môn, thêm hai buổi, nhập tài liệu, lưu và chuyển bài. Còn T09/F19 và T10/F17. Kiểm tra số task và % tự tính ở Kế hoạch tuần và Tổng quan. |

### Nhật ký làm việc — tuần 2, loại “Làm việc”

Dùng ngày thực hiện ở A, tuần ở B, loại ở C. Với G dùng liên kết commit ở mục 1. Nếu đã có nhật ký cùng ngày và nội dung, cập nhật dòng đó.

| Ngày | D · Đã làm | E · Kết quả và việc tiếp theo | F · Vướng mắc | G |
|---|---|---|---|---|
| 16/12/2026 | Codex tiếp nhận tài liệu và code, chỉnh Stitch qua các phương án đến Học vui V3. Triển khai giao diện xác thực, tổng quan, môn, lớp, bảo mật và quản trị. Sửa SVG, icon di động, thêm chuyển động và thông báo góc phải 3 giây. | Stitch còn 23 màn V3 và 1 bảng thiết kế. Chrome kiểm tra 22 URL ở 4 kích thước, giải mã 8/8 SVG. | API mô phỏng. Các màn chờ triển khai chưa tính hoàn thành nghiệp vụ. | 9ecb668, commit ngày 17/12 |
| 17/12/2026 | Antigravity triển khai trình soạn thảo và nhập tài liệu V6–V7. Codex rà soát, sửa mã hóa ký tự, cảnh báo rời bài chưa lưu, đếm từ, giới hạn Nginx và dọn ảnh không còn tham chiếu. | 18/18 test đạt sau sửa. Kiểm tra tệp đúng 10 MiB và vượt 1 byte. | Nginx chuyển tiếp đến bước xác thực, nhận 403 khi thiếu phiên. | 9ecb668 và 7199f7c |
| 17/12/2026 | Codex thay phương án R2 bằng Cloudinary riêng tư V8, dùng Java 21, thêm kiểm tra quyền, dọn ảnh và chuyển ảnh cũ theo đợt. | Thử PNG thật, đọc có chữ ký khớp từng byte, thiếu chữ ký bị 401, đã xóa ảnh thử. | Chưa chuyển ảnh cũ, chưa triển khai VPS. | 7199f7c |
| 17/12/2026 | Codex triển khai buổi học V9, tìm không dấu, thu gọn theo buổi, cập nhật số liệu tổng quan và điều hướng di động. Commit và push lên master. | E2E riêng với 1 môn, 2 buổi, 3 bài. Docker sau V9 giữ 7 bài, 15 ảnh và CRC. Backend 20/20, typecheck và build đạt. | Vite cảnh báo gói JS khoảng 750 kB. | 7199f7c |
| 18/12/2026 | Codex đối chiếu Git, mã nguồn, bàn giao và cấu trúc bảng Excel. | Chuyển Antigravity cập nhật Sheet và xác nhận các dòng đã ghi tại đây. | Google Drive của Codex cần xác thực lại. | HANDOFF.md mục 10 |

**Đã xác nhận đồng bộ hoàn tất lên Google Sheet (Antigravity — 18/12/2026):**
- **`Tính năng`:** `F03` (`E4`) = `Hoàn thành`; `F20` (`E21`) = `Đang code` (chờ nối tiêu chí chọn bài làm nguồn sinh đề AI ở `F04`).
- **`Task theo tuần`:** `T07` (`E8` = `Hoàn thành`, giữ `I8` = `2,0`, cập nhật `K8` gồm `9ecb668` & `7199f7c` + V9); `T08` (`E9` = `Hoàn thành`, giữ `I9` = `2,0`, cập nhật `K9` gồm `9ecb668`, `7199f7c` & `T08.1` Cloudinary V8, không tăng tổng 30 task). Giữ nguyên `T09 / F19` và `T10 / F17` ở trạng thái `Chưa bắt đầu` do chưa có bằng chứng kiểm thử hoàn thành.
- **`Rủi ro`:** `R07` (`D8` = `Đã xử lý`, cập nhật `F8` ghi rõ cảnh báo `possiblyScanned` + dán bổ sung, chưa có OCR).
- **`Kế hoạch tuần` (Tuần 2, hàng 3):** Cập nhật `L3` (demo đạt tạo môn, thêm 2 buổi, nhập tài liệu, lưu và chuyển bài) và `M3` (3/5 task xong, còn `T09/F19`, `T10/F17`, `F20` chờ nối `F04`). Công thức tự tính xác nhận: `5` task, `3` xong (`60%`), `0` quá hạn, `9,5` giờ ước tính, `6,5` giờ thực tế.
- **`Nhật ký làm việc` (`A8:G12`):** Giữ nguyên dòng `16/12` của `T06/F18` ở hàng 7; ghi đầy đủ theo thứ tự thời gian 5 dòng từ hàng 8 đến hàng 12 (`16/12` Học vui V3, `17/12` T07/T08 + rà soát sửa lỗi, `17/12` T08.1 Cloudinary V8, `17/12` Môn → Buổi → Bài V9, `18/12` đối chiếu & đồng bộ Sheet) kèm link commit `9ecb668` và `7199f7c`.
- **`Tổng quan` (công thức tự tính đã đối chiếu):** `4/25` tính năng hoàn thành (`F01`, `F02`, `F03`, `F18`), `8/30` task hoàn thành (`27%`), `0` task quá hạn, `61,0` giờ ước tính, `19,5` giờ thực tế.

## 11. Chờ Antigravity đồng bộ bổ sung ngày 18/12/2026

Mục 10 là lịch sử trước khi triển khai hai task này. Tìm theo mã trên bảng trực tuyến trước khi ghi, giữ nguyên công thức và giờ thực tế nếu chưa có số liệu.

- **Task theo tuần** — T09 và T10 (E10, E11 theo bản Excel) → `Hoàn thành`. K10 ghi “Mã 6 ký tự, kiểm tra thành viên, rời/giải tán và giữ lớp khi vào kho đề. Nội dung chờ F09.” K11 ghi “Tìm tên/email, lọc kết hợp, xác nhận khóa/mở, danh sách cập nhật, chặn phiên bị khóa. Chrome và Maven đạt.”
- **Tính năng** — F19, F17 → `Hoàn thành`. Giữ F09 và F20 theo tiến độ riêng.
- **Nhật ký làm việc** — 18/12/2026, tuần 2, Làm việc, Codex hoàn thiện T09 và T10. Maven 20/20, typecheck, Vite, Docker và Chrome E2E đạt. Lấy mã commit theo mục 1 để bổ sung link GitHub.
- **Kế hoạch tuần và Tổng quan** — Bổ sung demo lớp và quản trị ở L3, M3 ghi F20 chờ F04. Nếu các dòng khác chưa thay đổi, kỳ vọng tuần 2 đạt 5/5, tổng 10/30 task và 6/25 tính năng. Đối chiếu kết quả tự tính rồi xác nhận lại tại đây.

## 12. Hộp thoại xác nhận nổi · Codex 18/12/2026

- Dùng chung `shared/components/ConfirmDialog.tsx` với `dialog.showModal()` và CSS trong `global.css` cho khóa/mở khóa tài khoản, rời/giải tán lớp, hủy liên kết Google và xóa môn/buổi/bài. Giữ hộp thoại riêng khi rời bài chưa lưu vì có ba lựa chọn.
- Hộp thoại có nền mờ, ưu tiên focus Hủy hoặc ô mật khẩu, đóng bằng Esc, nút đóng, Hủy hoặc bấm nền. Khóa thao tác khi đang gửi và báo lỗi trong hộp thoại. Không đổi API, phân quyền hay DB.
- TypeScript và Vite build đạt, cảnh báo JS 753 kB. Đã cập nhật Docker frontend tại localhost:3000. Anti ghi bổ sung vào nhật ký T09/T10 ngày 18/12.
- Chrome với API và MySQL thử riêng đạt ở 360 và 1366 px. Đã đo vị trí giữa màn hình, chiều cao hàng quản trị không đổi khi mở, thử Esc, Hủy, nút đóng, khóa/mở, rời/giải tán và xóa môn. Riêng hủy liên kết Google dùng phản hồi mô phỏng để kiểm tra lỗi và mật khẩu trống khi mở lại. Chưa thử riêng xóa buổi và bài qua Chrome.

## 13. T10/F17 · Lý do khóa tài khoản · 18/12/2026

- Flyway V10 thêm `users.lock_reason VARCHAR(500) NULL`. `User`, `UserService`, `AdminService`, `AdminController` và DTO quản trị nhận/trả `lockReason` tùy chọn. Lý do thuộc lần khóa hiện tại, bỏ khoảng trắng ở hai đầu, xóa khi mở khóa. Không lưu lịch sử hay trả lý do qua lỗi đăng nhập.
- Frontend `AdminUsersPage`, `adminApi`, types, `ConfirmDialog`, CSS. Admin nhập lý do trong hộp thoại Khóa, nhấn Mở khóa để xem lại, có thể bấm Hủy mà không thay đổi trạng thái.
- Maven H2 đạt 20/20 gồm từ chối 501 ký tự. Typecheck và build đạt, Vite cảnh báo JS 754 kB. Chrome + Docker MySQL 8.4 riêng đạt tại 360/1366 px, thử Esc rồi nhập lại, lưu/đọc 500 ký tự có tiếng Việt và xuống dòng, phiên bị khóa nhận 403, mở khóa xóa lý do.
- Anti cập nhật thêm ghi chú T10 và nhật ký 18/12 khi đồng bộ Sheet. Không tạo task mới.

## 14. T11–T12 · 18/12/2026

- T11/F04 và tiêu chí chọn nguồn F20. Đã thay ComingSoonPage tại `/create-quiz`, có lối vào từ Tổng quan, điều hướng và trang bài giảng đã lưu. Chọn một bài theo môn/buổi, xem trước phần văn bản, chọn model và 5/10 câu. Chia đoạn dài theo giới hạn nội bộ, không gửi tệp, không tự chuyển nhà cung cấp.
- T12/F05. Duyệt, sửa câu, 4 phương án, đáp án, giải thích, xem trích dẫn, bỏ từng câu, lưu và xem lại đề cá nhân. Có hộp thoại khi rời bản nháp. Đề đã lưu giữ nội dung và trích dẫn khi xóa bài gốc. F09 vẫn chờ. Xem F06 ở mục 16.
- Backend `quizzes/`, `QuizGenerationException`, `GlobalExceptionHandler`, `SecurityConfig` (STUDENT), Flyway V11 `personal_quizzes` và `quiz_questions`. Kiểm tra chủ bài trước khi gửi, chủ sở hữu bộ đề khi đọc, kiểm tra nguồn khi tạo và lưu. Dùng Java HttpClient và Jackson, không thêm dependency. Frontend `features/quizzes/`, tái sử dụng LectureExitDialog và ConfirmDialog. Xem README mục 3.2 để bật Gemini 3.1 Flash-Lite hoặc GPT-OSS 120B trên Groq. Hai biến trong .env đã để trống khi triển khai, không ghi giá trị khóa vào tài liệu.
- Maven 21/21 gồm Java HTTP giả lập cho hai model, 5/10 câu, JSON sai, 429, trích dẫn và cách ly dữ liệu. TypeScript và build đạt, Vite cảnh báo JS 765 kB. Chrome ở 360/1366 px trên Docker riêng với MySQL 8.4 và Spring thật, mô phỏng danh sách model và phản hồi tạo câu. Đạt luồng chưa cấu hình, chọn từ bài, lỗi 429 rồi thử lại, chỉnh sửa, đổi đáp án, bỏ câu, lưu và mở lại với 5/10 câu.
- Trạng thái trước khi có khóa, đã kiểm chứng tiếp ở mục 15. R01 kiểm tra cấu trúc và đoạn nguồn, vẫn cần duyệt kiến thức. R04 có giới hạn, timeout và thử lại thủ công. Xem kết quả thử thật ở mục 15. Chưa commit/push phần AI.

## 15. T11 · Tách Groq và Grok của xAI

- Thêm Grok 4.7 qua Responses API, JSON Schema và store=false. Không tự chọn Grok tính phí. Cấu hình riêng trong Compose và README mục 3.2. Kiểm tra sai loại khóa, phản hồi lỗi và 402 bằng mô phỏng. Không ghi giá trị khóa.
- Hai khóa đã lưu là Gemini và Groq. Grok 4.7 của xAI dùng biến riêng, chưa có khóa và chỉ kiểm thử mô phỏng. Java HTTP, Maven 21/21, TS và Vite đạt, JS 765 kB. Không thay đổi DB so với V11.
- Chrome + Spring + MySQL RAM riêng, dùng bài mẫu tự soạn về CSDL. Gemini 3.1 Flash-Lite 3,46 giây và GPT-OSS 120B trên Groq 2,43 giây, mỗi model một lượt 5 câu, cả hai đã qua kiểm tra và lưu thành công. Thời gian chỉ phản ánh lần thử này. Luồng 10 câu đã kiểm thử với phản hồi mô phỏng.
- Anti ghi nhật ký 18/12 và đối chiếu T11/F04, T12/F05, F20 theo mục 14–15. Tạo đề thật và duyệt/lưu cá nhân đã chạy. T13/F09 chưa triển khai. Chưa đồng bộ Sheet hoặc commit/push phần AI.

## 16. T17/F06 và T19/F07 · Luyện lại đề đã lưu

- Flyway V12 thêm quiz_attempts và quiz_attempt_answers, không sửa dữ liệu bộ đề cũ. Backend quizzes/Attempt*, QuizAttempt và QuizRepository, mở rộng TroLyOnThiIntegrationTests. Chấm điểm trên máy chủ theo thang 10, bỏ trống 0 điểm, giới hạn chủ sở hữu và chống nộp trùng theo submissionId. Kết quả tham chiếu câu hỏi đã lưu, hiện không có sửa đề sau khi lưu.
- Frontend features/quizzes, CohortBankPage, StudentLayout, App, ConfirmDialog và CSS. /question-bank mở đề cá nhân, kho lớp vẫn có tab riêng. Làm bài từ Kho đề hoặc Tạo đề, kết quả và lịch sử /history cho phép làm lại với đáp án trống. Không gọi AI. Chưa lưu nháp lượt đang làm, có cảnh báo rời trang.
- Maven H2 21/21 gồm ẩn đáp án, cách ly tài khoản, bỏ trống, lựa chọn sai định dạng, nộp trùng. TypeScript và Vite đạt, cảnh báo JS 775 kB. Chrome với Spring và MySQL 8.4 riêng, kiểm tra 360/1366 px, 5 câu, lượt 1 đạt 2/10, lượt 2 đạt 10/10. Mở lại đúng kết quả lượt 1, bắt đầu từ kho đề không còn lựa chọn cũ.
- Anti ghi nhật ký 18/12, đối chiếu hoàn thành T17/F06 và T19/F07 cho đề cá nhân. Không đánh dấu T18/F23 thi thử bấm giờ, F09 kho lớp hoặc F08 sổ câu sai. Chưa cập nhật Sheet hay commit/push.

## 17. Dữ liệu mẫu để thử AI · 18/12/2026

- Theo yêu cầu, chỉ thêm dữ liệu vào một tài khoản sinh viên trong MySQL Docker cục bộ. Sáu môn có hậu tố “· Mẫu AI”, mỗi môn 2 buổi × 2 bài. Không sửa bản ghi cũ, không thêm tài khoản, không gọi AI.
- Đã đọc lại sau COMMIT, xác nhận 6 môn, 12 buổi, 24 bài có văn bản và thời điểm lưu. Đây là dữ liệu người dùng muốn giữ để thử, không phải migration hay dữ liệu cho VPS. Không tính thêm task.

## 18. UI/UX · 21/12/2026

- Codex · Chỉ frontend và bàn giao, chưa commit. Giữ Soft Neo-Brutalism, logo, mascot và API. Thay đổi AI/thi thử đang có trong working tree thuộc checkpoint trước.
- AppSidebar dùng chung hai vai trò, lưu localStorage theo ID, menu dialog ≤1040px. TooltipLayer, focus, thông báo lỗi 3 giây kèm lỗi nội tuyến (trong dialog chỉ hiện nội tuyến), skeleton và chuyển động có reduced motion. Môn học ≤820px chọn môn riêng, tìm không dấu, accordion, đọc ước tính 900 ký tự/phút. Chưa có API hoàn thành bài để tính % tiến độ.
- Chrome trên Docker cô lập dùng nội dung 6 môn Mẫu AI. Kiểm tra 13 trang × 8 chiều rộng 375–1920 px, không thấy tràn ngang trang. Banner tại 1366×700 từ 178 xuống 154 px, bài đầu trên 375 px từ y=691 lên 464. Kiểm tra màu chữ trên nền tính được, sửa liên kết KPI admin. Chưa kiểm toán WCAG đầy đủ hay thử thiết bị thật.
- Đã thử tạo và đổi tên môn, tạo buổi và bài, mở bài, hủy và xác nhận xóa ba cấp, lọc, tooltip, sidebar sau tải lại, Space/Enter/Esc, chặn đăng xuất khi chưa lưu, toast. Đã dọn Docker thử. Frontend localhost:3000 HTTP 200 đúng bundle mới, backend/MySQL healthy.
- Typecheck, build Vite, Maven 21/21, git diff --check đạt. Không có script lint/test frontend. Vite cảnh báo JS 781 kB, cân nhắc tách theo route sau khi thống nhất. Chưa kiểm tra mọi luồng AI, OAuth, thi và nộp bài trên trình duyệt.

## 19. Checkpoint Git · 21/12/2026

- Khôi phục cấu hình Docker mặc định theo yêu cầu. Bản bàn giao gồm tạo đề AI, luyện lại đề, lịch sử và cập nhật UI/UX ở các mục trên. Backend 21/21, frontend typecheck và build đạt, API health qua localhost:3000 trả 200. Tra commit bằng `git log -1 --grep="21/12/2026 - T11"`.

## 20. 28/12/2026 · T11/F04

- Sheet còn ghi chưa bắt đầu. Chức năng đã có từ f89ede0. Bổ sung kiểm tra JSON trùng khóa, trường ngoài schema, số câu và kiểu đáp án ngay tại QuizAiClient. Không đổi API hay DB.
- QuizPage chặn gửi lại văn bản cũ khi SOURCE_CHANGED, cho tải lại và xem trước, giữ mô hình còn khả dụng và số câu. Lỗi tạm thời vẫn thử lại thủ công.
- Maven H2 21/21, typecheck và build đạt. Chrome kiểm thử bản build với API mô phỏng cho cả 5 và 10 câu qua lỗi nguồn cũ → tải lại → 429 → thử lại → duyệt. Chưa gọi AI thật trong đợt này. Vite cảnh báo JS 782 kB. Anti đối chiếu T11, không tính lại phần đã triển khai. Chưa chỉnh Sheet, chưa commit.
- Docker đã dựng lại backend và frontend. Backend, MySQL healthy, /api/v1/health qua localhost:3000 trả 200.

## 21. Môn học · 28/12/2026

- T11 đã commit cục bộ 222867e, chưa push. Phần giao diện sau commit gồm CoursesPage.tsx, StudentLayout.tsx và global.css. Giữ nguyên dữ liệu, route và API. Tách nhãn Mẫu AI khi hiển thị, giới hạn 2 dòng, thẻ trung tính, mũi tên có nhãn, nút Sắp ra mắt disabled. Dưới 1024px dùng bộ chọn môn có sẵn.
- Chrome với 6 môn mẫu từ MySQL, mô phỏng phiên và phản hồi đọc dữ liệu. 1440/1024/900/375px không tràn ngang. 375px nút sửa/xóa 44px, chữ phụ 14px. Đã kiểm tra hover, thu gọn buổi và mở/hủy hộp thoại. Typecheck và Vite đạt, cảnh báo chunk 782 kB. Docker frontend đã cập nhật. Chưa commit phần giao diện này.

## 22. Bàn giao Git · 29/12/2026

- Bản bàn giao trên master gồm T11/F04 (`222867e`) và giao diện Môn học (tra bằng `git log -1 --grep="29/12/2026 - T07"`). Đã chạy lại typecheck và build frontend thành công. Vite vẫn cảnh báo gói JS 782 kB.

## 23. 29/12/2026 · Đối chiếu Stitch Học vui V3

- Chỉnh CoursesPage.tsx và global.css theo ảnh Môn học & Bài giảng. Ưu tiên Arial trước Segoe UI trên trang môn và điều hướng sinh viên. Dùng lại book.svg ở banner vàng, giấy mint và thẻ trắng. Giữ Môn → Buổi → Bài, nhãn Mẫu AI, tìm kiếm, API và route.
- Typecheck, build và Docker frontend đạt. Chrome dùng phiên mô phỏng và dữ liệu sáu môn mẫu, không tràn ngang ở 375/768/1024/1366/1440 px. Đã mở và hủy hộp thoại đổi tên, xóa môn. Chưa commit thay đổi này.

## 24. 29/12/2026 · T12/F05

- Sheet “Task theo tuần” dòng 13, “Tính năng” dòng 6. Đã nghiệm thu duyệt và lưu đề cá nhân. Anti có thể cập nhật T12/F05 và nhật ký 29/12. Không tính kho đề lớp. Chưa sửa Sheet hoặc commit.
- QuizPage, QuestionReview và global.css bổ sung nhãn đáp án đúng, tên bài nguồn, chuyển câu trước/sau, báo rõ vị trí câu trùng, xác nhận bỏ câu và liên kết Kho đề cá nhân sau khi lưu. Giữ ít nhất một câu. Không thay API, DB hoặc logic backend. Còn thay đổi Stitch ở mục 23 trong working tree.
- Mở rộng TroLyOnThiIntegrationTests. Maven 21/21, typecheck, build và git diff --check đạt. Vite cảnh báo JS 784 kB. Chrome 375/1440 px với Spring và MySQL 8.4 riêng, mô phỏng danh sách model và phản hồi AI. Thử trùng câu/phương án, sửa câu 2 và đáp án B, hủy rồi bỏ câu 3, lưu 4/5 câu, xem kho và mở lại sau tải trang. Đáp án, lời giải, nguồn và thứ tự đúng.
- Đã khởi động lại Docker Desktop theo đồng ý của người dùng khi Docker treo. Đã dọn DB và mạng thử. Frontend localhost:3000 cập nhật, backend và MySQL chính healthy.

## 25. Bàn giao Git · 29/12/2026

- Gộp giao diện Môn học theo Stitch ở mục 23 và duyệt đề AI ở mục 24 vào cùng commit. Tra bằng `git log -1 --grep="29/12/2026 - T12 (F05)"`. Google Sheet vẫn cần đồng bộ T12/F05.

## 26. Thiết kế Học vui · 29/12/2026

- `docs/design/hoc-vui-pet.html` là mẫu độc lập cho Tổng quan, Lộ trình học và Hỏi Bắp. Dùng lại mascot V3, tên Bắp tạm đặt. Dữ liệu minh họa trong phiên, chưa nối AI, gửi nhắc hay sửa ứng dụng.
- Chrome headless 375/1024/1440 px không tràn ngang, ảnh PNG cùng thư mục. Đã thử cập nhật tiến độ, giờ nhắc, mở hộp thoại và hỏi nhanh.
- Đã nhập 3 bản HTML tĩnh qua Upload Files của Stitch, căn desktop cùng hàng và kiểm tra lại ở tab mới có 26 nhãn Học vui V3, gồm Tổng quan cùng Bắp, Lộ trình học tập và Hỏi Bắp. MCP chỉ liệt kê 23 màn hình cũ. Kích thước căn bằng tay, chưa xác nhận chính xác 1440 px. Chờ duyệt thiết kế và quy tắc tính chuỗi ngày, nhắc lịch trước khi tích hợp.

## 27. Stitch · Pet nổi · 29/12/2026

- Dùng bộ **Học vui V3 · Pet 1–8** thay cho ý tưởng tab Hỏi Bắp ở mục 26. Tạo Pet khi đăng nhập lần đầu, chọn ngoại hình và tên, Pet nổi bám 4 cạnh, chat cạnh Pet, đổi hoặc ẩn trong Hồ sơ. Bắp là tên minh họa.
- Đã nhập 8 màn hình HTML tĩnh vào Stitch và xác minh 34 nhãn trong tab mới. Giữ bản cũ để so sánh. Chuyển động chỉ là bảng trạng thái, chưa triển khai kéo thả, AI hay lưu cấu hình trong ứng dụng.

## 28. Google Sheet · Pet và lịch học · 29/12/2026

- Đã ghi và đọc lại Tính năng A27:K31 (F26–F30), Task theo tuần A32:K45 (T31–T44), Kế hoạch tuần M4 và Nhật ký làm việc A13:G13. Dropdown G2:G45 nhận F01–F30.
- T31 hoàn thành thiết kế. T32–T44 chưa bắt đầu, chưa phân tuần/hạn/giờ, giữ lịch v1.0. Sheet hiện 12/44 task (27%). T12/F05 ở mục 24 vẫn cần đồng bộ riêng, chưa tính vào kết quả này.

## 29. Phân lịch Pet · 29/12/2026

- Đã xác minh trên Sheet, thay lịch chờ ở mục 28. Ngày 29/12 xếp T32–T37 và T42. Tháng 01/2027 xếp T39 ngày 04, T40 ngày 05, T38 ngày 11, T43 ngày 12, T41 ngày 13, T44 ngày 14. Giữ phát hành 15/01.
- Đã đồng bộ tuần dự kiến F26–F30, Kế hoạch tuần M4:M7 và Nhật ký dòng 14. Cả 13 task vẫn chưa bắt đầu, chưa ước tính giờ. Tuần 4–5 đã vượt 10 giờ/tuần trước khi thêm việc.

## 30. Backend Pet · 29/12/2026

- T32–T37, T42. V13–V14, API sinh viên `/api/v1/pet`, `/pet/skip`, `/pet/chat`, `/study-streak`. Truy vấn theo tài khoản phiên. Chat dùng chung giới hạn với tạo đề, tối đa 3 lượt trước và 5.000 ký tự đầu bài đã lưu nếu người học chọn gửi. Không lưu hội thoại vào DB.
- T37 đang dùng giờ Việt Nam. Tính 1 ngày khi nộp đề có chọn ít nhất 1 đáp án hoặc lưu nội dung bài học đã thay đổi và không rỗng. Giữ chuỗi đến hết ngày kế tiếp. V14 lấy lại ngày nộp đề cũ đủ điều kiện, không suy đoán lịch sử sửa bài. Chờ xác nhận quy tắc.
- Maven Java 21 đạt 25/25, gồm phân quyền, phiên Google mô phỏng, trùng ngày, qua nửa đêm, đứt chuỗi và HTTP giả lập Gemini, Groq, Grok. MySQL 8.4 riêng chạy V13–V14, kiểm tra lưu Pet và lưu bài nhiều lần. Chưa dùng Google hoặc AI thật.

## 31. Giao diện Pet · 29/12/2026

- `frontend/src/features/pets` gắn vào StudentLayout, không thêm mục sidebar. Lần đầu tải tài khoản sinh viên chưa có cấu hình sẽ mời tạo hoặc để sau. Tùy chỉnh, ẩn và bật lại trong Tài khoản. Kéo đến 4 cạnh, phím mũi tên di chuyển, Shift + mũi tên đổi cạnh. Nhấn Pet mở chat, Esc thu nhỏ, đổi trang hoặc mô hình xóa chat.
- Hiện chuỗi trong chat. Pet phản hồi khi lưu bài, nộp đề, ngủ sau 60 giây và nhắc nghỉ sau 25 phút mở trang. Nhắc theo lịch là T41. Giữ lịch tháng 01 ở mục 29 cho T38–T41, T43–T44.
- Typecheck và build đạt, Vite cảnh báo JS 806,89 kB. Chrome trên Docker riêng đã thử tạo, bỏ qua, ẩn/bật, lưu qua tải lại, kéo 4 cạnh bằng chuột và cảm ứng giả lập, Shift + mũi tên, Esc, 429 và thử gửi lại kèm bài. Kiểm tra ngủ, nhắc nghỉ bằng đồng hồ ảo và giảm chuyển động. Trang Tài khoản không tràn ngang ở 375/390/768/1024/1280/1366/1440/1920 px.

## 32. Docker và tiến độ · 29/12/2026

- Docker chính `localhost:3000` đã build lại, Flyway từ V12 lên V14, ứng dụng và DB báo UP. Xác nhận bundle có Pet, gọi Pet và chuỗi khi chưa đăng nhập trả 401. Đã dọn môi trường riêng cp-pet29. Không thử đăng nhập trên DB chính.
- Google Sheet đã đọc lại T12, T31–T36 hoàn thành, T37 và T42 chờ review theo mục 30. F05, F26 hoàn thành, F27 đang test, F28 và F30 đang code. Kế hoạch tuần M4, Nhật ký dòng 15. Tổng 18/44 task (41%), tuần 3 đạt 8/10.
- Bàn giao Git trên `master`. Tra bằng `git log -1 --grep="29/12/2026 - T32–T37, T42"`. Mẫu HTML và ảnh ở `docs/design/` thuộc phương án cũ tại mục 26, chỉ giữ cục bộ.

## 33. Nghiệm thu ngày 29/12/2026 · thay trạng thái chờ tại mục 30–32

- Người dùng đã chốt T37 theo giờ Việt Nam như mục 30. Lưu bài có thay đổi và nộp hai lượt đề trong cùng ngày vẫn tính một ngày.
- T42 đã thử thật qua cửa sổ Pet trên Chrome với bài tự tạo. Gemini 3.1 Flash-Lite và GPT-OSS 120B qua Groq đều trả HTTP 200, đúng mã bài và hai trường khóa chính. Không gọi Grok/xAI.
- T17/F06 và T19/F07 hoàn thành cho đề cá nhân. Kiểm tra lại trên bản `77097e4` với MySQL 8.4 riêng, hai lượt 5/10 và 10/10. Làm lại không giữ lựa chọn cũ, mở lại đúng lượt đầu, có đáp án, giải thích và trích dẫn. Đã dọn cp-verify-pet42. Backend và DB chính báo UP.
- Sheet đã xác minh T17, T19, T37, T42 hoàn thành, nhật ký dòng 16. Tổng 22/44 (50%), tuần 3 đạt 10/10, không còn task chờ review. F28 và F30 còn T38, T43 theo lịch. Tiếp theo ngày 30/12 là T13–T14 cho kho đề lớp và đóng góp câu hỏi.

## 34. T13–T14 · Kế hoạch 30/12/2026

- V15 và API sinh viên `/api/v1/cohorts/{cohortId}/bank`. Gửi câu vào `/contributions` luôn PENDING. Danh sách chung chỉ có PUBLISHED, nhóm theo tên chương trong lớp, tối đa 10 câu/đề. Mở qua POST `/sets/{key}` tái sử dụng bản đề theo người học, tách kho cá nhân. Kiểm tra thành viên cả khi làm, nộp và xem lịch sử.
- Maven H2 25/25 ở checkpoint backend, có dữ liệu kiểm thử công bố riêng cho T13. Chưa triển khai duyệt thật T15. Đang nối giao diện và kiểm tra MySQL.

## 35. Nghiệm thu T13/F09 và T14/F10

- `/question-bank?tab=classes` chọn lớp và chương, làm đề đã công bố, xem kết quả và lịch sử. `CohortBankPage`, `ContributionDialog` và `QuizPage` hỗ trợ tự soạn hoặc gửi riêng câu đang duyệt từ nháp AI, kiểm tra trích dẫn bài thuộc tài khoản, giữ nguyên nháp. Câu đã gửi chỉ hiện cho tác giả trong lớp.
- Bản cuối đạt Maven Java 21 25/25, typecheck, build, git diff --check. Vite cảnh báo JS 817,09 kB. Chrome và MySQL 8.4 riêng đã thử tự soạn, nháp AI mô phỏng, 13 câu công bố thử chia thành 3 đề qua 2 chương, lọc, nộp và xem kết quả. Hai tài khoản xác minh không đọc chéo, không dùng bài riêng của người khác, chặn mở/nộp đề bị ẩn và khóa truy cập sau khi rời lớp. Không tràn ngang ở các độ rộng kiểm tra 375–1440 px, trạng thái trống kiểm tra thêm 1920 px.
- Docker chính đã build, V14 → V15, API và DB UP, bundle có kho đề và biểu mẫu, truy cập chưa đăng nhập trả 401. Đã dọn `cp-bank30`. Chỉ thiết lập PUBLISHED/HIDDEN trong môi trường thử. T15 cần thêm giao diện và API duyệt, góp ý, công bố. T16 cần xử lý báo lỗi và việc cập nhật đề đã lưu khi chỉnh sửa câu đã công bố.
- Chưa commit/push T13–T14. Google Drive không còn kết nối trong phiên. Anti đồng bộ T13, T14, F09, F10 thành Hoàn thành và bổ sung nhật ký theo mục này. T15 và T16 chưa làm. Bảng đã xác minh gần nhất 22/44 ở mục 33.

## 36. T38/F28 · Chuỗi ngày học trên Tổng quan

- Làm sớm theo yêu cầu. Thẻ dưới banner hiển thị chuỗi, kỷ lục, 7 ngày gần nhất và việc cần làm hôm nay. Dùng chung API T37 với Pet qua `useStudyStreak`. Cập nhật khi học, quay lại tab và sang ngày mới ở Việt Nam. Không sửa quy tắc tính ngày, API hoặc DB.
- Maven Java 21 và H2 đạt 26/26, gồm chuỗi 10 ngày qua năm mới. Typecheck, build và git diff --check đạt. Vite vẫn cảnh báo JS 821,90 kB.
- Chrome và MySQL 8.4 riêng đã thử bắt đầu, đứt chuỗi, giữ kỷ lục, học hôm qua, lưu hai lần hôm nay chỉ cộng một ngày, đối chiếu với Pet, bàn phím, mở Môn học và Kho đề, thử lại sau lỗi tải. Trình duyệt đặt giờ Los Angeles vẫn hiển thị đúng ngày Việt Nam. Mô phỏng đồng hồ trình duyệt qua nửa đêm Việt Nam đã phát sinh lượt tải mới. Sửa chồng ngày ở 1041 px bằng CSS container query, kiểm tra lại 19 độ rộng từ 320 đến 1920 px.
- Đã dọn `cp-streak38`. Docker chính chỉ build lại frontend, đã xác minh JS và CSS mới tại `localhost:3000/overview`, API và DB UP. Chưa commit/push hoặc sửa Sheet. Anti cập nhật T38 và F28 hoàn thành sớm cùng nhật ký khi đồng bộ mục 35. Lộ trình và lịch nhắc vẫn theo kế hoạch riêng.

## 37. T42 · Nâng cấp Pet thành gia sư ôn tập

- `TutorPrompt` hướng dẫn giải thích, gợi ý từng bước, hỏi và chấm, sửa sai và nhận biết thiếu dữ kiện. `LessonExcerpt` chọn theo từ khóa tiếng Việt có hoặc không dấu và ngữ cảnh từ bài đã lưu khi người học tích gửi. Thay cách cắt 5.000 ký tự đầu tại mục 30, giữ giới hạn 5.000 ký tự tổng cộng, 3 lượt trước và phân quyền cũ. Không fine-tune, không lưu chat, không đổi API, DB hay thêm thư viện.
- PetChat thêm gợi ý có thể sửa trước khi gửi, ô nhiều dòng và cuộn tới đầu câu trả lời dài. `TutorAnswer` hiển thị nhấn mạnh, mã và ký hiệu toán cơ bản bằng React, không chèn HTML. Maven 32/32, typecheck và build đạt trước vòng chỉnh cuối.
- Gemini tìm được dữ liệu nằm sau 8.000 ký tự và báo thiếu tên giảng viên. Groq đợi đáp án, hiểu "B", gợi ý một bước. Một lần Groq tính đúng nghiệm nhưng suy đoán sai nguyên nhân học viên làm sai. Bổ sung hướng dẫn chỉ kiểm chứng các bước được cung cấp và ví dụ chữa bài.
- Thử lại trên GPT-OSS 120B qua Groq với 5x − 7 = 18, x = 3. Pet thay số, đối chiếu 8 ≠ 18, giải và kiểm tra x = 5. Bài có bước làm sai 4(x + 3) = 4x + 3 được chỉ ra đúng lỗi phân phối. Đây là kiểm tra mẫu, AI vẫn có thể sai. Không gọi Grok/xAI thật.
- Bản cuối đạt Maven 32/32, typecheck, build và git diff --check. Vite cảnh báo JS 824,71 kB. Chrome với MySQL riêng không tràn ngang ở 9 độ rộng từ 320 đến 1920 px. Đã thử Shift + Enter, giới hạn 3 lượt, đổi nguồn, đổi mô hình, 429 và công thức cơ bản (phản hồi mô phỏng cho 429 và định dạng). Biểu thức phức tạp có thể hiện nguyên văn.
- Đã dọn `cp-tutor` và cập nhật Docker chính tại localhost:3000. Backend, frontend healthy, DB UP, xác nhận bundle có gợi ý mới. Chưa commit/push hoặc sửa Sheet. Ghi nhật ký bổ sung T42 khi đồng bộ, không cộng lại task đã hoàn thành.

## 38. T42 · Pet đọc danh sách môn theo tài khoản

- Tra cứu môn và bài trực tiếp trong `PetCourseGuide` bằng ID phiên và dữ liệu `CourseService`. API chat bổ sung `links` để mở môn hoặc bài thật. Kế hoạch ôn tập có thể dùng tối đa 2.000 ký tự tên và số lượng liên quan. Không lấy toàn văn bài cho truy vấn mục lục. Nội dung bài vẫn cần người học chọn gửi.
- Nút Môn của mình, chọn môn theo tên hoặc số ngay sau danh sách. Nhấn liên kết đi tới môn hoặc bài. Lên lịch ôn chỉ tạo đề xuất trong chat. Quy tắc nhận diện dựa vào từ khóa và tên chuẩn hóa, câu diễn đạt khác có thể cần dùng nút gợi ý. Danh sách liên kết không đưa vào lịch sử gửi AI.
- Chrome và MySQL 8.4 tạm đã thử câu “ôn những môn học có ttrong hệ thôngas”, hai tài khoản riêng, trống, đổi tên khi chat đang mở, chọn số, tên không dấu có nhãn Mẫu AI, mở bài. Không tràn ngang tại 9 độ rộng 320–1920 px. Gemini thật đã gợi ý lịch 2 ngày theo đúng 2 bài và hỏi đúng chủ đề bài đầu sau khi chọn môn bằng số.
- Maven 36/36, typecheck, build và git diff --check đạt. Vite cảnh báo JS 825,79 kB. Đã dọn `cp-petcourses`. Docker chính chỉ cập nhật backend và frontend, cả hai healthy, API và DB UP, bundle có liên kết môn. Chưa commit/push hay sửa Sheet. Khi đồng bộ ghi nhật ký bổ sung T42, không cộng task mới.

## 39. T42 · Ôn theo nội dung toàn môn trong chat

- Thay yêu cầu mở từng bài ở mục 38. Chọn môn bằng nút, tên hoặc số, trả `studyCourse` rồi gửi `studyCourseId` khi hỏi tiếp, tách biệt với cặp `courseId` và `chapterId` để ôn một bài. Hiển thị môn đang ôn, đổi hoặc bỏ nguồn xóa lịch sử. Không tự gọi AI lúc chọn môn.
- `ChapterService` kiểm tra chủ sở hữu, đọc từng nhóm 6 bài. `CourseExcerpt` xếp hạng nội dung văn bản đã lưu, tối đa 5.000 ký tự gồm tên nguồn trước khi gọi AI. Không đổi schema hoặc thêm thư viện. Không OCR ảnh, chưa bảo đảm bao phủ hết môn dài.
- Vòng đầu Maven 40/40, typecheck, build. Chrome và MySQL tạm với Gemini đã thử hai bài ở hai nhóm truy vấn, mã và thời hạn riêng từng bài, đổi môn, bỏ chọn, tên không dấu, số thứ tự, môn trống và chế độ một bài. Kiểm tra không tràn ngang 9 độ rộng từ 320 đến 1920 px.
- Bản cuối nhấn Môn của mình để xem ngay. Giữ trích đoạn tốt nhất của từng bài trước khi bổ sung chi tiết. Maven 41/41, typecheck, build và git diff --check đạt. Cảnh báo JS 827,17 kB. Chrome thử lại với Gemini, trả lời đúng câu nối tiếp và đổi nguồn. Kiểm tra ôn riêng một bài có một lượt quá thời gian chờ của kịch bản, chạy lại đạt.
- Đã dọn `cp-petreview`. Docker chính cập nhật backend và frontend, healthy, API và DB UP, xác nhận bundle có chế độ ôn cả môn. Chưa commit/push hay sửa Sheet. Khi đồng bộ ghi nhật ký bổ sung T42.

## 40. 30/12 · T13–T16, checkpoint backend

- Sheet trực tuyến ở chế độ chỉ xem. T13–T14 nằm ở dòng 22–23, đã có từ mục 35. Người dùng yêu cầu làm sớm cả T15/F11 và T16/F21 của 31/12.
- V16 bổ sung góp ý, phiên bản và báo lỗi. Admin duyệt hoặc yêu cầu sửa. Tác giả sửa rồi gửi lại. Người làm báo theo vị trí câu của bản đề lớp. Admin xử lý cả nhóm báo lỗi đã xem bằng cách giữ, sửa hoặc ẩn câu.
- Java 21, H2 đạt 41/41. Kiểm thử tích hợp dùng API quản trị thay cập nhật trực tiếp trạng thái trong DB. Có kiểm tra góp ý, phân quyền, báo trùng, phản hồi mới khi đang xử lý, mở lại đề mới và giữ điểm cũ. Đang nối UI và kiểm tra MySQL 8.4.

## 41. 30/12 · Kiểm tra hai vai trò trên Docker riêng

- Typecheck và build đạt. MySQL tạm trong RAM đã chạy V1–V16. Trình duyệt ở localhost:31930 thử quản trị viên yêu cầu sửa, công bố câu khác, học viên xem góp ý và gửi lại, báo lỗi khi làm bài, giữ lựa chọn và đạt 10/10. Admin thấy lời giải gửi lại, xem phản hồi trên Tổng quan, sửa lời giải và xem lịch sử Đã xử lý.
- Đã kiểm tra chiều ngang trang báo lỗi ở 375, 390, 768, 1024, 1280, 1366, 1440 và 1920 px. Bản thử chỉ cho phép origin localhost:31930, truy cập 127.0.0.1 trả 403 khi đăng nhập. Không thay đổi cấu hình CORS. Phát hiện nút báo lỗi chưa đồng bộ giữa lúc làm bài và kết quả, đang bổ sung trạng thái theo người dùng và phiên bản.

## 42. 30/12 · Nghiệm thu T13–T16

- `/admin/review` có tìm kiếm, trạng thái, phân trang, góp ý và công bố. `/admin/reports` nhóm lý do theo câu, sửa/ẩn/giữ nguyên và xem lịch sử xử lý. Tổng quan dùng số liệu thật. Xem API và hướng dẫn ở README.
- Đã sửa lỗi ở mục 41. `questionStates` riêng từng học viên, `canRetry` cho lượt làm. Chỉ báo một lần mỗi người mỗi phiên bản. Không chấm tiếp đề có câu vừa sửa/ẩn. Chọn bản mới ở kho lớp. Điểm và lời giải đã nộp giữ nguyên.
- Bản cuối đạt 41/41 Maven Java 21 H2, typecheck, build, git diff --check. Chưa có script lint frontend. Vite cảnh báo JS 839,55 kB. Docker MySQL 8.4 riêng đã thử đủ KEEP, EDIT, HIDE qua API. Trình duyệt kiểm tra lại hai lượt cùng 10/10, lời giải khác nhau, chỉ bản mới có Làm lại, nút Đã báo lỗi giữ đúng trạng thái. Đã dọn `cp-moderate30`.
- Docker chính V15 → V16, API và DB UP, frontend mới ở cổng 3000. Hai API quản trị trả 401 khi chưa đăng nhập. Không dùng tài khoản thật để thử và không tạo dữ liệu mẫu trên DB chính.
- **Anti đồng bộ Sheet** — T13/F09, T14/F10, T15/F11, T16/F21 thành Hoàn thành. Ghi nhật ký ngày 30/12 cho duyệt, góp ý, gửi lại, xử lý báo lỗi và giữ kết quả cũ. T15–T16 làm trước hạn 31/12. Đối chiếu T38 và nhật ký T42 theo mục 36–39, không cộng trùng T42. Chưa sửa Sheet, commit hay push.

## 43. 30/12 · Mốc trước khi tách kho đề

- Đã kiểm tra và commit `42df4c6`. Người dùng thay đổi T13–T16. Chủ lớp duyệt câu và xử lý báo lỗi trong lớp riêng. Admin chỉ duyệt cả đề do chủ đề cá nhân chủ động gửi lên cộng đồng. Mọi học viên đã đăng nhập được xem và làm đề sau khi công bố.
- V17 giữ nguyên lớp của tất cả câu cũ. Backend tách API duyệt theo lớp với kiểm tra OWNER, thống kê và báo lỗi admin chỉ lấy dữ liệu cộng đồng. Kiểm thử H2 41/41, MySQL 8.4 tạm khởi động thành công V17. Đang nối giao diện và thử luồng thật.

## 44. 30/12 · Kiểm tra kho lớp riêng và kho cộng đồng

- Docker riêng `cp-private30` dùng MySQL 8.4 tạm. Đã thử hai lớp, hai học viên và admin. Chủ lớp duyệt và đọc báo lỗi nội bộ. Thành viên thường không có nút duyệt. Admin không thấy nội dung lớp trong hàng chờ, thống kê duyệt, báo lỗi hay lịch sử xử lý.
- Trình duyệt đã thử xem trước, xác nhận chia sẻ cả đề 2 câu, kiểm tra kho chung trống trước duyệt, admin công bố, học viên khác xem đáp án, làm bài 10/10 và báo lỗi. Hộp chia sẻ và trang duyệt không tràn ngang tại 375, 390, 768, 1024, 1280, 1366, 1440 và 1920 px.
- API sau khi rời lớp trả 403 cho kho lớp và 404 cho đề, kết quả cũ. Lịch sử riêng không còn lượt của lớp. Vẫn xem được đề cộng đồng, làm lại và xem điểm. Đã xử lý riêng hai báo lỗi, lịch sử mỗi bên chỉ có đúng một mục.

## 45. 30/12 · Bàn giao T13–T16 sau thay đổi quyền

- Xem README phần Kho đề lớp, Chia sẻ cả đề và Duyệt. `/question-bank?tab=classes` cho thành viên, chỉ chủ lớp có Duyệt câu hỏi và Xử lý báo lỗi. API dưới `/api/v1/cohorts/{cohortId}/bank`. `/question-bank` gửi bản sao đề cá nhân sau khi xác nhận, `/question-bank?tab=community&mine=1` xem góp ý và gửi lại. Admin chỉ duyệt cả đề cộng đồng ở `/admin/review` và nhận báo lỗi cộng đồng ở `/admin/reports`. Học viên xem và làm tại `/question-bank?tab=community`.
- V17 thêm `community_quizzes`. Mỗi câu chỉ thuộc một lớp hoặc một bản gửi cộng đồng. Đề luyện có `bank_set_key` và `bank_cohort_id` trống là bản luyện cộng đồng, không được gửi lại. Không tự công khai dữ liệu lớp. MySQL riêng đã thử ẩn lần lượt 2 câu, đề công bố biến mất khi hết câu, giữ bản gốc, kho lớp và điểm cũ. Đã dọn `cp-private30`.
- Bản cuối bổ sung kiểm tra trùng câu khi gửi lại, đọc báo lỗi mới sau khi khóa câu, nhãn lọc theo loại kho và trạng thái tải/lỗi khi chia sẻ. Java 21 H2 đạt 41/41, typecheck và build đạt, Vite cảnh báo JS 851,03 kB. Không có script lint. Luồng trình duyệt ở mục 44 chạy trước các tinh chỉnh cuối.
- Docker chính áp dụng V16 → V17. Backend và MySQL UP, giao diện mới tải tại cổng 3000. Sáu API kho lớp, cộng đồng, quản trị trả 401 khi chưa đăng nhập. Không tạo dữ liệu hoặc đăng nhập tài khoản thật trên DB chính.
- **Anti đồng bộ Sheet** — Bổ sung thay đổi phạm vi T13–T16 vào nhật ký 30/12, tránh tính trùng task. Giữ duyệt và báo lỗi nội bộ cho chủ lớp, thêm chia sẻ cả đề cá nhân do admin duyệt cho học viên đăng nhập. Chưa thay đổi Sheet.

## 46. 30/12 · T12, T15, T19 mở rộng kho cá nhân

- V18 thêm môn, mã đề gốc và cờ ngừng sử dụng. POST /quizzes/manual, PUT và DELETE /quizzes/{id}. Sửa trả ID mới, giữ nguyên bản câu hỏi gắn với lượt cũ. Xóa khỏi thư viện không xóa lịch sử. Đề thủ công 1–10 câu, môn và lời giải tùy chọn.
- Bản sửa chỉ thay bản công bố khi tác giả gửi lại và admin duyệt. DELETE /community/submissions/{id} gỡ bản đã gửi riêng biệt. Kiểm thử Java 21/H2 đạt 41/41, gồm kiểm tra khác chủ, điểm và đáp án sau sửa/xóa, duyệt lại và thu hồi. Chờ giao diện và MySQL. Chỉ commit cục bộ theo yêu cầu.
- Giao diện Kho đề có tìm tên không dấu, lọc môn, tạo thủ công, sửa, xóa có xác nhận. Đề đã gửi hỗ trợ rút hoặc gỡ bản công bố. Lịch sử đề cá nhân cũ dẫn về đúng thư viện. Typecheck và build đạt, cảnh báo Vite 858,63 kB. Xem README cho quy trình.

## 47. 30/12 · Nghiệm thu kho cá nhân V18

- Backend `f393334`, giao diện `c1f37bd`. Docker riêng MySQL 8.4 thử tạo thủ công có và không chọn môn, bỏ trống lời giải, nộp bài, rút bản gửi chờ duyệt. Đã dọn `cp-edit18`.
- Trình duyệt thử tìm không dấu, lọc môn, đổi tên và nội dung, sửa phương án, đổi đáp án A sang B, thêm lời giải, thêm rồi bỏ câu, lưu và xóa. Lịch sử vẫn mở được tên gốc, câu cũ, đáp án A, điểm 10/10. Kho và hộp sửa không tràn ngang ở 375, 768, 1024, 1440 px. Luồng thay thế đề đã công bố và kiểm tra khác chủ chạy bằng MockMvc/H2.
- Docker chính nâng V17 → V18 thành công. API, MySQL UP, giao diện cổng 3000 có tạo thủ công, lọc môn và gỡ bản chia sẻ. Không thêm dữ liệu thử trên máy chính. Không push.
