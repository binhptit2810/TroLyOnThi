# AGENTS.md — Quy tắc dùng chung cho Antigravity & OpenAI Codex

Tệp này là **nguồn quy tắc duy nhất (Single Source of Truth)** cho mọi AI Coding Agent (**Antigravity** và **OpenAI Codex**) làm việc trên dự án **TroLyOnThi (CohortPrep)**. Không tạo tệp quy tắc trùng lặp khác (`GEMINI.md`, bộ rule riêng lẻ...).

---

## 1. Mục tiêu và phạm vi dự án

- **Sản phẩm:** **TroLyOnThi (CohortPrep)** — nền tảng web ôn thi theo lớp học phần dành cho sinh viên (tiếng Việt).
- **Lộ trình chức năng:** Tài khoản & xác thực (`F01`, `F02`, `F18`) → Môn học, chương & bài giảng (`F03`, `F20`) → Lớp học phần (`F19`) & Quản trị người dùng (`F17`) → Sinh & duyệt câu hỏi AI (`F04`, `F05`) → Kho đề lớp, đóng góp, duyệt & báo lỗi (`F09–F11`, `F21`) → Làm bài, thi thử & kết quả (`F06`, `F07`, `F23`) → Sổ câu sai, ôn tập chung & tiến độ (`F08`, `F12–F16`, `F22`, `F24`, `F25`).
- **Tài liệu theo dõi chi tiết:** Xem `README.md`, `HANDOFF.md` và Google Sheet quản lý tiến độ (đường dẫn ở Mục 12).

## 2. Kiến trúc và công nghệ hiện tại

Tham chiếu chi tiết phiên bản và cấu trúc thư mục tại `README.md` và `compose.yaml`. Tóm tắt cốt lõi:

- **Backend (`backend/`):** Java 21, Spring Boot `3.5.16`, Maven Wrapper (`mvnw.cmd`), Spring Web, Spring Security (session cookie `HttpOnly` + CSRF), Spring Data JPA, Bean Validation, Spring Security OAuth2 JOSE (`NimbusJwtDecoder`).
  - Tổ chức theo feature: `account`, `admin`, `auth` (gồm `auth/oauth`), `cohorts`, `common`, `courses`, `users`.
- **Database:** MySQL `8.4` LTS (`utf8mb4_unicode_ci`, named volume `mysql_data`), Flyway (`V1` → `V5`), Hibernate `ddl-auto=validate`. Test chạy bằng H2 chế độ tương thích MySQL + Flyway.
- **Frontend (`frontend/`):** React `19.3`, TypeScript `5.9` (`strict: true`), Vite `6.4`, React Router `7`, Lucide React, Vanilla CSS (`frontend/src/styles/global.css`), React Bits (`@react-bits/*-TS-CSS` khai báo tại `frontend/components.json`, alias `@/*` → `./src/*`).
  - Tổ chức theo feature: `features/account`, `features/admin`, `features/auth`, `features/cohorts`, `features/courses`, `features/overview`, dùng chung `shared/`.
- **Runtime cục bộ:** Docker Compose (`mysql`, `backend`, `frontend` Nginx cổng `3000` chuyển tiếp `/api` tới `backend:8080`).

## 3. Quy tắc nghiệp vụ bắt buộc

1. **Một người dùng = một tài khoản, nhiều phương thức xác thực (`LOCAL`, `GOOGLE`):**
   - Tách danh tính đăng nhập trong bảng `auth_providers` (`UNIQUE (user_id, provider)` và `UNIQUE (provider, provider_user_id)`).
   - Nhận diện người dùng Google bằng `sub`, **không** phụ thuộc hoàn toàn vào email và **không** tự ghi đè `users.email` chính khi Google đổi email.
   - **Không bao giờ** tự động liên kết tài khoản chỉ vì trùng email; bắt buộc xác minh quyền sở hữu qua `account_link_challenges` dùng 1 lần.
   - Không cho phép hủy phương thức đăng nhập cuối cùng; các thao tác liên kết/hủy liên kết/đặt mật khẩu phải xác thực lại (mật khẩu hiện tại hoặc OTP `SET_PASSWORD`).
2. **Đăng ký LOCAL chờ xác thực OTP (`pending_registrations`):**
   - Khi `APP_EMAIL_VERIFICATION_REQUIRED=true`, đăng ký chỉ lưu tạm vào `pending_registrations` và gửi OTP qua Brevo — **không** tạo bản ghi trong `users` cho đến khi OTP được xác thực thành công.
   - Nếu chủ email thật đăng nhập Google khi đang có `pending_registrations`, xóa bản ghi chờ đó để chặn Account Pre-hijacking.
3. **Phân quyền & cách ly cổng quản trị (`ADMIN` vs `STUDENT`):**
   - Đăng ký tự gán `STUDENT`; mọi trường `role` từ client đều bị bỏ qua.
   - Cổng đăng nhập quản trị tách riêng tại `/admin` (`POST /api/v1/auth/admin/login`). Đăng nhập tài khoản `ADMIN` ở `/login` hoặc `STUDENT` ở `/admin` đều trả lỗi chung `401 INVALID_CREDENTIALS`.
   - Tài khoản `ADMIN` bị chặn đăng nhập/liên kết qua Google OAuth (`403 OAUTH_ROLE_NOT_ALLOWED`).
   - Tài khoản bị khóa (`DISABLED`) bị từ chối trên **mọi** phương thức đăng nhập.
4. **Quyền sở hữu dữ liệu:** Mọi thao tác đọc/sửa/xóa môn học, chương, lớp học phần đều phải kiểm tra quyền sở hữu/thành viên ở tầng Service.

## 4. Quy tắc lập trình

- **Backend:** Giữ business logic trong Service, Controller mỏng, luôn dùng DTO cho input/output, chuẩn hóa định dạng lỗi qua `common/GlobalExceptionHandler`, dùng `BIGINT AUTO_INCREMENT` / `Long` cho ID và `utf8mb4` cho tiếng Việt.
- **Database:** Mọi thay đổi schema **bắt buộc** đi qua Flyway migration mới (`V6__...`, không sửa migration đã chạy `V1–V5`) và phải vượt qua `ddl-auto=validate` trên cả H2 test lẫn MySQL 8.4.
- **Frontend:** TypeScript `strict: true` (không `any` bừa bãi, không unused locals/params); gọi API qua `frontend/src/shared/api/httpClient.ts` (tự động gắn CSRF); tái sử dụng component/helper thay vì nhân bản code; luôn hiển thị rõ trạng thái đang tải, danh sách trống và lỗi bằng tiếng Việt.
- **Không cài thêm dependency** (đặc biệt không cài Tailwind CSS hay viết lại module Auth) khi chưa có yêu cầu rõ ràng của người dùng.

## 5. Design System

- **Ngôn ngữ giao diện:** 100% tiếng Việt, ngắn gọn, thân thiện, không lộ lỗi kỹ thuật hay stack trace ra UI.
- **Tham chiếu chuẩn:** Google Stitch project **"Trợ lý ôn thi AI"**; màu nền xám nhạt, thẻ trắng, nút chính xanh dương (`#2563eb` / `#3684f6`), CSS tập trung tại `frontend/src/styles/global.css`.
- **Màn hình xác thực (`AuthLayout`):** Split-screen gọn trọn trong `100dvh` (không tràn dọc trên màn `1366×700`), tích hợp React Bits biến thể **`-TS-CSS`** (`Aurora`, `BlurText`, `AnimatedContent`, `GlareHover`, `ClickSpark`). Khi thêm component từ `@react-bits`, luôn ưu tiên biến thể `-TS-CSS`.
- **Tính năng giai đoạn sau:** Nếu màn hình chưa triển khai backend, dùng `ComingSoonPage` thay vì dữ liệu giả mạo gây hiểu nhầm.

## 6. Quy tắc bảo mật

- Xác thực Google ID Token hoàn toàn ở Backend bằng `NimbusJwtDecoder` + Google JWKS (`RS256`), kiểm tra đủ `iss`, `aud`/`azp`, `exp`, `sub`, `nonce`, `email_verified`.
- OAuth Authorization Code flow bắt buộc dùng **PKCE (`S256`) + `state` hash 1 lần + `nonce` + cookie `HttpOnly` (`COHORTPREP_OAUTH_STATE`)**; chặn Open Redirect bằng whitelist đường dẫn nội bộ.
- Phiên đăng nhập dùng cookie `HttpOnly` `COHORTPREP_SESSION` của hệ thống qua `AuthSessionService` (`changeSessionId()` + xoay vòng CSRF `XSRF-TOKEN`); không dùng Google Access Token thay phiên hệ thống.
- Giữ `AuthRateLimiter` trên các endpoint xác thực nhạy cảm; **tuyệt đối không** log mật khẩu, OTP thật (trừ chế độ dev không bật Brevo), token hay Client Secret.
- **Tuyệt đối không** lưu mật khẩu thật, API key, Client Secret, `.env` vào code, tài liệu (`AGENTS.md`, `HANDOFF.md`, `README.md`) hoặc Git.

## 7. Quy trình tiếp nhận công việc (Bắt buộc cho cả Antigravity & Codex)

Khi bắt đầu phiên làm việc mới hoặc tiếp nhận bàn giao từ AI kia, thực hiện đúng thứ tự:

1. Đọc `AGENTS.md` (tệp này).
2. Đọc `HANDOFF.md` để nắm trạng thái mới nhất, checkpoint và bước kế tiếp.
3. Đọc specification / implementation plan / file mã nguồn liên quan **đúng phạm vi task hiện tại**.
4. Chạy `git status --short` và `git diff` (nếu có thay đổi chưa commit) để nắm trạng thái thực tế.
5. Đối chiếu `HANDOFF.md` với source code thực tế (code là nguồn sự thật cuối cùng nếu có sai lệch).
6. Tiếp tục từ checkpoint gần nhất.
7. **Không làm lại** các phần đã hoàn thành trừ khi phát hiện lỗi thực tế hoặc người dùng yêu cầu.
8. Kiểm thử đầy đủ và cập nhật `HANDOFF.md` ngay sau mỗi task nhỏ hoặc checkpoint quan trọng.

## 8. Quy trình phát triển tính năng & kiểm thử

1. Kiểm tra file liên quan trước khi sửa; lập kế hoạch ngắn gọn nếu task đụng từ 3 file trở lên hoặc có migration DB.
2. Triển khai theo đúng thứ tự: Migration Flyway (nếu cần) → Backend (Entity/Repo/Service/Controller/DTO) → Frontend (types/api/components/pages) → Test.
3. **Lệnh kiểm thử chuẩn trên Windows PowerShell:**
   - Backend: `Set-Location backend; .\mvnw.cmd clean test -B`
   - Frontend: `Set-Location frontend; npm run typecheck; npm run build`
   - Full stack (khi Docker Desktop đang chạy): `docker compose up -d --build` (tuyệt đối không chạy `docker compose down -v` làm mất volume `mysql_data`).
4. Chỉ đánh dấu xong khi test, typecheck và build thực sự chạy PASS; nếu thiếu môi trường/credential (ví dụ Docker tắt), báo rõ blocker, không giả lập kết quả PASS.
5. Cập nhật `HANDOFF.md` sau mỗi checkpoint hoàn tất.

## 9. Quy trình Git

- **Không tự ý** `git commit`, `git push`, `git reset --hard` hay deploy khi người dùng chưa yêu cầu.
- Trước khi commit theo yêu cầu: luôn chạy `git status --short`, đảm bảo `.env` không bị stage và quét diff không chứa secret (`GOCSPX-`, `xkeysib-`, `xsmtpsib-`, mật khẩu thật).
- Ghi commit message tiếng Việt UTF-8 (`git -c i18n.commitEncoding=UTF-8 commit ...`) nêu rõ ngày và mã task (ví dụ: `17/12/2026 - Hoàn thành T07 (F03): ...`).

## 10. Nguyên tắc tiết kiệm token

- Chỉ đọc các tệp liên quan trực tiếp đến nhiệm vụ hiện tại; **không quét lại toàn bộ repository** mỗi phiên.
- **Không đọc** `node_modules/`, `backend/target/`, `frontend/dist/`, `.git/`, `package-lock.json` hay file sinh tự động nếu không thực sự cần gỡ lỗi.
- Giữ `HANDOFF.md` ngắn gọn, súc tích theo bullet để AI tiếp theo đọc trong 1 lượt.

## 11. Nguyên tắc bảo vệ dự án

- Không tự ý refactor toàn dự án, đổi kiến trúc, đổi DB schema/API/UI ngoài phạm vi yêu cầu.
- Không ghi đè thay đổi chưa commit của người dùng hoặc AI khác khi chưa kiểm tra `git diff`.
- Không tạo tài khoản rác hay để sót dữ liệu test trong MySQL thật (`mysql_data`).

## 12. Tài liệu & đường dẫn tham chiếu

| Tài liệu / Thư mục | Đường dẫn | Mục đích |
|---|---|---|
| Quy tắc dùng chung (AI) | `AGENTS.md` | Ngữ cảnh, quy tắc & quy trình chung cho Antigravity & Codex |
| Bàn giao & checkpoint | `HANDOFF.md` | Trạng thái hiện tại, việc đã/chưa xong, bước tiếp theo |
| Tổng quan & hướng dẫn chạy | `README.md` | Phiên bản stack, lệnh Windows Docker Compose, API nền |
| Biến môi trường mẫu | `.env.example` | Danh sách biến môi trường (không chứa secret thật) |
| Cấu hình Docker | `compose.yaml` | Dịch vụ `mysql:8.4`, `backend`, `frontend` + `mysql_data` |
| Cấu hình React Bits | `frontend/components.json` | Registry `@react-bits` & alias `@/*` |
| Database Migrations | `backend/src/main/resources/db/migration/` | Lược đồ chính thức (`V1` → `V5`) |
| Bảng tiến độ dự án | Google Sheet ID `1TT9LfiCjl84Y1X7ChczwClmUBtPZI0DlMf6r-pjXS_A` | Backlog `F01–F25`, task `T01–T30`, kế hoạch tuần, nhật ký, rủi ro |
