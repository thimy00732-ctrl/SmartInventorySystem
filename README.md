<!--
  Tài liệu tổng quan nhanh của dự án Smart Inventory System.
  File này ghi lại mục tiêu, module chính và tài liệu tham khảo
  để người mới hiểu toàn bộ cấu trúc dự án ngay từ đầu.
-->
# Smart Inventory System

## Tổng quan dự án

Dự án bao gồm 2 module chính:

- Backend: [sis-backend](./sis-backend)
- Android client: [sis-android](./sis-android)

Tài liệu tổng quan toàn bộ dự án: [docs/PROJECT_DOCUMENTATION.md](./docs/PROJECT_DOCUMENTATION.md)

## Tham khảo nhanh

- Quy ước nghiệp vụ: [docs/SPEC_inventory.md](./docs/SPEC_inventory.md)
- Schema dữ liệu: [docs/schema.sql](./docs/schema.sql)
- Quy ước code / chuẩn phát triển: [CLAUDE.md](./CLAUDE.md)

## Chạy test backend

Chạy test không cần database:

```powershell
cd sis-backend
.\gradlew.bat test
```

Test có kết nối database được tách riêng. Chỉ chạy sau khi đã tạo database
`warehouse_test` trên cùng MySQL/MariaDB server và áp dụng schema tương ứng.
Khi chuẩn bị schema từ `docs/schema.sql`, đổi cả database được tạo và câu `USE`
sang `warehouse_test`; không chạy nguyên file vì file đó chọn `warehouse_db`.

```powershell
.\gradlew.bat integrationTest
```

`integrationTest` có cleanup dữ liệu trong các bảng test, vì vậy `warehouse_test`
phải là database riêng, có thể xóa dữ liệu. Không cấu hình test trỏ vào
`warehouse_db`; cấu hình này sẽ bị từ chối. Mặc định test lấy host/database URL
và thông tin đăng nhập từ `DB_URL`, `DB_USER`, `DB_PASSWORD`, rồi đổi tên schema
sang `warehouse_test`. Có thể ghi đè bằng `TEST_DB_URL` (bắt buộc phải kết thúc
ở schema `warehouse_test`), `TEST_DB_USER`, và `TEST_DB_PASSWORD`.

