# Học Spring Boot qua CMS này

## Mục tiêu và ranh giới

Bạn đã quen Angular/NestJS: dùng lại kiến thức HTTP, DTO, dependency injection và validation.
Tập trung bổ sung Java, SQL/JPA, transaction và Spring Security. Đọc một request trọn luồng,
không đọc tất cả class lần lượt. Chưa cần quay lại nghiệp vụ ngân hàng để học phần này.

## Bản đồ thư mục

```text
com.savyint.ob.tpp
  BackofficeApplication   khởi động Spring
  common/                response, exception, phân trang và base entity
  config/                bootstrap admin, Spring Data audit
  security/              security chain, JWT filter, kiểm tra phiên và principal
  auth/                  đăng nhập, refresh, logout, entity phiên và repository
  user/                  entity, repository, DTO, mapper, service và controller user/account
  role/                  entity, permission enum, repository, DTO, service và controller role
```

Mỗi feature đặt các lớp liên quan cạnh nhau; vẫn giữ ranh giới Controller → Service → Repository.
Chưa dùng interface service một implementation, generic CRUD framework hoặc nhiều mapper framework.
Đọc được flow và trách nhiệm từng lớp là mục tiêu trước khi học abstraction sâu hơn.

## Bài 1: Java đủ để đọc code

- `record`: DTO bất biến, tương tự một object có shape rõ trong TypeScript nhưng được kiểm tra runtime kiểu Java.
- `interface`: hợp đồng Java; Spring Data tạo implementation cho repository khi chạy.
- `Set` khác `List`: không có phần tử trùng; phù hợp user roles và role permissions.
- `Optional`: kết quả có thể vắng; xem `orElseThrow` trong service.
- Lombok `@RequiredArgsConstructor`: sinh constructor cho dependency `final`; gần constructor injection trong NestJS.
- Stream `map`, `flatMap`, `collect`: gần các phép biến đổi mảng quen thuộc, nhưng có lazy evaluation và terminal operation.

Bài tập: giải thích `UserMapper.toView` bằng lời của bạn, đặc biệt cách hợp quyền từ nhiều vai trò.

## Bài 2: Đọc một API GET

Mở `AccountController.me` → `UserService.get` → `UserRepository.findById` → `UserMapper.toView`.
Đặt breakpoint ở controller/service, dùng Swagger đăng nhập và gọi API.

Cần trả lời được:

- Vì sao controller không tự query database?
- `@AuthenticationPrincipal` lấy user từ đâu, tại sao request không được tự truyền userId?
- Vì sao response dùng DTO thay vì trả entity có `passwordHash`?
- Vì sao `open-in-view: false` mà mapper vẫn đọc được role/permission? Transaction service còn mở khi mapping.

Sau đó mới theo ngược `SecurityConfiguration` → `JwtAuthenticationFilter` → `SessionIdentityService`.

## Bài 3: SQL, JPA và tìm kiếm user

Đọc `V1__cms_baseline.sql` để hiểu 5 bảng trước khi đọc annotation entity.
`cms_user_roles` nối nhiều-nhiều user/role; `cms_role_permissions` lưu các mã enum thuộc từng role.
Đọc `UserService.list`: Specification tạo điều kiện SQL trước khi phân trang, không lọc trong Java sau khi phân trang.
Sort chỉ nhận các field cho phép; keyword escape ký tự LIKE; kết quả có thứ tự phụ theo id.

Bài tập: gọi trang 0, trang 1; thử sort không hợp lệ; xem constraint unique ngăn hai request tạo trùng email.
Phân biệt `@Column(unique=true)` trong entity với constraint thực tế do Flyway tạo trong database.

## Bài 4: Ghi dữ liệu và transaction

Đọc `UserController.create` → `UserService.create` → `newUser` → `saveAndFlush`.
Đọc `BaseEntity` và `AuditingConfiguration` để hiểu UUID, audit và optimistic version.
`@Transactional` bao quanh nghiệp vụ, không chỉ một câu SQL; JPA dirty checking có thể ghi thay đổi entity
mà không cần gọi `save()` lần nữa. `flush()` gửi SQL nhưng không đồng nghĩa transaction đã commit.

Bài tập: gửi roleId không tồn tại khi tạo user; kiểm tra không có user được tạo dở.
Đọc `ApiExceptionHandler`: validation, conflict và lỗi hệ thống trả HTTP khác nhau như thế nào?

## Bài 5: Authentication và phiên

Đọc lần lượt `AuthController.login` → `AuthService.login` → `JwtService.createAccessToken`.
Sau đó đọc `SessionIdentityService.resolve`, `refresh`, `logout`, và `UserService.changePassword`.

Access JWT có user id, session id và password version; không lưu quyền trong JWT.
Mỗi request kiểm tra session và user trong MySQL, nạp quyền hiện tại. Đây là đánh đổi có chủ đích:
thêm truy vấn database để logout/thu hồi phiên/thay đổi quyền rõ ràng, không cần Redis.
Refresh token là chuỗi ngẫu nhiên, database chỉ lưu SHA-256; mỗi refresh thay hash dưới khóa dòng.

Cần hiểu vì sao `login` dùng `noRollbackFor = ApiException.class`: sai password vẫn phải commit bộ đếm.
5 lần sai liên tiếp tạo khóa login 15 phút; đây là khóa tạm, khác status LOCKED do admin đặt.
Khóa tạm ngăn login mới, không tự thu hồi phiên đang có. Khóa admin làm tăng password version.

Bài tập: login hai lần; logout một phiên, kiểm tra phiên kia vẫn hoạt động.
Đổi mật khẩu và kiểm tra cả hai phiên cũ đều bị từ chối. Dùng lại refresh token cũ phải trả 401.

## Bài 6: Authorization

Authentication trả lời “ai đang gọi”; authorization trả lời “người đó được làm gì”.
Đọc `Permission`, annotation `@PreAuthorize` ở controller và `RoleService`.
ADMIN không có bypass ẩn: vai trò này được seed toàn bộ permission qua migration.
`CmsPrincipal.isAdmin` chỉ dùng cho quy tắc bảo vệ tài khoản ADMIN và gán vai trò hệ thống.

Bài tập:

1. Đăng ký hai tài khoản thường.
2. Admin tạo role chỉ có USER_VIEW, gán cho một user.
3. User đó xem được danh sách nhưng không tạo/sửa/xóa user.
4. Admin bỏ USER_VIEW khỏi role: access token cũ bị 403 ở request kế tiếp.
5. Thử tự nâng role bằng trường thừa trong request profile/register; trường đó không thuộc DTO nên không được áp dụng.

Đọc khóa `RoleRepository.lockAdministration` và quy tắc admin cuối cùng.
So sánh optimistic version với pessimistic lock: một cái phát hiện cập nhật cạnh tranh,
cái còn lại tuần tự hóa các thao tác cần kiểm tra điều kiện trên nhiều dòng.

## Bài 7: Đọc và viết test

`CmsIntegrationTest` dùng MySQL thật với Testcontainers, Spring context và MockMvc.
Test chạy qua HTTP mapping, validation, security, transaction và schema thật, không giả lập database.
`UserServiceTest` kiểm tra riêng ràng buộc admin cuối cùng bằng mock để dễ thấy từng điều kiện.

Khi sửa một hành vi, viết một test thất bại thể hiện yêu cầu trước, sau đó sửa code cho test qua.
Không in body login/token hoặc mật khẩu khi debug test. MockMvc tự động dump request đã được tắt.

## Bài mở rộng sau khi vững nền tảng

- Xem số query của màn danh sách và tối ưu N+1 khi mapping roles/permissions.
- Bổ sung forgot password, email, cookie HttpOnly/CSRF hoặc lưu avatar khi có yêu cầu cụ thể.
- Thêm lịch sử thao tác thay vì chỉ audit metadata.
- Thêm giới hạn request theo IP, cleanup phiên hết hạn và giám sát trước khi cân nhắc public production.

Các bài mở rộng trên chưa được triển khai. Phiên hết hạn vẫn được từ chối dù dòng database chưa bị xóa.
