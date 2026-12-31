# API hiện có và cách tích hợp

Tài liệu này mô tả backend đang có trong repository, không phải hợp đồng API đề xuất. Đường dẫn và DTO thực tế trong `sis-backend` là nguồn chuẩn. Không có tiền tố `/api/v1`.

## 1. Kết nối và định dạng

- Backend Ktor mặc định lắng nghe cổng `8080`; kiểm tra dịch vụ bằng `GET /health` và kết nối database bằng `GET /health/database`.
- Android Emulator dùng `10.0.2.2:8080` để gọi backend trên máy phát triển. Thiết bị thật cần địa chỉ máy chủ có thể truy cập được.
- API nghiệp vụ dùng JSON với `Content-Type: application/json`, trừ endpoint upload RAG (multipart) và endpoint export file.
- Serialization được cấu hình bỏ qua các trường JSON không được nhận diện. Tên trường và kiểu dữ liệu cụ thể theo từng DTO; không giả định toàn hệ thống có một quy ước casing hoặc response envelope duy nhất.
- Các endpoint có phân trang/lọc nhận query parameters riêng; cấu trúc trang và quy tắc `page` không đồng nhất giữa mọi API. Đối chiếu DTO/controller của endpoint trước khi tích hợp.
- Backend có StatusPages tập trung nhưng một số endpoint (đặc biệt proxy RAG) trả lỗi theo cấu trúc riêng. Client không nên giả định mọi lỗi đều có cùng các trường.

## 2. Xác thực và role

- Các API nghiệp vụ có JWT yêu cầu header `Authorization: Bearer <access-token>`.
- Đăng nhập và refresh token không dùng access token nghiệp vụ; xem các endpoint dưới đây.
- Role hợp lệ là `ADMIN` và `WAREHOUSE_STAFF`.
- `GET /api/warehouses` hiện public. Không suy diễn rằng các API khác không cần xác thực.
- Quyền API và các ngoại lệ theo nghiệp vụ được ghi tại [PHAN_QUYEN.md](./PHAN_QUYEN.md).

### Auth

| Method | Path | Mục đích |
|---|---|---|
| `POST` | `/api/auth/login` | Đăng nhập |
| `POST` | `/api/auth/logout` | Đăng xuất |
| `POST` | `/api/auth/refresh-token` | Làm mới token |
| `GET` | `/api/auth/validate` | Kiểm tra token |
| `GET`, `PUT` | `/api/auth/profile` | Đọc/cập nhật hồ sơ hiện tại |
| `POST` | `/api/auth/change-password` | Đổi mật khẩu |
| `GET` | `/api/auth/users`, `/api/auth/users/{id}` | Tra cứu tài khoản |
| `POST` | `/api/auth/users` | Tạo tài khoản |
| `PUT` | `/api/auth/users/{id}` | Cập nhật tài khoản |

Tạo/cập nhật người dùng là thao tác quản trị. Việc đọc người dùng theo ID được backend cho phép với cả hai role.

## 3. Nhóm endpoint nghiệp vụ

Các nhóm dưới đây phản ánh route đang đăng ký; chi tiết method, tham số và body phải lấy từ route/DTO của phiên bản code hiện tại.

| Nhóm | Prefix / endpoint tiêu biểu | Ghi chú |
|---|---|---|
| Dashboard | `/api/dashboard` | Dashboard; trường giá trị tồn kho chỉ có trong phản hồi `ADMIN`. |
| Sản phẩm | `/api/products` | Tìm kiếm/đọc, quản trị sản phẩm, filter options và ngưỡng tồn kho. |
| Danh mục | `/api/categories` | Tra cứu và CRUD theo giới hạn role. |
| Nhà cung cấp | `/api/suppliers` | Tra cứu/tìm kiếm và CRUD theo giới hạn role. |
| Kho | `/api/warehouses` | Hiện có endpoint đọc danh sách; `GET` public. |
| Tồn kho | `/api/inventory` | Tồn kho, theo sản phẩm, filter options, cảnh báo hạn dùng, gợi ý FEFO và reserved quantity. |
| Cảnh báo | `/api/inventory/alerts` | `low-stock`, `over-stock`, `summary`. |
| Định giá | `/api/inventory/valuation` | Giá trị và tổng hợp định giá; xem ma trận quyền. |
| Sổ kho | `/api/stock-ledger` | Tra cứu biến động/sổ kho. |
| Giao dịch | `/api/transactions` | Phiếu nhập, phiếu xuất, điều chuyển, duyệt, hủy, hoàn tất, tra cứu và bản in. |
| Kiểm kê | `/api/stocktakes` | Phiếu, candidates, items, scan, count, submit, approve, reject và apply. |
| Báo cáo | `/api/reports` | Tổng hợp tồn kho, nhập/xuất, biến động, hàng sắp hết hạn, chênh lệch kiểm kê và export. |
| RAG | `/api/rag` | Phiên chat, truy vấn tri thức và quản trị tài liệu. |

Một số đường dẫn cụ thể đang dùng:

- `GET /api/inventory/alerts/low-stock`
- `GET /api/inventory/alerts/over-stock`
- `GET /api/inventory/alerts/summary`
- `GET /api/transactions/imports`
- `GET /api/transactions/movements`
- `POST /api/transactions/export`
- `GET /api/reports/stocktake-discrepancies`
- `GET /api/reports/{reportType}/export/excel`
- `GET /api/reports/{reportType}/export/pdf`

Các thao tác theo trạng thái phiếu có thể trả lỗi nếu trạng thái hiện tại không cho phép. Không dựa riêng vào HTTP method để suy ra thao tác có thể dùng ở mọi trạng thái.

## 4. Báo cáo và tệp tải xuống

- Các route báo cáo nằm dưới `/api/reports` và yêu cầu JWT.
- Báo cáo chênh lệch kiểm kê và export tương ứng giới hạn cho `ADMIN`.
- Export Excel/PDF trả nội dung tệp thay vì response JSON thông thường. Client cần xử lý header và body theo phản hồi thực tế.
- Dashboard không phải endpoint báo cáo: dữ liệu giá trị tồn kho được giới hạn theo role trong response.

## 5. RAG API

Các route RAG yêu cầu JWT. Cả `ADMIN` và `WAREHOUSE_STAFF` có thể quản lý phiên của mình, đọc tài liệu được phép và truy vấn; các thao tác quản trị tài liệu chỉ dành cho `ADMIN`.

| Method | Path | Mục đích |
|---|---|---|
| `GET`, `POST` | `/api/rag/sessions` | Liệt kê/tạo phiên |
| `GET`, `PATCH`, `DELETE` | `/api/rag/sessions/{id}` | Đọc/đổi tên/xóa phiên của người dùng |
| `DELETE` | `/api/rag/sessions` | Xóa các phiên của người dùng hiện tại |
| `GET` | `/api/rag/documents`, `/api/rag/documents/{id}` | Liệt kê/đọc tài liệu được role hiện tại phép đọc |
| `POST` | `/api/rag/query` | Truy vấn nội dung tri thức |
| `POST` | `/api/rag/documents/upload` | ADMIN tải PDF lên bằng `multipart/form-data` |
| `PUT` | `/api/rag/documents/{id}/content` | ADMIN cập nhật nội dung tài liệu |

Khi upload, backend nhận file PDF cùng các trường multipart như `allowedRoles`, `category` và `title`; `allowedRoles` chỉ nhận `ADMIN` và/hoặc `WAREHOUSE_STAFF`. Payload và lỗi proxy RAG không nhất thiết có cùng cấu trúc với DTO của API kho.

## 6. Nguồn tham chiếu khi thay đổi API

- Đường dẫn: `sis-backend/src/main/kotlin/com/sis/backend/routes/` và `sis-backend/src/main/kotlin/com/sis/backend/rag/routes/`.
- Quyền: `RolePolicy`, các hàm authorization và route tương ứng.
- Request/response: DTO trong module tương ứng.
- Schema và role: [../database/schema.sql](../database/schema.sql).
