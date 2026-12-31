# Tài khoản phát triển

## Tài khoản được khai báo trong seed

`database/02_seed_data.sql` khai báo hai tài khoản, đều có trạng thái `ACTIVE`:

| Email | Role | Tên hiển thị trong seed |
|---|---|---|
| `admin@warehouse.vn` | `ADMIN` | Nguyễn Văn Admin |
| `staff@warehouse.vn` | `WAREHOUSE_STAFF` | Trần Thị Nhân Viên |

Seed lưu BCrypt hash, không lưu mật khẩu rõ. Comment trong seed cảnh báo rằng ghi chú mật khẩu plaintext bị mâu thuẫn; vì vậy **không thể khẳng định mật khẩu đăng nhập từ nội dung repository**. Không có tài khoản `minhchauadmin@warehouse.vn` trong seed hiện tại.

Seed dùng `ON DUPLICATE KEY UPDATE` để cập nhật một số thông tin tài khoản nhưng không cập nhật `password_hash`; chạy seed lại không đặt lại mật khẩu.

## Tạo tài khoản qua API

Tài khoản mới nên được tạo bởi `ADMIN` qua `POST /api/auth/users` với JWT hợp lệ:

```http
POST http://localhost:8080/api/auth/users
Authorization: Bearer <admin_access_token>
Content-Type: application/json
```

```json
{
  "email": "newuser@warehouse.vn",
  "password": "<mật_khẩu_đạt_chính_sách>",
  "full_name": "Họ Tên",
  "phone": "0900000000",
  "role": "WAREHOUSE_STAFF"
}
```

Backend yêu cầu mật khẩu dài tối thiểu 8 ký tự, có chữ hoa, chữ thường và chữ số. Mật khẩu mới được hash bằng BCrypt cost 12. Trạng thái lưu trong database là `ACTIVE` hoặc `INACTIVE`; role là `ADMIN` hoặc `WAREHOUSE_STAFF`.

Không tạo hash bằng website bên ngoài hoặc đưa mật khẩu thật vào tài liệu/SQL. Nếu không đăng nhập được bằng tài khoản seed, hãy xác minh/cấp lại thông tin xác thực trong môi trường phát triển qua quy trình quản trị được kiểm soát; không dựa vào plaintext không được xác nhận.

## Khởi tạo database

Đọc hướng dẫn trong [database/02_seed_data.sql](../database/02_seed_data.sql) và dùng schema được quản lý tại [database/schema.sql](../database/schema.sql). Không chạy script trên database ngoài môi trường phát triển.
