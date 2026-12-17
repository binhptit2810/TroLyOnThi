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
3. `backend` chạy migration Flyway (`V1` đến `V9`), kiểm tra schema bằng Hibernate `ddl-auto=validate` và khởi tạo tài khoản quản trị mẫu (idempotent — chạy lại không tạo trùng).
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
  - `DELETE /api/v1/courses/{courseId}` — xóa môn cùng toàn bộ chương thuộc môn
- **Chương học (`/api/v1/courses/{courseId}/chapters`):**
  - `GET /api/v1/courses/{courseId}/chapters` — danh sách chương trong môn
  - `POST /api/v1/courses/{courseId}/chapters` — thêm chương mới (tự nối tiếp vị trí hoặc chỉ định duy nhất trong môn)
  - `PATCH /api/v1/courses/{courseId}/chapters/{chapterId}` — đổi tên chương
  - `DELETE /api/v1/courses/{courseId}/chapters/{chapterId}` — xóa chương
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

## 6. Thứ tự mở rộng tiếp theo

Giao diện chuẩn lấy mẫu từ Google Stitch (project **Trợ lý ôn thi AI**). Kiến trúc service/module hiện tại tiếp tục mở rộng tuần tự theo lộ trình sản phẩm:

**lớp học phần (đã xong bản lõi) → kho câu hỏi → sinh đề AI → lượt làm → sổ câu sai → ôn tập chung realtime**
