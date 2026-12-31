# TroLyOnThi (CohortPrep)

Bản nền chạy được cho **TroLyOnThi**, nền tảng ôn thi theo lớp học phần dành cho sinh viên.

## 1. Kiến trúc và phiên bản công cụ / thư viện

| Thành phần | Công cụ / Thư viện | Phiên bản |
|---|---|---|
| **Frontend** | Node.js (build Docker) | `22` (`node:22-alpine`) |
| | React & React DOM | `19.3.1` |
| | React Router DOM | `7.18.7` |
| | TypeScript | `5.9.3` |
| | Vite & `@vitejs/plugin-react` | `6.4.6` / `4.7.0` |
| | Lucide React | `1.89.0` |
| | Reverse proxy & static server | Nginx `1.27-alpine` |
| **Backend** | Java | `21` (`eclipse-temurin:21-jdk-jammy` / `21-jre-jammy`) |
| | Spring Boot | `3.5.16` |
| | Spring Framework / Spring Security | `6.2.19` / `6.5.11` |
| | Hibernate ORM (`ddl-auto=validate`) | `6.6.53.Final` |
| | Flyway (`flyway-core` + `flyway-mysql`) | `11.7.2` |
| | MySQL Connector/J | `9.7.0` |
| | Maven Wrapper & Apache Maven | `3.3.2` / `3.9.9` |
| **Database** | MySQL LTS | `mysql:8.4` (`utf8mb4_unicode_ci`) |

## 2. Cấu trúc thư mục

```text
.
├── backend/                     # Spring Boot 3.5 (Java 21, Maven Wrapper)
│   ├── Dockerfile
│   ├── mvnw / mvnw.cmd
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/cohortprep/trolyonthi/
│       │   │   ├── admin/       # API & service tổng quan quản trị và quản lý người dùng
│       │   │   ├── auth/        # Spring Security, session cookie, CSRF, đăng ký/đăng nhập, admin bootstrap
│       │   │   ├── cohorts/     # Lớp học phần, mã tham gia, thành viên lớp học phần
│       │   │   ├── common/      # Health endpoint, DTO lỗi chuẩn, exception handler
│       │   │   ├── courses/     # Môn học và chương cá nhân (CRUD đầy đủ + kiểm tra quyền sở hữu)
│       │   │   └── users/       # Thực thể User, chuẩn hóa email, trạng thái tài khoản, hồ sơ người dùng
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/
│       │           ├── V1__init_schema.sql
│       │           └── V2__create_cohorts.sql
│       └── test/                # Kiểm thử tích hợp (H2 chế độ MySQL + Flyway + ddl-auto=validate)
├── frontend/                    # React + TypeScript + Vite + React Router
│   ├── Dockerfile
│   ├── nginx.conf               # Phục vụ SPA fallback & chuyển tiếp /api tới backend
│   └── src/
│       ├── features/
│       │   ├── admin/           # Đăng nhập quản trị (/admin), tổng quan & quản lý người dùng (/admin/users)
│       │   ├── auth/            # Màn đăng nhập, đăng ký sinh viên, AuthContext, RouteGuards
│       │   ├── cohorts/         # Màn Lớp học phần & Ôn tập chung (/study-together)
│       │   ├── courses/         # Màn danh sách môn & chi tiết môn/chương (tạo, sửa, xóa)
│       │   └── overview/        # Màn Tổng quan sinh viên (/overview)
│       ├── shared/              # HTTP client (tự đính kèm CSRF), bố cục Stitch (Student/Admin), trạng thái tải/trống/lỗi
│       └── styles/              # Hệ giao diện lấy mẫu từ Google Stitch (project "Trợ lý ôn thi AI")
├── compose.yaml                 # Docker Compose: mysql (8.4), backend, frontend + volume mysql_data
├── .env.example                 # Biến môi trường mẫu
└── README.md
```

## 3. Hướng dẫn chạy trên Windows (Docker Compose)

### Bước 1: Tạo tệp `.env` từ tệp mẫu

Mở **Windows PowerShell** tại thư mục gốc dự án và chạy:

```powershell
Copy-Item .env.example .env
```

Có thể chỉnh lại mật khẩu trong `.env` nếu cần. Tệp `.env` đã được khai báo trong `.gitignore` nên không bị đưa lên Git.

### Bước 2: Khởi động toàn bộ hệ thống

Đảm bảo **Docker Desktop** đang chạy, sau đó chạy:

```powershell
docker compose up --build
```

Hoặc chạy nền:

```powershell
docker compose up --build -d
```

Luồng khởi động tự động:
1. Container `mysql` (`mysql:8.4`) khởi tạo database `cohortprep`, tài khoản ứng dụng riêng và gắn named volume `mysql_data` vào `/var/lib/mysql`.
2. Health check xác nhận tài khoản ứng dụng kết nối được tới MySQL trước khi `backend` khởi động.
3. `backend` chạy migration Flyway từ `V1` đến `V22`, kiểm tra schema bằng Hibernate `ddl-auto=validate` và khởi tạo tài khoản quản trị mẫu nếu bật cấu hình tương ứng.
4. `frontend` (Nginx) phục vụ giao diện React và chuyển tiếp `/api/*` sang `backend:8080`.

### Bước 3: Mở giao diện và kiểm tra

- **Giao diện người dùng:** `http://localhost:3000` (hoặc cổng `FRONTEND_PORT` cấu hình trong `.env`)
- **Kiểm tra backend qua Nginx proxy:** `http://localhost:3000/api/v1/health`
- **Tài khoản quản trị mặc định (nếu giữ nguyên `.env.example`):**
  - Email: `admin@cohortprep.local`
  - Mật khẩu: `AdminDevPassword123!`

### Dừng và dựng lại container (giữ nguyên dữ liệu MySQL)

```powershell
docker compose down
docker compose up -d
```

> Lưu ý: Không dùng cờ `-v` (`docker compose down -v`) nếu muốn giữ lại volume `mysql_data`.

### 3.1. Lưu ảnh bài giảng riêng tư trên Cloudinary (T08.1)

Ảnh tải lên và ảnh nhập từ URL đi qua backend. Khi Cloudinary được bật, backend ký yêu cầu tải ảnh với loại [authenticated](https://cloudinary.com/documentation/control_access_to_media), kiểm tra dữ liệu tải lại rồi lưu `public_id` vào `lecture_images.object_key`. URL trong bài giảng vẫn là đường dẫn tương đối của ứng dụng. Backend kiểm tra quyền trước khi đọc ảnh. Không đưa URL có chữ ký hoặc khóa vào trình duyệt.

1. Vào [Cloudinary Console](https://console.cloudinary.com/), chọn môi trường sản phẩm. Mở **Settings → API Keys** để lấy Cloud name, API Key và API Secret. Tạo cặp khóa nếu cần. Không cần tạo unsigned upload preset.
2. Điền vào `.env` ở thư mục gốc máy chạy Docker. Không đưa khóa vào Git, log, Sheet, chat hoặc biến `VITE_*`.

   | Biến | Giá trị |
   |---|---|
   | `APP_CLOUDINARY_CLOUD_NAME` | Cloud name của môi trường sản phẩm |
   | `APP_CLOUDINARY_API_KEY` | API Key |
   | `APP_CLOUDINARY_API_SECRET` | API Secret tương ứng |
   | `APP_CLOUDINARY_ENABLED` | Đặt `true` khi cấu hình đủ. Mặc định `false` dùng MySQL |
   | `APP_CLOUDINARY_MIGRATE_EXISTING` | Giữ `false` khi kiểm tra kết nối |

3. Chạy `docker compose up -d --build --wait backend`. Khi chỉ đổi biến môi trường, chạy `docker compose up -d --wait backend`. Nếu Nginx còn giữ IP cũ của backend, chạy `docker compose restart frontend`.
4. Đăng nhập, tải một ảnh nhỏ, lưu bài và mở lại khi tắt cache. Tìm public ID bắt đầu bằng `lectures/` trong Media Library. Kiểm tra `object_key` có giá trị và `image_data` là NULL. Nếu Cloudinary lỗi, ứng dụng báo lỗi lưu ảnh và không tự ghi ảnh mới vào database.
5. Chuyển ảnh cũ là tùy chọn. Sao lưu MySQL trước. Khi ảnh mới đã hoạt động, bật `APP_CLOUDINARY_MIGRATE_EXISTING=true` rồi cập nhật container. Sau 60 giây, tác vụ xử lý tối đa 20 ảnh mỗi đợt, cách nhau 5 phút. Chỉ bỏ BLOB khi đọc lại khớp từng byte. Theo dõi bằng `SELECT COUNT(*) FROM lecture_images WHERE object_key IS NULL;`. Khi hoàn tất, tắt riêng cờ chuyển ảnh, giữ Cloudinary bật.

**VPS và tên miền** — Dùng HTTPS, chuyển tiếp cả trang web và `/api/` về cùng tên miền. Đặt giới hạn request proxy ngoài tối thiểu 12 MiB. Backend cần đồng hồ đồng bộ và truy cập HTTPS đến `api.cloudinary.com` và `res.cloudinary.com` (môi trường Cloudinary mặc định). Dùng đúng Cloud name khi chuyển máy. Tắt Cloudinary sẽ khiến ảnh đã chuyển không đọc được cho tới khi bật lại. Sao lưu cả dữ liệu và ảnh. Không chạy hai bản sao database độc lập cùng dọn một kho ảnh.

**Dọn ảnh** — Tác vụ 03:15 giờ Việt Nam dọn ảnh bỏ dở sau ít nhất 7 ngày. Mỗi giờ kiểm tra tối đa 100 đối tượng đã đăng ký từ hơn 24 giờ trước và không còn được tham chiếu bởi bản ghi ảnh, kể cả sau khi xóa chương hoặc môn. Xóa thất bại sẽ thử lại. Việc tải lại để kiểm tra ảnh sử dụng băng thông. Theo dõi [hạn mức Cloudinary](https://cloudinary.com/documentation/billing_and_plans).

### 3.2. Tạo đề AI và lưu đề cá nhân (T11, T12)

1. Tạo khóa tại [Google AI Studio](https://aistudio.google.com/apikey), [Groq Console](https://console.groq.com/keys) hoặc [xAI Console](https://console.x.ai/). Kiểm tra gói và hạn mức của dự án trước khi dùng. Chỉ cần một nhà cung cấp.
2. Đặt khóa Gemini vào `GEMINI_API_KEY`, Groq vào `GROQ_API_KEY` hoặc Grok vào `XAI_API_KEY` trong `.env` ở thư mục gốc. Để trống khóa của nhà cung cấp chưa dùng. Không thêm khóa vào frontend hoặc Git.
3. Chạy `docker compose up -d --build`. Khi chỉ thay khóa trên bản đã build, chạy `docker compose up -d --no-deps --force-recreate backend`. Mở [Tạo đề AI](http://localhost:3000/create-quiz) bằng tài khoản sinh viên.
4. Lưu bài giảng, chọn bài, mô hình, đoạn nguồn và 5 hoặc 10 câu. Mở phần xem trước để kiểm tra văn bản sẽ gửi. Loại bỏ dữ liệu cá nhân, bí mật và tài liệu không được phép chia sẻ. [Điều khoản Gemini](https://ai.google.dev/gemini-api/terms) cho phép dùng dữ liệu dịch vụ miễn phí để cải thiện sản phẩm trong các trường hợp áp dụng.
5. [Grok 4.7 của xAI](https://docs.x.ai/developers/models) dùng API tính phí. Chỉ bật khi chủ dự án đồng ý trả phí cho các lượt tạo đề của sinh viên. Grok và Groq dùng khóa riêng. Backend không tự động chọn Grok thay cho mô hình khác.
6. Kiểm tra trích dẫn, phương án đúng và lời giải. Có thể sửa từng câu, bỏ câu hoặc tạo lại. Lưu từ 1 đến 10 câu vào Đề cá nhân. Bản nháp nằm trong bộ nhớ trình duyệt cho đến khi lưu. Các đề đã lưu giữ trích dẫn khi bài gốc bị xóa.

Ứng dụng chỉ gửi đoạn văn bản đã chọn tới một nhà cung cấp, không gửi tệp ảnh hay chuyển nhà cung cấp tự động. Giới hạn nội bộ mỗi đoạn 24.000 ký tự cho Gemini 3.1 Flash-Lite hoặc Grok 4.7, 5.000 cho GPT-OSS 120B qua Groq. Backend giới hạn 5 lượt/người/phút, 1 lượt đồng thời mỗi người, 4 lượt đồng thời trên mỗi tiến trình, timeout 50 giây. Có thể thử lại thủ công khi gặp lỗi. Hạn mức thực tế của nhà cung cấp có thể thấp hơn.

Chat và tạo đề dùng chung `APP_AI_DAILY_LIMIT` (mặc định 50, đặt 0 để ngừng gọi nhà cung cấp). Mỗi lần chuyển yêu cầu cho nhà cung cấp tính một lượt, kể cả khi quá hạn hoặc lỗi. Tra cứu nội bộ miễn lượt. API `GET /api/v1/quizzes/quota` trả về hạn mức và số còn lại cho tài khoản hiện tại. Ngày mới bắt đầu lúc 0 giờ Việt Nam. Số lượt được lưu trong MySQL.

### 3.3. Bảo vệ tài khoản và đăng nhập quản trị

- Khi triển khai, **đặt `SPRING_PROFILES_ACTIVE=prod`** (hoặc `production`). Compose mặc định dùng dev. Production sẽ dừng khởi động nếu thiếu `APP_EMAIL_VERIFICATION_REQUIRED=true`, Brevo đã bật với khóa và địa chỉ gửi, hoặc `APP_ADMIN_TOTP_KEY`. Dùng HTTPS, bật `APP_COOKIE_SECURE=true` và đặt origin đúng tên miền. Không dùng tài khoản quản trị mẫu trên máy chủ công khai.
- **Thêm Passkey** sau khi đã thiết lập 2FA. Vào [Tổng quan quản trị](http://localhost:3000/admin), chọn **Thêm Passkey**, chọn điện thoại hoặc máy tính bảng trong cửa sổ trình duyệt. Dùng camera điện thoại quét QR rồi mở khóa thiết bị. Quay lại trang và xác nhận bằng mã Authenticator mới hoặc một mã dự phòng. Mỗi Admin có tối đa 5 khóa. Khi đổi điện thoại, gỡ khóa cũ tại đây rồi xóa bản lưu trên thiết bị. Đặt lại TOTP ở cơ sở dữ liệu cũng thu hồi Passkey liên kết.
- Lần sau nhập email, mật khẩu rồi chọn **Đăng nhập bằng Passkey** hoặc nhập mã như cũ. Trình duyệt quyết định cách hiển thị QR, có thể cần chọn **Dùng thiết bị khác**. Bật Bluetooth ở cả hai thiết bị và đặt gần nhau. QR đăng nhập khác QR thêm tài khoản Authenticator. Yêu cầu WebAuthn hết hạn sau 3 phút.
- V24 lưu khóa công khai và thông tin nhận dạng Passkey, không lưu khóa riêng hay sinh trắc học. Thư viện Yubico kiểm tra chữ ký, tên miền, nguồn trang và xác minh người dùng. Dùng trình duyệt hiện đại hỗ trợ WebAuthn JSON. Cấu hình `APP_FRONTEND_BASE_URL` đúng địa chỉ người dùng mở, gồm giao thức và cổng, ví dụ `http://localhost:3000` khi phát triển hoặc `https://onthi.example.com` khi triển khai. Không dùng địa chỉ IP mạng LAN qua HTTP. Khi chuyển từ localhost sang tên miền khác, dùng mã Authenticator để vào và đăng ký Passkey mới.
- Dùng khóa TOTP ngẫu nhiên riêng (ít nhất 32 ký tự, nên tạo bằng trình quản lý bí mật từ 32 byte ngẫu nhiên). Giữ khóa ổn định và sao lưu tách khỏi MySQL. Dev tự tạo khóa trong volume `admin_keys` khi để trống. Nếu chuyển DB sang máy khác, cần giữ nguyên khóa để giải mã các thiết lập hiện có. Không ghi khóa hoặc mã xác thực vào Git.
- Trước khi mở truy cập quản trị, vào `/admin/login`, xác thực mật khẩu, quét mã QR hoặc nhập khóa thủ công trong ứng dụng xác thực theo thời gian và lưu riêng 8 mã dự phòng. Xác nhận bằng mã 6 số trong vòng 5 phút. QR được tạo trực tiếp trong trình duyệt từ cùng khóa nhập tay. Không chia sẻ ảnh màn hình thiết lập. Các lần sau dùng mã hiện tại hoặc một mã dự phòng chưa dùng. Nếu mất cả ứng dụng và mã dự phòng, giao diện chưa có luồng khôi phục tự phục vụ.
- Nhật ký trong Tổng quan quản trị hiển thị người thực hiện, thao tác, ID đối tượng và thời điểm. Bản ghi thuộc cùng giao dịch với thao tác. Không đưa dữ liệu duyệt nội bộ lớp vào nhật ký Admin.
- Đổi mật khẩu giữ phiên đang đổi. Đặt lại qua quên mật khẩu thu hồi tất cả phiên. Khóa tài khoản thu hồi ngay và mở khóa không phục hồi phiên cũ.
- Trong mỗi phút, gửi OTP tối đa 3 lần mỗi email và 20 lần mỗi IP. Nhập tối đa 6 lần mỗi email và 30 lần mỗi IP. Bộ đếm này nằm trên từng tiến trình, dùng chung giữa các luồng OTP email. Giới hạn số lần thử trên từng mã và thời gian chờ gửi lại vẫn áp dụng.
- Backend chạy trực tiếp bỏ qua tiêu đề chuyển tiếp theo mặc định. Docker chỉ công khai Nginx. Nginx ghi đè địa chỉ chuyển tiếp bằng IP kết nối. Nếu triển khai sau proxy/CDN, chỉ cấu hình lấy IP thật từ proxy đáng tin cậy để tránh gộp nhiều người vào một IP.

### 3.4. Phạm vi kiểm tra phân quyền API

`TroLyOnThiIntegrationTests.everyProtectedRouteRejectsAnonymousRequests` lấy các route trực tiếp từ Spring MVC và gửi yêu cầu không đăng nhập kèm CSRF hợp lệ, trừ các route công khai đã liệt kê. Kiểm tra quyền giữa hai tài khoản dùng các tình huống riêng với dữ liệu H2. Hai loại kiểm tra này bổ sung cho nhau.

| Nhóm API | Điều kiện kiểm tra trong mã |
|---|---|
| Auth, OAuth, tài khoản | Phiên gắn với UserPrincipal, kiểm tra phiên bản và trạng thái. Liên kết dùng mã thử thách ánh xạ tới tài khoản phía máy chủ, xác thực lại trước khi thay đổi. |
| Môn, buổi, bài, tài liệu, ảnh | CourseService kiểm tra chủ môn. Buổi và bài phải thuộc môn, ảnh phải thuộc bài. TrashService kiểm tra người sở hữu khi khôi phục. |
| Lớp và kho lớp | CohortService kiểm tra thành viên và chủ lớp. CohortBankService kiểm tra cả lớp, người gửi và bộ đề. BankModerationService yêu cầu chủ lớp cho các route duyệt nội bộ. |
| Đề cá nhân, bản nháp và lịch sử | QuizRepository, AttemptRepository giới hạn theo tài khoản và tư cách thành viên nếu là đề lớp. Bản cũ không cho sửa qua đường dẫn đề đang hoạt động. |
| Kho cộng đồng | Đề công bố được xem và làm bởi học viên. Người gửi mới sửa hoặc gỡ bản gửi của mình. Duyệt và xử lý báo lỗi cộng đồng yêu cầu Admin. |
| Trợ lý, hạn mức, chuỗi | PetService, QuizService và StudyStreakController lấy tài khoản từ phiên. Kiểm tra quyền đối với môn hoặc bài trước khi lấy ngữ cảnh. |
| Quản trị | SecurityConfig giới hạn /api/v1/admin/** theo vai trò. Nhật ký chỉ trả ID, loại thao tác và thời gian. |

## 4. Lệnh phát triển và kiểm thử cục bộ (Windows PowerShell)

### Kiểm thử backend (Maven Wrapper)

```powershell
Set-Location .\backend
.\mvnw.cmd test
```

### Build frontend (npm + Vite)

```powershell
Set-Location .\frontend
npm install
npm run build
```

## 5. Danh sách API bản đầu (`/api/v1`)

- **Kiểm tra dịch vụ:**
  - `GET /api/v1/health`
- **Xác thực (`/api/v1/auth`):**
  - `GET /api/v1/auth/csrf` — cấp cookie `XSRF-TOKEN` và trả mã CSRF
  - `POST /api/v1/auth/register` — đăng ký tài khoản sinh viên (`STUDENT`), chuẩn hóa email
  - `POST /api/v1/auth/login` — đăng nhập bằng session cookie `HttpOnly` (`COHORTPREP_SESSION`)
  - `POST /api/v1/auth/logout` — đăng xuất và hủy phiên
  - `GET /api/v1/auth/me` — trả hồ sơ phiên hiện tại (không lộ `passwordHash`)
- **Môn học (`/api/v1/courses`):**
  - `GET /api/v1/courses` — danh sách môn của người học hiện tại
  - `POST /api/v1/courses` — tạo môn mới
  - `GET /api/v1/courses/{courseId}` — chi tiết môn kèm danh sách chương theo thứ tự
  - `PATCH /api/v1/courses/{courseId}` — đổi tên môn
  - `DELETE /api/v1/courses/{courseId}` — chuyển môn và các buổi, bài đang hoạt động vào thùng rác
  - `GET /api/v1/courses/trash` — các mục của tài khoản còn trong hạn 30 ngày. AI không thể dùng nội dung đã xóa làm nguồn. Tác vụ hàng giờ xóa hẳn mục hết hạn.
  - `POST /api/v1/courses/trash/{kind}/{id}/restore` — khôi phục COURSE, SESSION hoặc CHAPTER cùng nội dung đã xóa trong lần đó. Khôi phục mục cha trước nếu mục con bị xóa riêng.
- **Chương học (`/api/v1/courses/{courseId}/chapters`):**
  - `GET /api/v1/courses/{courseId}/chapters` — danh sách chương trong môn
  - `POST /api/v1/courses/{courseId}/chapters` — thêm chương mới (tự nối tiếp vị trí hoặc chỉ định duy nhất trong môn)
  - `PATCH /api/v1/courses/{courseId}/chapters/{chapterId}` — đổi tên chương
  - `DELETE /api/v1/courses/{courseId}/chapters/{chapterId}` — chuyển bài vào thùng rác
  - `PUT /api/v1/courses/{courseId}/chapters/{chapterId}/lecture` — gửi lectureContent và version vừa đọc. Trình soạn thảo tự lưu vào bài sau 900 ms ngừng nhập với autoSave bật, không tính chuỗi. Khi nhận 409, sao chép phần đang soạn rồi tải lại để đối chiếu.
- **Lớp học phần (`/api/v1/cohorts`):**
  - `GET /api/v1/cohorts` — danh sách lớp học phần mà sinh viên đã tạo hoặc tham gia
  - `POST /api/v1/cohorts` — tạo lớp học phần mới và tự sinh mã tham gia 6 ký tự
  - `POST /api/v1/cohorts/join` — tham gia lớp học phần bằng mã tham gia
  - `DELETE /api/v1/cohorts/{cohortId}/leave` — rời lớp học phần (dành cho thành viên)
  - `DELETE /api/v1/cohorts/{cohortId}` — giải tán lớp học phần (chỉ trưởng lớp)
- **Quản trị (`/api/v1/admin`, yêu cầu vai trò `ADMIN`):**
  - `GET /api/v1/admin/overview` — thống kê số tài khoản người học, môn học, chương và lớp học phần
  - `GET /api/v1/admin/users` — danh sách tài khoản có tìm kiếm và lọc theo vai trò/trạng thái
  - `PATCH /api/v1/admin/users/{userId}/status` — khóa (`DISABLED`) hoặc mở khóa (`ACTIVE`) tài khoản người dùng

### Cấu trúc môn học từ V9

Trong **Môn học**, chọn **Thêm môn học → Thêm buổi học → Thêm bài học**. Mỗi buổi có nhiều bài. Chọn bút chì trên bài để đổi tên hoặc chuyển sang buổi khác cùng môn. Nếu cần giữ bài, hãy chuyển bài trước khi xóa buổi.

| API tương đối với `/api/v1/courses` | Nội dung |
|---|---|
| `GET /{courseId}` | Trả về `sessions` và `chapters` (bài học) liên kết bằng `sessionId`. |
| `POST /{courseId}/sessions` | Tạo buổi với trường `name`. |
| `PATCH` hoặc `DELETE /{courseId}/sessions/{sessionId}` | Đổi tên hoặc xóa buổi cùng các bài trực thuộc. |
| `POST /{courseId}/chapters` | Tạo bài với `name`, `sessionId` và `position` tùy chọn, duy nhất trong môn. |
| `PATCH /{courseId}/chapters/{chapterId}` | Đổi tên và tùy chọn chuyển bài bằng `sessionId`. |

Flyway V9 giữ nguyên ID bài và các liên kết cũ, gom chương có sẵn vào buổi đầu của từng môn. Môn trống chưa có buổi. API tạo bài cũ không truyền `sessionId` sử dụng buổi đầu hoặc tạo “Nội dung chung”.

### Đề cá nhân (`/api/v1/quizzes`, STUDENT)

| API | Chức năng |
|---|---|
| `GET /models`, `GET /source?courseId=…&chapterId=…` | Danh sách mô hình có cấu hình và văn bản bài do người đăng nhập sở hữu. |
| `POST /generate` | Nhận courseId, chapterId, model, count, source. Bắt buộc CSRF, nguồn phải thuộc bài. Kết quả chưa lưu. |
| `POST /quizzes` tại gốc `/api/v1` | Lưu title, courseId, chapterId và draft.questions sau khi kiểm tra lại nguồn. |
| `GET /api/v1/quizzes`, `GET /api/v1/quizzes/{id}` | Danh sách và chi tiết đề của cá nhân. |

### Quản lý đề cá nhân

- Vào [Kho đề cá nhân](http://localhost:3000/question-bank), tìm theo tên có hoặc không dấu, lọc theo môn hoặc **Chưa phân môn**. Chọn **Tạo đề thủ công** để tự soạn 1–10 câu không cần AI. Mỗi câu cần bốn phương án khác nhau và đúng một đáp án. Môn học và lời giải có thể bỏ trống.
- **Sửa** cho phép đổi tên, thêm, bớt và chỉnh câu hỏi. **Lưu đề** tạo một phiên bản mới. Các kết quả cũ giữ nguyên câu hỏi, điểm và lời giải. **Xóa** gỡ đề khỏi thư viện cá nhân. Các phiên bản cũ vẫn mở được qua Lịch sử nhưng không nhận lượt làm mới.
- API học viên dưới `/api/v1/quizzes` gồm `POST /manual`, `PUT /{id}` và `DELETE /{id}`. Tạo và sửa dùng `title`, `draft.questions`, tùy chọn `courseId` khi tạo. Dùng ID mới trả về sau khi sửa.

### Luyện lại đề cá nhân (T17, T19)

Vào [Kho đề](http://localhost:3000/question-bank) → **Làm bài**. Đợi báo **Đã lưu trên máy chủ** trước khi đóng. Mở lại cùng đề để tiếp tục từ câu đang làm. Khi nộp, máy chủ chấm điểm, ghi lịch sử và xóa bản nháp. Câu bỏ trống không có điểm. Điểm thang 10 được làm tròn tới một chữ số thập phân.

[Lịch sử](http://localhost:3000/history) mở từng lượt để xem lựa chọn, đáp án đúng, lời giải và trích dẫn. **Làm lại** giữ nguyên đề và thứ tự câu, bắt đầu với lựa chọn trống, không gọi AI.

| API dưới `/api/v1/quizzes` | Chức năng |
|---|---|
| `GET /{quizId}/practice` | Trả mã lượt, câu hỏi, lựa chọn và bản nháp nếu có. |
| `PUT /{quizId}/practice` | Lưu submissionId, currentIndex từ 0 và answers với -1 cho câu bỏ trống. Không tính chuỗi. |
| `POST /{quizId}/attempts` | Nhận `submissionId` và `answers` theo thứ tự, 0–3 là A–D, -1 là bỏ trống. Cần CSRF. Gửi lại mã đã nộp trả về lượt cũ. |
| `GET /attempts`, `GET /attempts/{id}` | Lịch sử cá nhân và kết quả chi tiết của người sở hữu bộ đề. |

### Kho đề lớp và đóng góp câu hỏi (T13, T14)

Vào [Kho đề lớp](http://localhost:3000/question-bank?tab=classes) rồi chọn lớp, hoặc mở **Kho đề lớp** từ **Ôn tập chung**. Mỗi lớp có tên chương riêng. Mỗi đề gồm tối đa 10 câu đã công bố trong cùng chương. Khi chọn **Làm bài**, ứng dụng dùng lại luồng luyện tập, nộp bài và xem lịch sử. Đề lớp không xuất hiện trong kho cá nhân.

- **Tự soạn** — Chọn **Đóng góp câu hỏi**, chọn hoặc nhập chương, nhập bốn phương án khác nhau, đánh dấu một đáp án đúng, thêm lời giải và nguồn từ 10 ký tự.
- **Từ bản nháp AI** — Ở bước duyệt đề, chọn câu muốn gửi, nhấn nút đóng góp, chọn lớp và kiểm tra trích dẫn. Máy chủ xác minh bài học thuộc người gửi. Chỉ nội dung câu được chọn và trích dẫn được chia sẻ. Bản nháp vẫn ở trang tạo đề.
- **Câu đã gửi** — Mỗi người chỉ thấy danh sách đóng góp của chính mình. Câu mới luôn chờ duyệt. Nếu nhận trạng thái **Cần sửa**, đọc góp ý và chọn **Sửa và gửi lại**. Trích dẫn đã xác minh từ bản nháp AI được giữ nguyên.

| API dưới `/api/v1/cohorts/{cohortId}/bank` | Chức năng của thành viên lớp |
|---|---|
| `GET` với tham số tùy chọn `chapter` | Trả danh sách chương và các bộ đề đã công bố, không kèm đáp án. |
| `POST /sets/{key}` | Mở bộ đề theo khóa do máy chủ trả về, dùng `id` nhận được cho API luyện tập. |
| `POST /contributions` | Gửi `chapter`, `question` và, nếu là nháp AI, `lecture` gồm `courseId`, `chapterId`. |
| `GET /contributions` | Xem các câu đã gửi và trạng thái trong lớp. |
| `PUT /contributions/{id}` | Gửi lại câu của mình đang cần sửa, kèm `revision`, `chapter`, `question`. |
| `POST /quizzes/{quizId}/questions/{index}/reports` | Báo lỗi với `reason` cho một câu trong đề lớp của người đang đăng nhập. Vị trí tính từ 0. |

Các yêu cầu POST và PUT cần CSRF. Khi rời lớp, người học mất quyền truy cập đề và kết quả của lớp đến khi tham gia lại. Giải tán lớp xóa các câu đóng góp, báo lỗi, đề và lượt làm thuộc lớp đó.

### Chia sẻ cả đề cá nhân lên cộng đồng

1. Vào [Kho đề cá nhân](http://localhost:3000/question-bank), chọn **Gửi lên cộng đồng**. Đọc lại tên đề, toàn bộ câu hỏi, phương án, đáp án, lời giải và trích dẫn trước khi xác nhận. Hãy kiểm tra trích dẫn có chứa thông tin riêng tư hay không.
2. Ứng dụng tạo một bản gửi riêng. Quản trị viên xem bản gửi và tên hiển thị của tác giả. Bài giảng gốc và lịch sử làm bài vẫn riêng tư. Mỗi phiên bản được gửi một lần. Bản gửi mới thay bản chờ duyệt, chỉ thay bản đã công bố khi admin duyệt. Không thể gửi lại bản luyện tập lấy từ kho lớp hoặc kho cộng đồng.
3. Theo dõi [Đề đã gửi](http://localhost:3000/question-bank?tab=community&mine=1). Khi có góp ý, chọn **Sửa và gửi lại** để sửa bản gửi, giữ nguyên trích dẫn và số câu. Đề cá nhân ban đầu vẫn giữ nguyên.
4. Khi quản trị viên duyệt cả đề, mọi học viên đã đăng nhập có thể tìm kiếm, xem đáp án, làm bài và làm lại trong [Kho đề cộng đồng](http://localhost:3000/question-bank?tab=community). Danh sách chung chỉ hiện tên đề, số câu và ngày công bố.

| API dưới `/api/v1/community` | Quyền học viên đã đăng nhập |
|---|---|
| `POST /submissions` | Gửi `quizId` của đề cá nhân thuộc người gửi và `confirmed: true`. |
| `DELETE /submissions/{id}` | Chủ bản gửi chọn **Gỡ khỏi cộng đồng** hoặc **Rút bản gửi** trong Đề đã gửi. Thao tác chỉ áp dụng cho bản được chọn, độc lập với xóa đề cá nhân. |
| `GET /submissions`, `PUT /submissions/{id}` | Xem trạng thái các đề của mình, gửi lại bản cần sửa với `revision`, `title` và `draft.questions`. |
| `GET /sets`, `GET /sets/{id}` | Tìm theo `search`, phân trang bằng `page` từ 0, xem nội dung đề đã công bố. |
| `POST /sets/{id}/open` | Mở bản luyện tập riêng theo học viên và phiên bản đề để dùng API luyện tập. |
| `POST /quizzes/{quizId}/questions/{index}/reports` | Gửi `reason` cho câu trong bản luyện tập cộng đồng, vị trí từ 0. |

### Duyệt và xử lý báo lỗi (T15, T16)

Khi tác giả đã xóa tài khoản, người duyệt vẫn có thể công bố nội dung ẩn danh đã kiểm tra nhưng không thể gửi góp ý cho tác giả. Khi sửa câu cộng đồng được soạn thủ công không có nguồn, có thể để trống lời giải và nguồn. Nếu bổ sung nguồn, hãy nhập ít nhất 10 ký tự. Kết quả đã nộp vẫn dùng phiên bản cũ.

| Kho | Người duyệt | Phạm vi và nơi thao tác |
|---|---|---|
| Lớp riêng tư | Trưởng nhóm (chủ lớp, `OWNER`) | Chọn lớp trong [Kho đề lớp](http://localhost:3000/question-bank?tab=classes), vào **Duyệt câu hỏi** hoặc **Xử lý báo lỗi**. Duyệt từng câu trong lớp của mình. |
| Cộng đồng | Quản trị viên (`ADMIN`) | [Duyệt đề cộng đồng](http://localhost:3000/admin/review) theo cả đề cá nhân đã gửi, [xử lý báo lỗi](http://localhost:3000/admin/reports) theo từng câu cộng đồng. |

V17 giữ nguyên phạm vi của các câu đã có trong lớp. Quyền quản trị không cho phép đọc kho lớp, hàng chờ và báo lỗi nội bộ. Khi yêu cầu chỉnh sửa phải ghi góp ý. Bản gửi lại cần được duyệt lần nữa.

Người học chọn **Báo lỗi câu hỏi** khi làm bài hoặc xem kết quả, mỗi người một lần cho mỗi phiên bản câu. Người phụ trách giữ nguyên, sửa hoặc ẩn câu sau khi xem các báo lỗi. Nếu có phản hồi mới, cần tải lại danh sách trước khi xác nhận. Khi một câu bị sửa hoặc ẩn, hãy mở lại đề từ kho tương ứng. Bản cũ không nhận lượt làm mới hay nộp tiếp. Lịch sử giữ nguyên nội dung, lời giải và điểm lúc nộp.

Các đường dẫn dưới đây dùng tiền tố `/api/v1/cohorts/{cohortId}/bank` cho chủ lớp và `/api/v1/admin/bank` cho quản trị viên. Các yêu cầu thay đổi dữ liệu cần CSRF.

| API | Chức năng |
|---|---|
| `GET /review` | Lọc theo `status` và `search`. Các danh sách quản trị dùng `page` từ 0, 12 mục mỗi trang. |
| `POST /review/{id}` | Dùng ID câu hỏi trong lớp hoặc ID cả đề cộng đồng. Gửi `revision`, `decision` là `PUBLISH` hoặc `REQUEST_CHANGES` kèm `feedback` khi yêu cầu sửa. |
| `GET /reports`, `GET /reports/history` | Danh sách câu đang bị báo lỗi và lịch sử phản hồi đã xử lý. |
| `POST /reports/{id}` | Xử lý theo ID câu hỏi, gửi `revision`, `latestReportId`, `resolution` là `KEEP`, `EDIT` hoặc `HIDE`. Khi sửa, gửi thêm `question`. |

### Học cùng Pet (T42)

Nhấn Pet để mở chat. Nếu đang ẩn Pet, bật lại trong **Tài khoản**. Chọn một gợi ý để điền câu hỏi, sửa theo ý bạn rồi nhấn Enter để gửi. Shift + Enter để xuống dòng. Khi luyện tập, bạn có thể trả lời ngắn như “B”, xin một gợi ý hoặc yêu cầu Pet giải thích lại bằng ví dụ khác.

Nhấn **Môn của mình** để xem danh sách theo tài khoản đang đăng nhập. Nhấn tên môn hoặc nhập tên hay số thứ tự ngay sau danh sách. Tên môn đang ôn hiện ở đầu chat. Bạn có thể hỏi ngay, chọn **Tóm tắt môn** hoặc **Hỏi mình**. **Xem buổi và bài học** cho phép mở bài gốc khi cần đối chiếu. Tra cứu danh sách và chọn môn được xử lý trong ứng dụng. **Lên lịch ôn** chỉ gợi ý kế hoạch trong chat.

Khi đã chọn môn, mỗi câu hỏi gửi AI sẽ tự tìm trong văn bản **đã lưu** của các bài thuộc môn đó. Máy chủ ưu tiên từ khóa, số bài và ngữ cảnh gần đây, rồi gửi tối đa 5.000 ký tự trích đoạn có tên bài. Với môn dài, câu trả lời có thể bỏ sót ý ngoài các đoạn trích. Ảnh và thay đổi chưa lưu không được đọc. Chọn **Đổi môn** hoặc dấu **×** ở thanh tên môn để ngừng dùng nguồn hiện tại và xóa lịch sử chat. Nếu muốn giới hạn trong một bài, mở trang bài đó và chọn gửi đoạn liên quan.

Khi cần mô hình AI, ứng dụng gửi câu hỏi, tối đa 3 lượt trước và các trích đoạn nếu bạn chọn. Với câu hỏi liên quan, mô hình có thể nhận thêm tối đa 2.000 ký tự tên môn, tên buổi, tên bài và số lượng từ tài khoản của bạn. Danh sách liên kết trong chat không được gửi kèm lịch sử. Ứng dụng không lưu chat vào cơ sở dữ liệu. Đổi trang, mô hình hoặc tùy chọn đính kèm sẽ xóa lịch sử chat trong cửa sổ. Không gửi thông tin mật. Đối chiếu kết quả quan trọng với giáo trình. Chat AI và tạo đề dùng chung hạn mức tại mục 3.2.

### Chuỗi ngày học (T37, T38)

Trên **Tổng quan**, thẻ dưới banner hiển thị số ngày học liên tiếp, kỷ lục và lịch 7 ngày gần nhất. Nhấn nút trạng thái trên thẻ để xem hướng dẫn và mở **Môn học** hoặc **Kho đề**. Pet và thẻ dùng chung `GET /api/v1/study-streak` của sinh viên đang đăng nhập.

Mỗi ngày theo giờ Việt Nam được tính một lần khi lưu bài học có nội dung thay đổi và không rỗng hoặc nộp đề đã chọn ít nhất một đáp án. Nếu đã học hôm qua thì có đến hết hôm nay để tiếp tục chuỗi. Bỏ trọn một ngày sẽ ngắt chuỗi nhưng vẫn giữ kỷ lục.

## 6. Thứ tự mở rộng tiếp theo

Giao diện chuẩn lấy mẫu từ Google Stitch (project **Trợ lý ôn thi AI**). Kiến trúc service/module hiện tại tiếp tục mở rộng tuần tự theo lộ trình sản phẩm:

**Thi thử bấm giờ → sổ câu sai → ôn tập chung realtime**
