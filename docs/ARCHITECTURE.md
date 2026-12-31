# Kiến trúc Smart Inventory System

## Tổng quan

```text
Android client
    │ HTTPS/JSON API, JWT
    ▼
Ktor backend ───── JDBC/HikariCP ───── MySQL
    │
    └──────── HTTP proxy ───────────── RAG service
```

Android là client; backend Kotlin/Ktor thực thi xác thực, phân quyền và nghiệp vụ kho. Backend dùng JDBC/HikariCP để truy cập MySQL và gọi dịch vụ RAG qua HTTP. `sis-rag` hiện cũng là Kotlin/Ktor; riêng dữ liệu tài liệu/chunk/embedding của nó được lưu trong SQLite với `sqlite-vec` và Gemini client cho embedding/chat. Cấu hình môi trường quyết định địa chỉ kết nối; sơ đồ không ngụ ý mọi môi trường đều dùng cùng một URL.

## Backend

`sis-backend/src/main/kotlin/com/sis/backend/` chia theo trách nhiệm:

1. `routes`: đăng ký endpoint và áp dụng xác thực/role.
2. `controller`: nhận request, đọc tham số và trả response.
3. `service`: validation, nghiệp vụ và điều phối transaction.
4. `repository`: truy vấn/ghi dữ liệu qua JDBC.
5. `dto`, `entity`, `mapper`: hợp đồng JSON, model và chuyển đổi dữ liệu.
6. `security`, `exception`: JWT, kiểm tra quyền và ánh xạ lỗi.
7. `rag`: proxy/controller và DTO cho tích hợp RAG.

Database schema được quản lý bằng SQL tại [../database/schema.sql](../database/schema.sql), không được tạo tự động bởi ORM trong backend hiện tại.

## Android

`sis-android/app/src/main/java/com/sis/android/` tổ chức UI theo domain; phần `data/remote` gọi API, `repository` cung cấp dữ liệu cho ViewModel và màn hình Compose. Android có thể ẩn/hiện điều khiển theo role, nhưng backend mới là nơi quyết định quyền API.

## Dữ liệu và ranh giới dịch vụ

- MySQL lưu người dùng, danh mục, sản phẩm, kho, tồn theo lô, giao dịch và chi tiết giao dịch.
- `available_quantity` và `difference_quantity` là cột sinh; code nghiệp vụ không ghi trực tiếp các cột này.
- Dịch vụ `sis-rag` được backend gọi qua HTTP. Các route proxy phía backend nằm dưới `/api/rag`; RAG dùng SQLite riêng, không đọc trực tiếp MySQL nghiệp vụ.
- `database/01_schema.sql` còn có các bảng RAG nhưng `database/schema.sql` hiện hành không có; hai schema đang lệch nhau. Không coi các bảng legacy đó là nơi lưu dữ liệu RAG đang chạy.
- Schema hiện không có bảng gán kho riêng cho từng người dùng.

## Bảo mật và quyền

Role được lưu trong database/JWT là `ADMIN` và `WAREHOUSE_STAFF`. Các endpoint được bảo vệ dùng JWT; quyền thao tác còn phụ thuộc chức năng, trạng thái chứng từ và quyền sở hữu. Một số khác biệt giữa quyền backend và giao diện Android được liệt kê trong [PHAN_QUYEN.md](./PHAN_QUYEN.md).

## Lưu ý về tài liệu và code

`CLAUDE.md` trong repository còn mô tả Exposed và `newSuspendedTransaction`, trong khi backend hiện sử dụng JDBC/HikariCP. Hãy xem build file và code đang chạy khi cần biết implementation; không xem mô tả Exposed là kiến trúc backend hiện hành.

## Tham chiếu

- [PROJECT_DOCUMENTATION.md](./PROJECT_DOCUMENTATION.md)
- [API_CONVENTIONS.md](./API_CONVENTIONS.md)
- [PHAN_QUYEN.md](./PHAN_QUYEN.md)
- [SPEC_inventory.md](./SPEC_inventory.md)
- [Schema MySQL](../database/schema.sql)