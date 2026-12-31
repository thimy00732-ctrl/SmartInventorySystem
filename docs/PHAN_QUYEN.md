# Phân quyền theo code hiện tại

Tài liệu này mô tả quyền của backend tại thời điểm rà soát mã nguồn. Đây là ma trận quyền thực thi ở API/service, không phải ma trận nghiệp vụ dự kiến. Danh sách User Story đầy đủ nằm trong [product_backlog_user_stories_warehouse_db.md](./product_backlog_user_stories_warehouse_db.md).

## 1. Vai trò được hệ thống nhận diện

| Role | Ý nghĩa |
|---|---|
| `ADMIN` | Quản trị hệ thống, được phép thực hiện các thao tác quản trị và phê duyệt được nêu dưới đây. |
| `WAREHOUSE_STAFF` | Nhân viên kho, được đọc dữ liệu nghiệp vụ và thực hiện các thao tác vận hành theo giới hạn trạng thái/quyền sở hữu. |

Schema lưu role trong `users.role`; JWT mang role để backend kiểm tra. Không dùng `STAFF`, `MANAGER` hoặc `USER` làm role thay thế. Không có phân quyền theo kho được gán riêng cho từng tài khoản trong schema hiện tại.

## 2. Bảng quyền API

| Khu vực/chức năng | Không đăng nhập | `ADMIN` | `WAREHOUSE_STAFF` | Ghi chú thực thi |
|---|---:|---:|---:|---|
| Đăng nhập | Có | Có | Có | Endpoint đăng nhập public; tài khoản phải hợp lệ và đang `ACTIVE`. |
| Refresh token | Có token refresh | Có token refresh | Có token refresh | Không phải quyền truy cập nghiệp vụ; token được xác thực riêng. |
| Đăng xuất | Không | Có | Có | Cần JWT hợp lệ. |
| Đọc/cập nhật hồ sơ của mình, đổi mật khẩu | Không | Có | Có | Không đồng nghĩa với quyền quản lý người dùng khác. |
| Tạo và cập nhật tài khoản người dùng | Không | Có | Không | Thao tác quản trị. |
| Liệt kê người dùng | Không | Có | Không | `GET /api/auth/users` chỉ ADMIN. |
| Đọc người dùng theo ID | Không | Có | Có | Backend cho phép cả hai role; không suy rộng thành quyền CRUD tài khoản. |
| Danh mục sản phẩm, nhà cung cấp | Không | Có | Có | API nghiệp vụ cần JWT; thay đổi dữ liệu bị giới hạn cho `ADMIN`. |
| Đọc danh sách kho | Có | Có | Có | `GET /api/warehouses` hiện public, chủ yếu phục vụ lựa chọn kho. Không có quyền CRUD kho tương ứng trong phạm vi API này. |
| Sản phẩm: đọc/tìm kiếm | Không | Có | Có | Các API đọc yêu cầu JWT. |
| Sản phẩm: tạo/sửa/ngừng hoạt động/xóa | Không | Có | Không | Thao tác quản trị danh mục. |
| Ngưỡng tồn kho: đọc | Không | Có | Có | Cả hai role có thể xem ngưỡng. |
| Ngưỡng tồn kho: cập nhật | Không | Có | Không | API cho phép `ADMIN`; Android hiện cũng chỉ hiển thị thao tác này cho `ADMIN`. |
| Tồn kho, cảnh báo, hạn dùng, sổ kho: đọc | Không | Có | Có | Phạm vi kết quả còn phụ thuộc bộ lọc và trạng thái dữ liệu. |
| Cập nhật số lượng đã giữ (`reserved_quantity`) | Không | Có | Có | Backend cho phép cả hai role; Android hiện chỉ hiển thị thao tác cho `ADMIN`. Đây là khác biệt giữa quyền API và giao diện. |
| Định giá tồn kho | Không | Có | Không | Cả chi tiết và summary đều dùng `requireAdmin`. |
| Dashboard | Không | Có | Có | Dashboard chung cho hai role; dữ liệu giá trị tồn kho chỉ có ở phản hồi `ADMIN`. |
| Báo cáo thông thường | Không | Có | Có | Các endpoint báo cáo yêu cầu JWT. |
| Báo cáo chênh lệch kiểm kê và export báo cáo này | Không | Có | Không | Chỉ `ADMIN`. |
| Phiếu nhập: tạo/đọc | Không | Có | Có | Cần JWT. |
| Phiếu nhập: sửa/gửi duyệt/hủy | Không | Có | Có | Nhân viên chỉ thao tác phiếu do mình lập; `ADMIN` không bị giới hạn quyền sở hữu ở các thao tác này. Trạng thái phiếu vẫn được kiểm tra. |
| Phiếu nhập: duyệt/từ chối | Không | Có | Không | Chỉ `ADMIN`; không được tự duyệt phiếu do chính mình lập. |
| Phiếu nhập: xác nhận hoàn tất | Không | Có | Có | Hai role được gọi API, nhưng phiếu phải ở trạng thái phù hợp; luồng xác nhận không phải quyền duyệt. |
| Phiếu xuất: tạo/đọc | Không | Có | Có | Cần JWT. |
| Phiếu xuất: sửa/gửi duyệt/hủy | Không | Có | Có | Backend kiểm tra trạng thái; các thao tác này hiện không kiểm tra người gọi có phải người lập phiếu hay không. |
| Phiếu xuất: duyệt/từ chối | Không | Có | Không | Chỉ `ADMIN`; không được tự duyệt phiếu do chính mình lập. |
| Phiếu xuất: hoàn tất | Không | Có | Có | Cả hai role được gọi API; trạng thái phiếu và nghiệp vụ tồn kho được kiểm tra. |
| Kiểm kê: tạo/đọc | Không | Có | Có | Cần JWT. |
| Kiểm kê: sửa phiếu nháp, thao tác dòng, gửi duyệt | Không | Có | Có | `WAREHOUSE_STAFF` chỉ thao tác/gửi phiếu `DRAFT` do mình lập; `ADMIN` có thể thao tác phiếu của người khác nếu trạng thái cho phép. |
| Kiểm kê: duyệt/từ chối/áp dụng kết quả | Không | Có | Không | Các thao tác quản trị chỉ dành cho `ADMIN`. |
| RAG: phiên, truy vấn, đọc tài liệu được phép | Không | Có | Có | Người dùng thao tác phiên của mình; kết quả tài liệu được lọc theo role được phép đọc. |
| RAG: tải lên/quản trị tài liệu | Không | Có | Không | Chỉ `ADMIN`. |

### Diễn giải giới hạn quan trọng

- Có quyền gọi endpoint không bỏ qua kiểm tra trạng thái, tồn kho, dữ liệu đầu vào hoặc quy tắc nghiệp vụ trong service.
- Quy tắc sở hữu phiếu không đồng nhất: phiếu nhập và kiểm kê có kiểm tra người lập cho nhân viên; các thao tác sửa/gửi/hủy phiếu xuất hiện chưa có kiểm tra quyền sở hữu trong repository.
- Từ chối tự duyệt được kiểm tra cho luồng duyệt phiếu nhập, xuất và kiểm kê; việc một role được gọi API không có nghĩa là mọi phiếu đều có thể duyệt.
- Android có thể ẩn nút theo role, nhưng việc ẩn nút không thay thế kiểm tra quyền ở backend. Có khác biệt đã xác nhận với API cập nhật `reserved_quantity` và cập nhật ngưỡng.

## 3. Khác biệt giữa API, giao diện và backlog

1. Backlog ghi role theo actor nghiệp vụ; bảng trên ghi quyền thực thi hiện có. Dùng backlog để đọc mô tả từng US, nhưng khi cần biết quyền runtime thì ưu tiên route/service/repository.
2. `GET /api/warehouses` public là ngoại lệ hiện tại; không suy ra rằng các API dữ liệu kho khác cũng public.
3. Với thao tác xuất kho, backend hiện không ràng buộc nhân viên với người lập ở các thao tác sửa/gửi/hủy. Đây là mô tả hiện trạng, không phải xác nhận rằng cách phân quyền đó là chủ ý nghiệp vụ.
4. Các US về sinh/ in barcode chưa có đủ triển khai để khẳng định role cho tính năng đó; chức năng quét barcode hiện có không đồng nghĩa với chức năng sinh/in.

## 4. Nguồn kiểm chứng

- Backend: route definitions, `RolePolicy`, `RoleAuthorization` và các kiểm tra quyền sở hữu/trạng thái trong repository/service.
- Role và trạng thái tài khoản trong schema: [../database/schema.sql](../database/schema.sql).
- Backlog theo từng US: [product_backlog_user_stories_warehouse_db.md](./product_backlog_user_stories_warehouse_db.md).
- Android: kiểm tra role trong UI chỉ là lớp hiển thị; backend mới là nguồn quyết định quyền API.
