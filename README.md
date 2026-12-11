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
│       │   │   ├── admin/       # API & service tổng quan quản trị
│       │   │   ├── auth/        # Spring Security, session cookie, CSRF, đăng ký/đăng nhập, admin bootstrap
│       │   │   ├── common/      # Health endpoint, DTO lỗi chuẩn, exception handler
│       │   │   ├── courses/     # Môn học và chương cá nhân + kiểm tra quyền sở hữu
│       │   │   └── users/       # Thực thể User, chuẩn hóa email, hồ sơ người dùng
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/V1__init_schema.sql
│       └── test/                # Kiểm thử tích hợp (H2 chế độ MySQL + Flyway + ddl-auto=validate)
├── frontend/                    # React + TypeScript + Vite + React Router
│   ├── Dockerfile
│   ├── nginx.conf               # Phục vụ SPA fallback & chuyển tiếp /api tới backend
│   └── src/
│       ├── features/
│       │   ├── admin/           # Màn tổng quan quản trị
│       │   ├── auth/            # Màn đăng nhập, đăng ký, AuthContext, RouteGuards
│       │   └── courses/         # Màn danh sách môn & chi tiết môn/chương
│       ├── shared/              # HTTP client (tự đính kèm CSRF), bố cục chung, trạng thái tải/trống/lỗi
│       └── styles/              # Hệ giao diện CohortPrep (nền xám nhạt, thẻ trắng, nút xanh dương)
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
3. `backend` chạy migration Flyway (`V1__init_schema.sql`), kiểm tra schema bằng Hibernate `ddl-auto=validate` và khởi tạo tài khoản quản trị mẫu (idempotent — chạy lại không tạo trùng).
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
- **Chương học (`/api/v1/courses/{courseId}/chapters`):**
  - `GET /api/v1/courses/{courseId}/chapters` — danh sách chương trong môn
  - `POST /api/v1/courses/{courseId}/chapters` — thêm chương mới (tự nối tiếp vị trí hoặc chỉ định duy nhất trong môn)
  - `PATCH /api/v1/courses/{courseId}/chapters/{chapterId}` — đổi tên chương
- **Quản trị (`/api/v1/admin`, yêu cầu vai trò `ADMIN`):**
  - `GET /api/v1/admin/overview` — thống kê số tài khoản người học, số môn học và số chương

## 6. Thứ tự mở rộng tiếp theo

Kiến trúc service/module hiện tại được chuẩn bị để mở rộng tuần tự theo lộ trình sản phẩm:

**lớp học phần → kho câu hỏi → sinh đề AI → lượt làm → sổ câu sai → ôn tập chung**
