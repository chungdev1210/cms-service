# Learning CMS Backend

Bản học tập độc lập, thu hẹp từ `vcb-tpp-service` theo yêu cầu của chủ bản clone.
Mục tiêu: hiểu backend Spring Boot đủ sâu để xây CMS Angular và quay lại dự án công ty.

Giữ Java 21, Spring Boot 3.4.5, Gradle wrapper, Spring MVC/Security/Data JPA, Lombok,
UUID, Flyway, DTO/mapper, service transaction và cách chia controller/service/repository.
Phần lõi account và phân quyền được thiết kế lại để bỏ sự phụ thuộc vào nghiệp vụ ngân hàng.
Không còn cần repository sibling, Oracle, Redis, Keycloak, Kong, S3 hoặc hệ thống công ty.
Đây là thay đổi API/schema có chủ đích cho bản học tập, không tương thích với frontend/database cũ.

## Chạy local trên Windows

Yêu cầu JDK 21 và Docker Desktop đang chạy (Linux containers).

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Initialize-Local.ps1
docker compose up -d --wait
.\gradlew.bat bootRun
```

Script tạo `.env` với mật khẩu database và khóa JWT ngẫu nhiên, để trống ba biến `CMS_ADMIN_*`.
Khi chưa có admin ACTIVE, backend tạo tài khoản học tập mặc định `admin` / `Admin@123`,
email `admin@example.test`, role `ADMIN` với toàn bộ quyền. Luồng khởi tạo dùng hash BCrypt
cost 12 có sẵn; database chỉ lưu hash mật khẩu. Đây là thông tin đăng nhập công khai cho local;
hãy đổi mật khẩu sau khi đăng nhập. API tạo/đổi mật khẩu vẫn yêu cầu ít nhất 10 ký tự.
Script không ghi đè `.env` có sẵn; không đưa file này lên Git hoặc chia sẻ nội dung.
Spring đọc `.env` qua `spring.config.import`, Docker Compose cũng đọc cùng file.
Các giá trị do script sinh dùng định dạng tương thích cả hai công cụ; nếu sửa thủ công, dùng
`KEY=value` không có dấu nháy và tránh ký tự escape đặc biệt của Java properties/Compose.

- API: `http://localhost:8080/api/v1`
- Swagger: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI: `http://localhost:8080/v3/api-docs`
- Health: `http://localhost:8080/actuator/health`
- MySQL: `localhost:3307`, database `cms_learning`, user `cms`.
- Angular origin mặc định: `http://localhost:4200`.

Hoặc tự sao chép `.env.example` thành `.env` và điền các biến bắt buộc.
`CMS_ADMIN_*` là cấu hình ghi đè bootstrap tùy chọn nhưng cần đủ cả ba giá trị nếu sử dụng
(mật khẩu ít nhất 10 ký tự). Có thể truyền `-AdminUsername` và `-AdminEmail` cho script để
sinh cấu hình admin riêng với mật khẩu ngẫu nhiên; đọc mật khẩu đó trong `.env`.
Bootstrap chỉ tạo admin đầu tiên; không reset mật khẩu hay nâng quyền một user đã tồn tại.
Nhánh mặc định bỏ qua khi đã có admin ACTIVE; nếu chưa có admin nhưng username/email mặc định
đã bị chiếm, startup báo lỗi và yêu cầu cấu hình admin riêng. `.env` cũ có đủ `CMS_ADMIN_*`
vẫn được ưu tiên; thay đổi này không đổi mật khẩu admin trong DB hiện tại.
Sau khi đã tạo admin, có thể bỏ ba biến này khỏi `.env`. Khi đổi mật khẩu admin, cấu hình
bootstrap cũ không đổi lại mật khẩu trong database.

Ứng dụng dùng MySQL mới hoàn toàn. Không trỏ vào database công ty/Oracle hoặc dùng lại `.env` cũ.
`docker compose down` dừng container và giữ dữ liệu. Không xóa volume nếu còn cần dữ liệu học tập.

## Kiểm thử và build

```powershell
.\gradlew.bat test --tests '*CmsIntegrationTest'
.\gradlew.bat build
```

Tests cần Docker: Testcontainers tự tạo MySQL 8.4 riêng với thông tin kết nối ngẫu nhiên,
chạy Flyway thật và khởi động Spring cùng security/filter/controller/service/JPA.
Tests không dùng database local hoặc tài khoản công ty; không tự bỏ qua khi thiếu Docker.
Gradle test đặt Docker API `1.44` để tránh default cũ của docker-java; có thể override bằng
`-Dapi.version=...` khi cần. Kết quả tại `build/reports/tests/test/index.html`.
JAR tại `build/libs/cms-service.jar`.

## Phạm vi chức năng

- Đăng ký tài khoản local: luôn ACTIVE, chỉ được vai trò MEMBER (self-service).
- Đăng nhập bằng username/password, refresh token rotation, đăng xuất một phiên.
- Xem/sửa hồ sơ cá nhân, đổi mật khẩu và vô hiệu hóa mọi phiên cũ.
- Admin CRUD user: tìm kiếm, phân trang, sửa hồ sơ, khóa/mở khóa, soft-delete, thay thế vai trò.
- CRUD vai trò tùy chỉnh; chọn các quyền hỗ trợ sẵn trong code.
- RBAC: một user có nhiều role; quyền là hợp của các role; backend kiểm tra từng thao tác.
- Audit metadata: `createdAt`, `updatedAt`, `createdBy`, `updatedBy`; optimistic version.
- Chặn tự xóa/tự khóa/tự thay vai trò, bảo vệ admin cuối cùng và vai trò hệ thống.

Không có OTP, SSO, gửi email, quên mật khẩu, avatar upload, phân quyền chi nhánh, nghiệp vụ TPP,
gateway, scheduler hoặc CMS quản lý nội dung. Đây là backend quản trị tài khoản cho CMS bạn sẽ xây.
Angular frontend chưa được tạo trong repository này.

## Bản đồ API

Tất cả đường dẫn dưới đây có prefix `/api/v1`.

| Method | Path | Quyền |
| --- | --- | --- |
| POST | `/auth/register` | Public |
| POST | `/auth/login` | Public |
| POST | `/auth/refresh` | Public, cần refresh token hợp lệ |
| POST | `/auth/logout` | Đăng nhập |
| GET / PUT | `/account/me` | Đăng nhập |
| PUT | `/account/me/password` | Đăng nhập |
| GET | `/users`, `/users/{id}` | USER_VIEW |
| POST | `/users` | USER_CREATE; roleIds không rỗng cần thêm USER_ROLE_ASSIGN |
| PUT | `/users/{id}` | USER_UPDATE |
| DELETE | `/users/{id}` | USER_DELETE |
| PUT | `/users/{id}/roles` | USER_ROLE_ASSIGN |
| GET | `/roles`, `/roles/{id}`, `/roles/permissions` | ROLE_VIEW |
| POST | `/roles` | ROLE_CREATE |
| PUT | `/roles/{id}` | ROLE_UPDATE |
| DELETE | `/roles/{id}` | ROLE_DELETE |

ADMIN có toàn bộ quyền khai báo; MEMBER không có quyền quản trị nhưng vẫn dùng được `/account/me`.
Hai vai trò hệ thống không được sửa/xóa. Vai trò đang gán cho user (kể cả user soft-delete)
không được xóa; cần xử lý quan hệ trước. Permission catalog do code định nghĩa, không có API tạo
quyền tùy ý vì quyền cần gắn với hành vi backend đã triển khai.
Người được ủy quyền không thể tạo/gán/sửa quyền vượt quyền của chính mình;
chỉ ADMIN được gán ADMIN hoặc quản lý tài khoản ADMIN.

## Ví dụ request cho Angular/Postman

Đăng ký (không tự đăng nhập):

```json
{
  "username": "learner",
  "email": "learner@example.test",
  "password": "<your-own-password>",
  "fullName": "Nguyen Van A"
}
```

Login: `POST /auth/login` với `username`, `password`.
Response `data` có `accessToken`, `refreshToken`, `tokenType`, `expiresIn` (giây) và `user`.
Gửi `Authorization: Bearer <accessToken>` cho các API được bảo vệ.
Refresh: `POST /auth/refresh` với `{"refreshToken":"<current-refresh-token>"}`;
luôn thay cả hai token trong client sau khi thành công. Logout dùng bearer token hiện tại, không cần body.

Tạo user qua admin có thêm `roleIds: []` hoặc danh sách UUID role; lấy các UUID bằng `GET /roles`.
Gán role: `PUT /users/{id}/roles` với `{"roleIds":["<role-id>"]}`; danh sách này thay toàn bộ role cũ.
Sửa hồ sơ: `PUT /account/me` với `email`, `fullName`, `phone`, `address`.
Đây là PUT: phone/address bỏ qua hoặc null sẽ được xóa; email/fullName bắt buộc.
Sửa user admin có thêm `status` là `ACTIVE` hoặc `LOCKED`; xóa dùng DELETE riêng.
Username không thay đổi sau khi tạo. Username/email chuẩn hóa lowercase; danh tính của user xóa
vẫn được giữ và chưa hỗ trợ tái sử dụng.
Đổi mật khẩu: `PUT /account/me/password` với `currentPassword`, `newPassword`; sau thành công quay về login.
Mật khẩu mới có ít nhất 10 ký tự, tối đa 72 byte UTF-8 (giới hạn BCrypt), không bị ghi log.

Role request:

```json
{
  "code": "USER_READER",
  "name": "Read users",
  "description": "Can view the user directory",
  "permissions": ["USER_VIEW"]
}
```

Danh sách user: `GET /users?keyword=learner&page=0&size=20&sort=createdAt&direction=DESC`.
`page` bắt đầu từ 0; `size` 1..100. `status` tùy chọn: ACTIVE hoặc LOCKED.
Sort hỗ trợ `createdAt`, `username`, `email`, `fullName`, `status`.
Danh sách role cũng nhận `page`, `size`, sắp xếp theo code.

Response thành công: `{ "success": true, "message": "Success", "data": ..., "timestamp": ... }`.
Response phân trang có `data.items`, `page`, `size`, `totalElements`, `totalPages`.
Lỗi có `success: false`, `code`, `message`, `errors` (lỗi từng field), `timestamp`.
HTTP: 201 khi tạo; 400 sai dữ liệu; 401 thiếu/hết hiệu lực phiên hoặc sai đăng nhập;
403 không đủ quyền; 404 không tìm thấy; 409 trùng/ràng buộc nghiệp vụ.

## Luồng nối Angular

1. Form đăng ký gọi `/auth/register`, thành công chuyển sang login.
2. Login lưu trạng thái phiên; HTTP interceptor thêm bearer vào request gửi đến backend CMS này.
3. `/account/me` cung cấp profile, roles, permissions cho header/sidebar/route guards.
4. Route guard và directive kiểm tra permission để hiển thị giao diện; backend vẫn kiểm tra lại.
5. Khi access token hết hạn: chỉ cho một refresh chạy tại một thời điểm, các request khác chờ;
   không gọi refresh lặp vô hạn nếu refresh trả 401. Các tab dùng chung token cũng cần phối hợp.
6. Logout xóa token client sau khi gọi server; đổi password cũng xóa token và yêu cầu login lại.

Token hiện trả qua JSON và không dùng cookie; CORS không bật credentials. Không gắn token cho
request ra domain khác. Lưu token trong bộ nhớ giảm tồn tại sau reload; localStorage/sessionStorage
đều đọc được bởi JavaScript khi có XSS. Cookie HttpOnly + CSRF là bài mở rộng riêng, chưa triển khai.
Refresh token hạn tối đa 7 ngày tính từ login, rotation không kéo dài phiên; access token 15 phút.
Logout/khóa/xóa/đổi mật khẩu có hiệu lực khi server kiểm tra request tiếp theo, không hủy request đang xử lý.

## Thứ tự đọc để học

Đọc [LEARNING_GUIDE.md](docs/LEARNING_GUIDE.md), bắt đầu bằng `GET /account/me`, rồi tìm kiếm user,
tạo user, đăng nhập và cuối cùng role/permission. Tài liệu context cho agent nằm trong `docs/ai`.

Bản gốc đã được chuyển ra backup riêng trước refactor; không nằm trong runtime hoặc classpath.
Không cần học hay khởi động những nghiệp vụ đã đưa ra khỏi bản CMS này.
