# PRODUCT BACKLOG VÀ USER STORIES (US01-US115)
**Hệ thống Quản lý Kho Hàng (`warehouse_db`)**

> **Tài liệu đã đối chiếu với code hiện tại (backend, Android, database và báo cáo).**
> Số US cũ 01-111 được giữ nguyên để tránh phá vỡ mã Postman/test; các chức năng còn thiếu được bổ sung từ US112 trở đi.
> Role trong bảng và actor trong User Story phản ánh role/quyền hiện có ở backend, trừ khi ghi rõ khác biệt Android UI hoặc chức năng chưa triển khai. Chức năng chưa có endpoint được đánh dấu chưa xác định; Acceptance Criteria vẫn có thể mô tả mục tiêu nghiệp vụ nếu có ghi chú "Hiện trạng code".

### Đối chiếu nhanh với dự án hiện tại

- Role thực tế trong database/backend: `ADMIN` và `WAREHOUSE_STAFF`; tài liệu không được dùng tên role `STAFF` hoặc `UserRole.STAFF`.
- Backend là nguồn sự thật về quyền. `ADMIN` và `WAREHOUSE_STAFF` cùng được xem tồn kho, cảnh báo, lịch sử giao dịch, báo cáo thường, thao tác nhập/xuất và các thao tác kiểm kê thông thường.
- **Chỉ ADMIN:** tạo/sửa/ngừng/kích hoạt lại/xóa sản phẩm, danh mục, nhà cung cấp; sửa ngưỡng; duyệt/từ chối phiếu; duyệt/từ chối/áp dụng kiểm kê; xem giá trị tồn kho; xem/xuất báo cáo chênh lệch kiểm kê; quản trị tài liệu RAG.
- `GET /api/warehouses` hiện không đặt middleware xác thực/phân quyền (public trong code), dù comment route mô tả ADMIN/WAREHOUSE_STAFF.
- `/api/reports/**` yêu cầu JWT; riêng `stocktake-discrepancies` và export loại báo cáo này chỉ ADMIN. Dashboard yêu cầu cả hai role; Dashboard chỉ trả giá trị tồn cho ADMIN.
- `GET /api/auth/users` chỉ ADMIN; `GET /api/auth/users/{id}` hiện chỉ kiểm tra token, không hạn chế role. Tạo/cập nhật user là ADMIN-only; cập nhật profile là self-service.
- Các US là backlog nghiệp vụ, không đồng nghĩa chức năng đã hoàn thiện. Các điểm lệch code đã biết: luồng mật khẩu tạm US01; cấp tài khoản/email và bộ lọc US03; middleware `must_change_password` US07; barcode/QR US16-17. Tra cứu lô US79 có API; endpoint giữ chỗ cho phép cả hai role nhưng Android hiện chỉ hiển thị thao tác cho ADMIN (US31). Các mô tả in/kiểm kê cần phân biệt API hiện có với tính năng UI.
- Luồng đăng nhập Android đang dùng role `ADMIN`/`WAREHOUSE_STAFF`; `ui/navigation/AppNavigation.kt` còn nhánh `STAFF` cũ nhưng hiện không có nơi gọi trong source Android.
- Hệ thống có thêm quản lý phiên chat và quản trị tài liệu RAG. `/api/rag` yêu cầu JWT; sessions/query/đọc tài liệu cho cả hai role, thay đổi tài liệu chỉ ADMIN.
- `docs/schema.sql` không có trong worktree hiện tại; schema đang được duy trì tại `database/schema.sql` và `database/01_schema.sql`.

#### Ma trận role backend đã xác nhận

| Nhóm endpoint/chức năng | Quyền hiện tại |
|---|---|
| Auth, profile, đổi mật khẩu | Đăng nhập public; profile/đổi mật khẩu theo token của chính user |
| Quản lý user | Tạo/sửa/list: ADMIN; đọc user theo ID: bất kỳ token hợp lệ |
| Xem sản phẩm/danh mục/nhà cung cấp, tồn kho, cảnh báo, sổ kho, biến động và chi tiết phiếu | ADMIN + WAREHOUSE_STAFF |
| Thêm/sửa/ngừng/kích hoạt lại/xóa sản phẩm, danh mục, nhà cung cấp | ADMIN |
| Ngưỡng sản phẩm | GET: ADMIN + WAREHOUSE_STAFF; PATCH: ADMIN |
| Cập nhật reserved quantity | API: ADMIN + WAREHOUSE_STAFF; Android UI hiện chỉ hiển thị thao tác cho ADMIN |
| Nhập/xuất: tạo, sửa nháp, gửi, hủy, xác nhận/hoàn tất | ADMIN + WAREHOUSE_STAFF |
| Duyệt/từ chối phiếu nhập/xuất | ADMIN |
| Kiểm kê: tạo, xem, thêm dòng, quét, ghi đếm, gửi duyệt | ADMIN + WAREHOUSE_STAFF |
| Duyệt/từ chối/áp dụng kiểm kê; valuation | ADMIN |
| Dashboard và báo cáo thường | ADMIN + WAREHOUSE_STAFF |
| Báo cáo chênh lệch kiểm kê | ADMIN |
| Warehouse dropdown | Không yêu cầu token trong route hiện tại |
| RAG chat/session và đọc tài liệu | ADMIN + WAREHOUSE_STAFF; quyền nội dung tài liệu còn lọc theo `allowedRoles` |
| Upload/thay/cập nhật/xóa tài liệu RAG | ADMIN |

---

## PHẦN 1: PRODUCT BACKLOG (BẢNG TỔNG HỢP)

| ID | ROLE | User Story | Mô tả chức năng | Độ ưu tiên | Story Points |
| :--- | :--- | :--- | :--- | :--- | :---: |
| US-01 | Public (login); tài khoản có role ADMIN / WAREHOUSE_STAFF | Là người dùng chưa đăng nhập có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn đăng nhập bằng email và mật khẩu, để nhận phiên truy cập theo role tài khoản. | Đăng nhập public; token mang role `ADMIN` hoặc `WAREHOUSE_STAFF`; nhánh mật khẩu tạm chưa được hỗ trợ như ghi chú US01 chi tiết. | Cao | 3 |
| US-02 | ADMIN / WAREHOUSE_STAFF | Là người dùng đã đăng nhập bằng tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn đăng xuất, để thu hồi phiên refresh hiện tại. | Đăng xuất, thu hồi refresh token (`revoked_at`). | Trung bình | 1 |
| US-03 | ADMIN (list/create/update); ADMIN + WAREHOUSE_STAFF (GET by ID) | Là `ADMIN`, tôi muốn quản lý tài khoản; người có một trong hai role hợp lệ có thể đọc user theo ID bằng token. | Quản lý tài khoản; code hiện nhận mật khẩu trong request, chưa sinh/gửi mật khẩu tạm. | Cao | 5 |
| US-04 | ADMIN | Là một ADMIN, tôi muốn gán vai trò ADMIN hoặc WAREHOUSE_STAFF cho tài khoản, để kiểm soát quyền hạn thao tác chức năng. | Phân quyền người dùng theo 2 vai trò chính ADMIN / WAREHOUSE_STAFF. | Cao | 2 |
| US-05 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem và cập nhật hồ sơ của chính mình, để giữ thông tin cá nhân chính xác. | Tự cập nhật `email`, `full_name`, `phone`; không tự đổi `role`, `status`. | Thấp | 2 |
| US-06 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn đổi mật khẩu của chính mình, để bảo vệ tài khoản. | Đổi mật khẩu cá nhân với BCrypt, thu hồi token cũ. | Trung bình | 3 |
| US-07 | ADMIN / WAREHOUSE_STAFF | Là một Hệ thống Backend, tôi muốn kiểm tra token, trạng thái tài khoản và vai trò trước khi cho phép API, để bảo vệ hệ thống. | JWT xác thực, trạng thái ACTIVE và role theo route; kiểm tra `must_change_password` chưa được áp dụng thống nhất trên middleware. | Cao | 5 |
| US-08 | ADMIN | Là một ADMIN, tôi muốn thêm sản phẩm mới vào danh mục hệ thống, để quản lý thông tin hàng hóa kho. | Thêm sản phẩm mới, ràng buộc giá và min/max stock. | Cao | 3 |
| US-09 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách sản phẩm, để tra cứu hàng hóa trong hệ thống. | Xem danh sách sản phẩm phân trang, JOIN danh mục & nhà cung cấp. | Cao | 2 |
| US-10 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem chi tiết sản phẩm và tồn kho phân tán, để tra cứu lượng tồn theo kho và lô. | Xem chi tiết sản phẩm và tồn kho chi tiết theo kho/lô. | Cao | 3 |
| US-11 | ADMIN | Là một ADMIN, tôi muốn chỉnh sửa thông tin sản phẩm và ngưỡng, để cập nhật dữ liệu hàng hóa. | PUT sản phẩm nhận cả `minStock`, `maxStock`; US-33 cũng có GET cho cả hai role và PATCH riêng cho ADMIN. | Trung bình | 2 |
| US-12 | ADMIN | Là một ADMIN, tôi muốn đặt trạng thái ngừng kinh doanh cho sản phẩm, để không dùng sản phẩm trong giao dịch mới nhưng giữ nguyên lịch sử. | Ngừng kinh doanh sản phẩm (`is_active = FALSE`). | Trung bình | 2 |
| US-13 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm sản phẩm theo từ khóa, để nhanh chóng tìm mặt hàng cần tra cứu. | Tìm kiếm sản phẩm theo SKU, Barcode, Tên. | Trung bình | 2 |
| US-14 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lọc và sắp xếp danh sách sản phẩm theo các tiêu chí API hỗ trợ, để tra cứu hàng hóa phù hợp. | Code có keyword, kho, danh mục, nhà cung cấp, trạng thái, khoảng giá và sort whitelist; lọc mức tồn/đơn vị chưa thấy trong endpoint sản phẩm. | Trung bình | 3 |
| US-15 | ADMIN | Là `ADMIN` khi tạo hoặc cập nhật sản phẩm, tôi muốn hệ thống kiểm tra SKU và Barcode không trùng, để tránh lưu sản phẩm bị trùng mã. | Ràng buộc UNIQUE và xử lý trùng SKU/Barcode trong luồng CRUD sản phẩm ADMIN-only. | Cao | 1 |
| US-16 | Chưa xác định (chưa có chức năng) | Chưa có actor/role được xác định trong code vì chưa tìm thấy chức năng sinh barcode/QR. | Chưa tìm thấy chức năng sinh barcode/QR trong backend hoặc Android hiện tại. | Thấp | 2 |
| US-17 | Chưa xác định (chưa có chức năng) | Chưa có actor/role được xác định trong code vì chưa tìm thấy chức năng tạo/in nhãn barcode/QR. | Chưa tìm thấy chức năng tạo/in nhãn barcode/QR trong backend hoặc Android hiện tại. | Thấp | 3 |
| US-18 | ADMIN | Là một ADMIN, tôi muốn thêm danh mục sản phẩm mới, để phân loại các mặt hàng trong kho. | Thêm danh mục sản phẩm mới. | Trung bình | 1 |
| US-19 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách danh mục sản phẩm, để tra cứu cách phân loại hàng hóa. | Xem danh sách danh mục. | Thấp | 1 |
| US-20 | ADMIN | Là một ADMIN, tôi muốn chỉnh sửa tên và mô tả của danh mục sản phẩm, để cập nhật thông tin phân loại. | Cập nhật danh mục sản phẩm. | Thấp | 1 |
| US-21 | ADMIN | Là một ADMIN, tôi muốn ngừng sử dụng một danh mục sản phẩm, để không dùng danh mục này cho sản phẩm mới. | Ngừng sử dụng danh mục (`is_active = FALSE`). | Trung bình | 2 |
| US-22 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm danh mục theo tên hoặc mô tả, để tra cứu nhanh. | Tìm kiếm danh mục. | Thấp | 1 |
| US-23 | ADMIN | Là một ADMIN, tôi muốn thêm nhà cung cấp mới, để quản lý danh sách đối tác cung ứng hàng hóa. | Thêm nhà cung cấp mới. | Trung bình | 2 |
| US-24 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách nhà cung cấp, để tra cứu thông tin đối tác. | Xem danh sách nhà cung cấp. | Thấp | 1 |
| US-25 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem chi tiết thông tin liên hệ và lịch sử giao dịch của nhà cung cấp, để đánh giá tình hình hợp tác. | Xem chi tiết nhà cung cấp và lịch sử phiếu nhập. | Trung bình | 3 |
| US-26 | ADMIN | Là một ADMIN, tôi muốn chỉnh sửa thông tin nhà cung cấp, để cập nhật thông tin liên hệ mới nhất. | Cập nhật thông tin nhà cung cấp. | Thấp | 1 |
| US-27 | ADMIN | Là một ADMIN, tôi muốn ngừng hợp tác với nhà cung cấp, để không tạo giao dịch nhập kho mới nhưng giữ nguyên lịch sử. | Ngừng hợp tác nhà cung cấp (`is_active = FALSE`). | Trung bình | 2 |
| US-28 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm nhà cung cấp theo tên, điện thoại hoặc email, để tra cứu đối tác nhanh chóng. | Tìm kiếm nhà cung cấp. | Thấp | 1 |
| US-29 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem danh sách tồn kho theo từng tổ hợp kho, sản phẩm và lô, để quản lý lượng hàng hiện có trong kho. | Xem danh sách tồn kho theo kho/sản phẩm/lô. | Cao | 3 |
| US-30 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem chi tiết số lượng tồn, hàng giữ chỗ và hạn sử dụng của từng lô, để kiểm soát chính xác trạng thái lô hàng. | Xem chi tiết tồn kho, giữ chỗ, lô, HSD. | Cao | 2 |
| US-31 | ADMIN / WAREHOUSE_STAFF (API); Android UI chỉ ADMIN | Là `ADMIN` hoặc `WAREHOUSE_STAFF` qua API (Android hiện chỉ hiển thị thao tác cho `ADMIN`), tôi muốn xem và cập nhật số lượng hàng giữ chỗ (`reserved_quantity`), để kiểm soát lượng có thể xuất. | Backend cấp endpoint cập nhật cho cả hai role; Android hiện chỉ hiển thị thao tác cho ADMIN. | Cao | 3 |
| US-32 | ADMIN / WAREHOUSE_STAFF | Là một Hệ thống Backend, tôi muốn hệ thống tự động tính toán số lượng khả dụng của hàng hóa, để biết chính xác lượng hàng có thể bán/xuất. | Tính số lượng khả dụng tự động (`available_quantity` STORED). | Cao | 2 |
| US-33 | ADMIN (PATCH); ADMIN / WAREHOUSE_STAFF (GET) | Là một ADMIN, tôi muốn thiết lập ngưỡng tồn kho; người dùng kho được xem ngưỡng, để phục vụ cơ chế cảnh báo. | GET ngưỡng cho cả hai role; PATCH chỉ ADMIN. | Trung bình | 2 |
| US-34 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn nhận danh sách sản phẩm có tồn kho dưới `min_stock`, để kịp thời lên kế hoạch nhập hàng. | Cảnh báo tồn kho thấp. | Cao | 3 |
| US-35 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn nhận danh sách sản phẩm có tồn kho vượt `max_stock`, để kịp thời giải phóng hàng tồn dư. | Cảnh báo tồn kho vượt mức. | Trung bình | 2 |
| US-36 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem sổ kho tổng hợp toàn bộ biến động nhập, xuất, chuyển và điều chỉnh, để kiểm tra lịch sử hàng hóa. | Xem sổ kho tổng hợp giao dịch COMPLETED. | Cao | 3 |
| US-37 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tra cứu lịch sử biến động tồn kho theo các bộ lọc API hỗ trợ, để kiểm tra giao dịch phát sinh. | Tra cứu lịch sử biến động kho theo nhiều tiêu chí. | Trung bình | 3 |
| US-38 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn truy vết chi tiết một phiếu giao dịch kho, để xác minh người lập, người duyệt và các mặt hàng liên quan. | Truy vết giao dịch kho chi tiết. | Trung bình | 3 |
| US-39 | ADMIN | Là một ADMIN, tôi muốn xem tổng giá trị tồn kho theo giá vốn hiện tại, để đánh giá tài sản kho hàng. | Tính giá trị tồn kho hiện tại (`stock * cost_price`). | Trung bình | 2 |
| US-40 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu nhập ở trạng thái `DRAFT`, để bắt đầu quy trình nhập hàng. | Tạo phiếu nhập; route cho cả ADMIN và WAREHOUSE_STAFF. | Cao | 3 |
| US-41 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn thêm các dòng sản phẩm vào phiếu nhập, để kê khai hàng nhập. | Thêm/sửa dòng trong luồng phiếu nhập; role được cấp cho cả hai. | Cao | 3 |
| US-42 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn chỉnh sửa phiếu nhập còn `DRAFT` theo các giới hạn trạng thái/ownership hiện hành, để sửa trước khi gửi duyệt. | Cập nhật nháp; route cho cả ADMIN và WAREHOUSE_STAFF. | Trung bình | 2 |
| US-43 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem chi tiết phiếu nhập qua API được cấp cho cả hai role, để tra cứu thông tin và các dòng sản phẩm. | Xem chi tiết phiếu nhập kho. | Trung bình | 2 |
| US-44 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn gửi phiếu nhập đi phê duyệt, để chuyển phiếu sang bước chờ duyệt của ADMIN. | Route gửi duyệt cho cả hai role. | Cao | 2 |
| US-45 | ADMIN | Là một ADMIN, tôi muốn phê duyệt hoặc từ chối phiếu nhập kho, để kiểm soát tính chính xác của phiếu. | Phê duyệt hoặc từ chối phiếu nhập kho (Admin duyệt). | Cao | 3 |
| US-46 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xác nhận thực nhập hàng vào kho sau khi phiếu được duyệt, để tự động tăng tồn kho. | Xác nhận nhập kho, update inventory trong DB transaction. | Cao | 5 |
| US-47 | ADMIN / WAREHOUSE_STAFF | Là một Hệ thống Backend, tôi muốn hệ thống tự động tính lại giá vốn bình quân của sản phẩm khi hoàn tất nhập kho, để cập nhật chi phí giá vốn chuẩn xác. | Tính giá vốn bình quân tự động khi nhập hàng. | Cao | 5 |
| US-48 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tra cứu danh sách phiếu nhập qua API hiện có, để theo dõi lịch sử nhập. | Xem lịch sử nhập kho. | Trung bình | 2 |
| US-49 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu xuất ở trạng thái `DRAFT`, để bắt đầu quy trình xuất hàng. | Tạo phiếu xuất; route cho cả hai role. | Cao | 3 |
| US-50 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn chọn loại xuất trong các giá trị API hỗ trợ, để phân loại nghiệp vụ xuất kho. | Chọn subtype trong luồng tạo/sửa phiếu xuất; route cho cả hai role. | Cao | 2 |
| US-51 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn thêm sản phẩm và lô vào phiếu xuất, để kê khai hàng xuất. | Thêm/sửa dòng phiếu xuất; role được cấp cho cả hai. | Cao | 3 |
| US-52 | ADMIN / WAREHOUSE_STAFF | Là một Hệ thống Backend, tôi muốn hệ thống kiểm tra số lượng khả dụng của lô hàng trước khi cho phép lập phiếu xuất, để tránh xuất quá số hàng hiện có. | Kiểm tra tồn kho khả dụng khi xuất. | Cao | 3 |
| US-53 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn chỉnh sửa phiếu xuất còn ở trạng thái `DRAFT`, để sửa thông tin trước khi gửi duyệt. | Endpoint cho cả hai role; code kiểm tra trạng thái `DRAFT`. | Trung bình | 2 |
| US-54 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn gửi phiếu xuất đi phê duyệt, để chuyển phiếu sang bước chờ ADMIN duyệt. | Gửi duyệt phiếu xuất; route cho cả hai role. | Cao | 3 |
| US-55 | ADMIN | Là một ADMIN, tôi muốn phê duyệt hoặc từ chối phiếu xuất kho, để xác thực lệnh xuất hàng. | Phê duyệt hoặc từ chối phiếu xuất kho (Admin). | Cao | 3 |
| US-56 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xác nhận thực xuất hàng khỏi kho, để tự động trừ tồn kho hệ thống. | Xác nhận xuất kho, trừ tồn và giữ chỗ trong transaction. | Cao | 5 |
| US-57 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hủy phiếu xuất kho chưa hoàn tất, để giải phóng lượng hàng đã giữ chỗ. | Hủy phiếu xuất, hoàn trả `reserved_quantity`. | Trung bình | 3 |
| US-58 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem và lọc báo cáo phiếu xuất qua `/api/reports/exports`, để theo dõi hoạt động xuất. | Báo cáo `/api/reports/exports`; chưa thấy endpoint danh sách giao dịch xuất riêng trong `/api/transactions`. | Trung bình | 2 |
| US-59 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu kiểm kê, để bắt đầu đếm hàng thực tế. | Tạo phiếu STOCKTAKE; route cho cả hai role. | Trung bình | 3 |
| US-60 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lập danh sách sản phẩm/lô kiểm kê trong phạm vi được phép, để làm căn cứ đối soát. | Thêm dòng/candidates; route cho cả hai role. | Cao | 3 |
| US-61 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn ghi số lượng đếm thực tế trong phiếu được phép thao tác, để lưu kết quả kiểm kê. | Ghi `actual_quantity`; route cho cả hai role. | Cao | 2 |
| US-62 | ADMIN / WAREHOUSE_STAFF | Là một Hệ thống Backend, tôi muốn hệ thống tự động tính toán số lượng chênh lệch kiểm kê, để xác định lượng thừa thiếu. | Tính chênh lệch kiểm kê tự động (`difference_quantity` STORED). | Cao | 2 |
| US-63 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem bảng tổng hợp kết quả kiểm kê, để đánh giá mức độ chênh lệch tồn kho. | Xem kết quả kiểm kê chi tiết. | Trung bình | 2 |
| US-64 | ADMIN | Là một ADMIN, tôi muốn phê duyệt kết quả kiểm kê kho, để xác nhận tính chính xác trước khi điều chỉnh tồn. | Phê duyệt kết quả kiểm kê (Admin). | Cao | 3 |
| US-65 | ADMIN | Là một ADMIN, tôi muốn tự động tạo phiếu điều chỉnh (ADJUSTMENT) từ kết quả kiểm kê đã duyệt, để ghi nhận lý do chênh lệch. | Tự động tạo phiếu điều chỉnh (SURPLUS/SHORTAGE). | Cao | 3 |
| US-66 | ADMIN | Là một Hệ thống Backend, tôi muốn cập nhật tồn kho khi ADMIN áp dụng kết quả kiểm kê đã duyệt, để đồng bộ số liệu kho với thực tế. | Endpoint apply kiểm kê chỉ cho ADMIN; áp dụng thay đổi tồn trong nghiệp vụ kiểm kê. | Cao | 5 |
| US-67 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn tra cứu các đợt kiểm kê và kết quả áp dụng, để theo dõi lịch sử đối soát kho. | Xem lịch sử kiểm kê; code trả adjustment IDs khi apply nhưng chưa có liên kết bền vững để truy ngược từ phiếu kiểm kê. | Trung bình | 2 |
| US-68 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quét mã để tra cứu SKU hoặc Barcode sản phẩm, để xác định nhanh sản phẩm. | Android scanner và tra cứu sản phẩm; quyền endpoint tra cứu là cả hai role. | Cao | 3 |
| US-69 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem kết quả tra cứu sản phẩm sau khi quét mã, để nắm thông tin mặt hàng. | Tra cứu sản phẩm qua API cho cả hai role. | Cao | 2 |
| US-70 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn dùng mã quét để tra cứu sản phẩm khi lập phiếu, để giảm nhập liệu thủ công. | Thao tác phiếu nhập/xuất và tra cứu sản phẩm đều được cấp cho cả hai role. | Cao | 3 |
| US-71 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn dùng chức năng quét trong luồng kiểm kê, để tìm dòng cần ghi nhận số lượng thực tế. | Các route thao tác kiểm kê thông thường cho cả hai role. | Cao | 3 |
| US-72 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận thông báo khi mã quét không tra cứu được, để xử lý kịp thời. | Tra cứu sản phẩm yêu cầu một trong hai role. | Trung bình | 1 |
| US-73 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn quản lý tồn kho gắn với mã lô (`batch_code`), để theo dõi chi tiết từng đợt hàng nhập. | Quản lý mã lô hàng (`batch_code`). | Cao | 3 |
| US-74 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn ghi nhận ngày sản xuất (`manufacture_date`) trên dòng giao dịch được phép lập, để quản lý thông tin lô hàng. | Ghi nhận ngày sản xuất trên dòng giao dịch và tồn kho trong luồng nghiệp vụ được cấp cho cả hai role. | Trung bình | 2 |
| US-75 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn ghi nhận hạn sử dụng (`expiry_date`) trên dòng giao dịch được phép lập, để theo dõi và cảnh báo lô hàng. | Ghi nhận hạn sử dụng trên dòng giao dịch và tồn kho trong luồng nghiệp vụ được cấp cho cả hai role. | Cao | 2 |
| US-76 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn theo dõi số lượng tồn chính xác theo từng tổ hợp kho, sản phẩm và mã lô, để quản lý biến động lô hàng. | Theo dõi tồn kho chi tiết theo tổ hợp lô hàng. | Cao | 3 |
| US-77 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn nhận cảnh báo các lô hàng sắp đến hạn sử dụng, để có kế hoạch giải phóng hàng sớm. | Cảnh báo hàng cận hạn sử dụng. | Cao | 3 |
| US-78 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn nhận cảnh báo và ngăn xuất các lô hàng đã hết hạn sử dụng, để đảm bảo chất lượng hàng hóa xuất kho. | Cảnh báo và chặn xuất hàng hết hạn sử dụng. | Cao | 3 |
| US-79 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn tìm kiếm lô hàng theo mã lô, sản phẩm, kho hoặc hạn sử dụng, để tra cứu thông tin lô nhanh chóng. | Tra cứu lô hàng nâng cao. | Trung bình | 2 |
| US-80 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận đề xuất lô xuất theo FEFO qua API, để chọn lô phù hợp với hạn dùng. | API đề xuất FEFO được cấp cho cả hai role. | Cao | 5 |
| US-81 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn mở cửa sổ chatbot trợ lý AI, để bắt đầu tương tác hỏi đáp quy trình kho. | Mở giao diện chatbot AI trợ lý kho. | Thấp | 3 |
| US-82 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn gửi câu hỏi bằng ngôn ngữ tự nhiên cho chatbot, để yêu cầu giải đáp thắc mắc. | Nhập câu hỏi tự nhiên cho chatbot. | Thấp | 2 |
| US-83 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hệ thống chatbot AI tra cứu các đoạn văn bản tài liệu phù hợp trong cơ sở tri thức, để làm căn cứ trả lời câu hỏi. | Tra cứu vector RAG tri thức nội bộ. | Trung bình | 5 |
| US-84 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hệ thống chatbot AI sinh câu trả lời dựa trên các đoạn tài liệu tra cứu được, để cung cấp thông tin chuẩn xác cho người dùng. | Trả lời câu hỏi dựa trên ngữ cảnh tài liệu RAG. | Trung bình | 5 |
| US-85 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem trích dẫn nguồn tài liệu tham khảo dưới câu trả lời của AI, để xác minh độ tin cậy của thông tin. | Hiển thị nguồn trích dẫn tài liệu tham khảo. | Thấp | 2 |
| US-86 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hệ thống chatbot AI lưu lại nội dung câu hỏi và câu trả lời vào cơ sở dữ liệu, để quản lý lịch sử hội thoại người dùng. | Lưu lịch sử hội thoại theo `chat_sessions`/`chat_messages` trong SQLite của sis-rag. | Thấp | 2 |
| US-87 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hệ thống chatbot AI kiểm tra quyền của người dùng trước khi trích xuất tài liệu, để không tiết lộ tài liệu nội bộ vượt quá thẩm quyền. | Kiểm soát quyền truy cập tài liệu RAG. | Trung bình | 3 |
| US-88 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn hệ thống chatbot AI thông báo từ chối khi không tìm thấy tài liệu phù hợp, để tránh suy đoán hoặc bịa đặt thông tin sai. | Xử lý câu hỏi không có dữ liệu / từ chối bịa đặt. | Trung bình | 2 |
| US-89 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem trang Dashboard tổng quan, để nắm bắt nhanh toàn bộ số liệu kho hàng. | Xem Dashboard tổng quan kho hàng. | Cao | 5 |
| US-90 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem tổng số lượng sản phẩm đang có trong hệ thống, để quản lý quy mô danh mục hàng. | Thống kê số lượng sản phẩm ACTIVE. | Thấp | 1 |
| US-91 | ADMIN | Là một ADMIN, tôi muốn xem tổng giá trị tồn kho theo giá vốn hiện tại, để đánh giá quy mô tài sản trữ kho. | Thống kê tổng giá trị tồn kho. | Trung bình | 2 |
| US-92 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem thống kê các sản phẩm có tồn kho dưới ngưỡng tối thiểu, để chuẩn bị mua hàng bổ sung. | Thống kê hàng sắp hết dưới `min_stock`. | Cao | 2 |
| US-93 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem thống kê các sản phẩm có tồn kho vượt ngưỡng tối đa, để dự phòng rủi ro ứ đọng vốn. | Thống kê hàng vượt mức tồn `max_stock`. | Trung bình | 2 |
| US-94 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem thống kê số lượng lô và sản phẩm sắp hết hạn, để kịp thời xả hàng. | Thống kê hàng cận hạn sử dụng. | Cao | 2 |
| US-95 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem biểu đồ/thống kê tổng lượng nhập và xuất kho trong kỳ, để đánh giá lưu lượng hàng qua kho. | Thống kê tổng lượng nhập - xuất kho trong kỳ. | Trung bình | 3 |
| US-96 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem xếp hạng top sản phẩm có số lượng nhập/xuất lớn nhất, để biết các mặt hàng chủ lực. | Xếp hạng sản phẩm biến động nhiều nhất. | Trung bình | 2 |
| US-97 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn lọc dữ liệu Dashboard theo thời gian, kho hoặc danh mục, để xem số liệu kho chi tiết theo nhu cầu. | Bộ lọc dữ liệu Dashboard linh hoạt. | Trung bình | 3 |
| US-98 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xuất báo cáo Tồn kho (Tồn đầu + Nhập - Xuất ± Điều chỉnh = Tồn cuối), để đối soát tài sản kho hàng. | Báo cáo Tồn kho Nhập - Xuất - Tồn chi tiết. | Cao | 5 |
| US-99 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xuất báo cáo chi tiết các đợt nhập kho, để theo dõi chi phí và số lượng nhập theo nhà cung cấp. | Báo cáo chi tiết nhập kho. | Trung bình | 3 |
| US-100 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xuất báo cáo chi tiết các đợt xuất kho, để theo dõi sản lượng xuất theo từng loại xuất. | Báo cáo chi tiết xuất kho. | Trung bình | 3 |
| US-101 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem báo cáo biến động kho theo từng sản phẩm và mã phiếu, để kiểm soát chi tiết tăng giảm tồn kho. | Báo cáo chi tiết biến động kho. | Trung bình | 3 |
| US-102 | ADMIN / WAREHOUSE_STAFF | Là một ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xuất báo cáo chi tiết các lô hàng sắp hết hạn, để trình phương án xử lý hàng tồn. | Báo cáo danh sách hàng cận hạn. | Trung bình | 2 |
| US-103 | ADMIN | Là một ADMIN, tôi muốn xuất báo cáo chênh lệch sau kiểm kê, để đánh giá mức độ thất thoát hoặc sai lệch kho. | Báo cáo chênh lệch kiểm kê. | Trung bình | 3 |
| US-104 | ADMIN / WAREHOUSE_STAFF (stocktake-discrepancies: ADMIN only) | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lọc báo cáo thường theo thời gian; báo cáo chênh lệch kiểm kê chỉ dành cho `ADMIN`. | Bộ lọc thời gian theo các report type được cấp quyền. | Trung bình | 2 |
| US-105 | ADMIN / WAREHOUSE_STAFF (stocktake-discrepancies: ADMIN only) | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lọc báo cáo thường theo điều kiện; báo cáo chênh lệch kiểm kê chỉ dành cho `ADMIN`. | Bộ lọc điều kiện theo các report type được cấp quyền. | Trung bình | 3 |
| US-106 | ADMIN / WAREHOUSE_STAFF (stocktake-discrepancies: ADMIN only) | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất Excel cho báo cáo được phép truy cập; riêng chênh lệch kiểm kê chỉ `ADMIN` được xuất. | Xuất Excel cho report type được phép truy cập. | Trung bình | 3 |
| US-107 | ADMIN / WAREHOUSE_STAFF (stocktake-discrepancies: ADMIN only) | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất PDF cho báo cáo được phép truy cập; riêng chênh lệch kiểm kê chỉ `ADMIN` được xuất. | Xuất PDF cho report type được phép truy cập. | Trung bình | 3 |
| US-108 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lấy dữ liệu in phiếu nhập qua endpoint được cấp cho cả hai role, để lưu chứng từ kho. | Chức năng in dùng endpoint transaction print được cấp cho cả hai role. | Trung bình | 2 |
| US-109 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lấy dữ liệu in phiếu xuất qua endpoint được cấp cho cả hai role, để làm chứng từ bàn giao. | Chức năng in dùng endpoint transaction print được cấp cho cả hai role. | Trung bình | 2 |
| US-110 | ADMIN / WAREHOUSE_STAFF | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lấy dữ liệu phiếu kiểm kê qua endpoint print/detail được cấp cho cả hai role, để lưu kết quả kiểm kê. | Android gọi màn hình in dùng transaction print; API print/detail cho cả hai role. | Trung bình | 2 |
| US-111 | ADMIN / WAREHOUSE_STAFF (stocktake-discrepancies: ADMIN only) | Là `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất đủ dữ liệu cho báo cáo được phép truy cập, không bị giới hạn phân trang; báo cáo chênh lệch kiểm kê chỉ `ADMIN`. | Xuất toàn bộ dữ liệu theo bộ lọc cho report type được phép truy cập. | Trung bình | 3 |
| US-112 | Public (không auth) | Là client không cần xác thực, tôi muốn lấy danh sách kho đang hoạt động, để chọn kho trong bộ lọc và lập phiếu. | `GET /api/warehouses` không gắn authentication/role trong code hiện tại; không có CRUD kho. | Thấp | 1 |
| US-113 | ADMIN | Là một ADMIN, tôi muốn kích hoạt lại hoặc xóa vĩnh viễn bản ghi danh mục, sản phẩm và nhà cung cấp, để làm sạch dữ liệu không còn sử dụng. | Reactivate/Delete có kiểm tra ràng buộc lịch sử; thao tác xóa chỉ ADMIN. | Trung bình | 3 |
| US-114 | ADMIN / WAREHOUSE_STAFF | Là người dùng có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quản lý các phiên RAG của chính mình, để tạo, đổi tên, xem và xóa hội thoại. | CRUD phiên chat RAG theo `user_id`; xóa toàn bộ phiên do người dùng sở hữu. | Trung bình | 3 |
| US-115 | ADMIN | Là một ADMIN, tôi muốn tải lên, cập nhật và xóa tài liệu RAG cùng phân quyền truy cập tài liệu, để duy trì cơ sở tri thức nội bộ. | Quản trị PDF RAG, metadata, allowed roles và trạng thái tài liệu. | Cao | 5 |

---

## PHẦN 2: USER STORIES CHI TIẾT (US01-US115)

### I. PHÂN QUYỀN VÀ QUẢN LÝ NGƯỜI DÙNG

#### US-01: Đăng nhập
- **User Story:** Là người dùng chưa đăng nhập có tài khoản `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn đăng nhập bằng email và mật khẩu, để nhận phiên truy cập theo role tài khoản.
- **Acceptance Criteria:**
  - Nhập email và mật khẩu.
  - Truy vấn bảng `users` theo `email`. Nếu không tìm thấy, trả về lỗi "Sai email hoặc mật khẩu".
  - Kiểm tra `status = 'ACTIVE'`. Nếu `INACTIVE`, từ chối đăng nhập.
  - Xác minh mật khẩu nhập vào với `password_hash` bằng BCrypt.
  - Nếu `must_change_password = TRUE` và `temp_password_expires_at < NOW()`, báo mật khẩu tạm hết hạn.
  - Nếu `must_change_password = TRUE` và còn hạn, chỉ cấp token phạm vi `CHANGE_PASSWORD_ONLY`.
  - Nếu hợp lệ: Cập nhật `last_login_at`, sinh Access Token và Refresh Token, lưu vào `refresh_tokens`.
- **Hiện trạng code:** Đăng nhập thường thực hiện các bước xác thực, lưu refresh token và cập nhật `last_login_at`. Nếu `must_change_password = TRUE` thì luôn từ chối; chưa kiểm tra `temp_password_expires_at` và chưa có token scope `CHANGE_PASSWORD_ONLY`. Đây là gap cần xử lý, không phải hành vi hiện tại.
- **Database Impact:** `users` (update `last_login_at`), `refresh_tokens` (insert `user_id`, `refresh_token`, `expires_at`).

#### US-02: Đăng xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn đăng xuất khỏi hệ thống, để kết thúc phiên làm việc và bảo vệ tài khoản.
- **Acceptance Criteria:**
  - Người dùng nhấn nút Đăng xuất.
  - Hệ thống thu hồi Refresh Token hiện tại bằng cách đặt `revoked_at = NOW()`.
  - Từ chối mọi yêu cầu cấp lại Access Token từ token đã bị thu hồi.
- **Database Impact:** `refresh_tokens` (update `revoked_at = NOW()`).

#### US-03: Quản lý tài khoản
- **User Story:** `ADMIN` được xem danh sách, tạo và cập nhật tài khoản; cả `ADMIN` và `WAREHOUSE_STAFF` đều gọi được API đọc user theo ID khi có token hợp lệ.
- **Acceptance Criteria:**
  - Xem danh sách tài khoản, lọc theo `role` (`ADMIN`, `WAREHOUSE_STAFF`) và `status`.
  - Khi tạo mới: Nhập `full_name`, `email`, `phone`, `role` và `password`; hệ thống hash password bằng BCrypt.
  - Bắt lỗi trùng lặp ràng buộc UNIQUE của `email`.
  - Khóa tài khoản bằng cách đặt `status = 'INACTIVE'` và thu hồi toàn bộ Refresh Token active.
- **Database Impact:** `users` (insert/update `full_name`, `email`, `phone`, `role`, `status`, `password_hash`); khi đổi mật khẩu còn có `must_change_password`, `temp_password_expires_at`, `password_changed_at`. `refresh_tokens` chỉ bị revoke khi đổi password theo luồng hiện tại, không thấy revoke khi admin khóa user.
- **Hiện trạng code:** Tạo user nhận password từ request, lưu user ACTIVE; chưa sinh/gửi mật khẩu tạm. Cập nhật status không gọi revoke toàn bộ refresh token. `GET /api/auth/users` chỉ ADMIN, nhưng `GET /api/auth/users/{id}` hiện cho mọi token hợp lệ.
- **Hiện trạng code:** Danh sách user chỉ hỗ trợ `limit`/`offset`, chưa có filter theo `role`/`status`.

#### US-04: Phân quyền người dùng
- **User Story:** Là một `ADMIN`, tôi muốn gán vai trò `ADMIN` hoặc `WAREHOUSE_STAFF` cho tài khoản, để kiểm soát quyền hạn thao tác chức năng.
- **Acceptance Criteria:**
  - Gán vai trò `ADMIN` hoặc `WAREHOUSE_STAFF` cho user.
  - `ADMIN` được quản trị tài khoản, CRUD danh mục/sản phẩm/nhà cung cấp, duyệt/từ chối phiếu và duyệt/từ chối/áp dụng kiểm kê.
  - `WAREHOUSE_STAFF` được xem dữ liệu nghiệp vụ; tạo/sửa/gửi/hủy/xác nhận phiếu; thao tác kiểm kê thông thường; cập nhật reserved quantity.
  - Một số chức năng bị giới hạn riêng: sửa ngưỡng, valuation, báo cáo kiểm kê và quản trị tài liệu RAG chỉ ADMIN.
- **Database Impact:** `users` (update `role`).

#### US-05: Quản lý thông tin cá nhân
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem và cập nhật hồ sơ cá nhân (email, họ tên, số điện thoại), để đảm bảo thông tin liên hệ chính xác.
- **Acceptance Criteria:**
  - Người dùng xem trang cá nhân.
  - Cho phép tự cập nhật `email`, `full_name`, `phone`.
  - Không cho phép tự thay đổi `role` hoặc `status`.
- **Database Impact:** `users` (update `email`, `full_name`, `phone`, `updated_at`).

#### US-06: Đổi mật khẩu
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn thay đổi mật khẩu cá nhân, để tăng cường bảo mật cho tài khoản.
- **Acceptance Criteria:**
  - Nhập mật khẩu cũ và mật khẩu mới.
  - Xác minh mật khẩu cũ với `password_hash`.
  - Mã hóa mật khẩu mới bằng BCrypt và cập nhật `password_hash`.
  - Đặt `must_change_password = FALSE`, `temp_password_expires_at = NULL`, `password_changed_at = NOW()`.
  - Thu hồi toàn bộ Refresh Token cũ để buộc đăng nhập lại.
- **Database Impact:** `users` (update `password_hash`, `must_change_password`, `temp_password_expires_at`, `password_changed_at`), `refresh_tokens` (update `revoked_at`).
- **Hiện trạng code:** Đổi mật khẩu hash BCrypt, ghi `password_changed_at`, revoke refresh tokens; câu UPDATE hiện chưa reset `must_change_password` và `temp_password_expires_at`.

#### US-07: Kiểm soát truy cập
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống kiểm tra Token, trạng thái tài khoản và vai trò người dùng trước khi thực thi API, để đảm bảo an toàn bảo mật hệ thống.
- **Acceptance Criteria:**
  - Giải mã Access Token trên request header, lấy `user_id` và `role`.
  - Kiểm tra `users.status = 'ACTIVE'`.
  - Kiểm tra trạng thái `ACTIVE` trong JWT authentication và kiểm tra role tại các route yêu cầu role.
  - Refresh token phải hợp lệ, chưa hết hạn, chưa bị thu hồi; user `INACTIVE` không được refresh.
  - **Hiện trạng code:** Middleware không kiểm tra `must_change_password`; luồng login hiện từ chối mọi user có flag này, chưa có `PASSWORD_CHANGE_REQUIRED` restriction token.
  - Kiểm tra quyền thao tác API theo `role` (`ADMIN` / `WAREHOUSE_STAFF`). Trả 403 nếu không đủ quyền.
  - Cấp lại Access Token nếu Refresh Token còn hiệu lực (`revoked_at IS NULL` và `expires_at > NOW()`).
- **Database Impact:** `users` (read `status`, `role`), `refresh_tokens` (read `revoked_at`, `expires_at`).

---

### II. QUẢN LÝ DANH MỤC VÀ SẢN PHẨM

#### US-08: Thêm sản phẩm
- **User Story:** Là một `ADMIN`, tôi muốn thêm sản phẩm mới vào danh mục hệ thống, để quản lý thông tin hàng hóa kho.
- **Acceptance Criteria:**
  - Nhập SKU, Barcode, Tên sản phẩm, URL hình ảnh, Danh mục, Nhà cung cấp, Đơn vị tính, Giá vốn, Giá bán, Min stock, Max stock.
  - Hệ thống kiểm tra ràng buộc: `cost_price >= 0`, `sale_price >= 0`, `min_stock >= 0`, `max_stock >= min_stock`.
  - Danh mục (`category_id`) và Nhà cung cấp (`supplier_id`) phải ở trạng thái `is_active = TRUE`.
- **Database Impact:** `products` (insert các trường tương ứng).

#### US-09: Xem danh sách sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách các sản phẩm, để nắm được thông tin tổng quan hàng hóa.
- **Acceptance Criteria:**
  - Hiển thị danh sách sản phẩm gồm SKU, Barcode, Tên, Hình ảnh, Danh mục, Nhà cung cấp, Đơn vị tính, Giá và Trạng thái.
  - Hỗ trợ phân trang danh sách.
- **Database Impact:** `products JOIN categories JOIN suppliers`.

#### US-10: Xem chi tiết sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem thông tin chi tiết sản phẩm và tồn kho phân tán, để biết chính xác lượng tồn theo từng kho và từng lô.
- **Acceptance Criteria:**
  - Hiển thị đầy đủ thông tin thuộc tính sản phẩm.
  - Hiển thị bảng chi tiết tồn kho gồm: tên kho, mã lô, ngày sản xuất, hạn sử dụng, `stock_quantity`, `reserved_quantity`, `available_quantity`.
- **Database Impact:** `products`, `categories`, `suppliers`, `inventory`, `warehouses`.

#### US-11: Cập nhật sản phẩm
- **User Story:** Là một `ADMIN`, tôi muốn chỉnh sửa thông tin sản phẩm, để cập nhật dữ liệu hàng hóa mới nhất.
- **Acceptance Criteria:**
  - Sửa thông tin sản phẩm; request cập nhật có cả `minStock`, `maxStock`.
  - Kiểm tra giá không âm, `max_stock >= min_stock`.
  - Đảm bảo SKU và Barcode sau khi sửa không trùng với sản phẩm khác.
  - Tự động cập nhật `updated_at = NOW()`.
  - Ngoài `PUT /api/products/{id}`, API ngưỡng riêng `PATCH /api/products/{id}/thresholds` cũng tồn tại; cả hai thao tác ghi đều ADMIN-only.
- **Database Impact:** `products` (update thông tin).

#### US-12: Ngừng kinh doanh sản phẩm
- **User Story:** Là một `ADMIN`, tôi muốn đặt trạng thái ngừng kinh doanh cho sản phẩm, để không dùng sản phẩm trong giao dịch mới nhưng giữ nguyên lịch sử.
- **Acceptance Criteria:**
  - Đặt `is_active = FALSE` cho sản phẩm.
  - Cảnh báo nếu sản phẩm còn tồn kho hoặc còn phiếu dở dang.
  - Chặn chọn sản phẩm khi lập phiếu nhập/xuất/chuyển mới hoặc khi quét mã.
- **Database Impact:** `products` (update `is_active = FALSE`).

#### US-13: Tìm kiếm sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm sản phẩm theo từ khóa, để nhanh chóng định vị mặt hàng cần tra cứu.
- **Acceptance Criteria:**
  - Nhập từ khóa tìm kiếm.
  - Khai thác điều kiện `WHERE sku LIKE %kw% OR barcode LIKE %kw% OR product_name LIKE %kw%`.
- **Database Impact:** `products` (read).

#### US-14: Lọc và sắp xếp sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lọc và sắp xếp danh sách sản phẩm theo nhiều tiêu chí, để dễ dàng quản lý và phân tích.
- **Acceptance Criteria:**
  - Endpoint hiện nhận keyword, warehouse, category/categoryName, supplier/supplierName, isActive, khoảng giá và sortBy/sortDirection.
  - Chưa thấy lọc theo đơn vị tính hoặc mức tồn trong endpoint danh sách sản phẩm; các cảnh báo mức tồn có endpoint riêng.
  - Sắp xếp chỉ theo whitelist backend.
- **Database Impact:** `products`, `categories`, `suppliers`, `inventory`.

#### US-15: Kiểm tra trùng sản phẩm
- **User Story:** Là một `ADMIN`, tôi muốn hệ thống kiểm tra tính duy nhất của SKU và Barcode khi lưu sản phẩm, để tránh ghi nhận sản phẩm trùng lặp.
- **Acceptance Criteria:**
  - Kiểm tra SKU và Barcode trước khi INSERT/UPDATE.
  - Nếu SKU hoặc Barcode đã tồn tại trên sản phẩm khác, chặn lưu và báo lỗi cụ thể.
- **Database Impact:** `products` (read UNIQUE index).

#### US-16: Tạo mã vạch/QR
- **User Story:** Chưa có chức năng trong code nên chưa xác định được actor/role cho việc sinh mã vạch hoặc mã QR.
- **Acceptance Criteria:**
  - Lấy Barcode (nếu NULL thì dùng SKU) làm dữ liệu đầu vào.
  - Tầng ứng dụng tạo hình ảnh Mã vạch/QR. Không ghi dữ liệu vào DB.
- **Hiện trạng code:** Chưa tìm thấy chức năng sinh barcode/QR; Android hiện có scanner và form nhập barcode.
- **Database Impact:** `products` (read `sku`, `barcode`).

#### US-17: In mã vạch/QR
- **User Story:** Chưa có chức năng trong code nên chưa xác định được actor/role cho việc tạo và in nhãn mã vạch/QR.
- **Acceptance Criteria:**
  - Lấy SKU, Barcode và Tên sản phẩm.
  - Ứng dụng ghép hình ảnh mã vạch với Tên sản phẩm để tạo mẫu nhãn in và gửi tới máy in.
- **Hiện trạng code:** Chưa tìm thấy chức năng tạo/in nhãn barcode/QR; chức năng in hiện có dành cho phiếu giao dịch.
- **Database Impact:** `products` (read `sku`, `barcode`, `product_name`).

#### US-18: Thêm danh mục
- **User Story:** Là một `ADMIN`, tôi muốn thêm danh mục sản phẩm mới, để phân loại các mặt hàng trong kho.
- **Acceptance Criteria:**
  - Nhập `category_name` và `description`.
  - Mặc định đặt `is_active = TRUE`.
- **Database Impact:** `categories` (insert `category_name`, `description`, `is_active`).

#### US-19: Xem danh sách danh mục
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách tất cả các danh mục sản phẩm, để biết cấu trúc phân loại hàng hóa.
- **Acceptance Criteria:**
  - Hiển thị danh sách gồm mã danh mục, tên danh mục, mô tả và trạng thái hoạt động.
- **Database Impact:** `categories` (read).

#### US-20: Cập nhật danh mục
- **User Story:** Là một `ADMIN`, tôi muốn chỉnh sửa tên và mô tả của danh mục sản phẩm, để cập nhật thông tin phân loại.
- **Acceptance Criteria:**
  - Chỉnh sửa tên hoặc mô tả danh mục.
  - Tự động cập nhật `updated_at = NOW()`.
- **Database Impact:** `categories` (update `category_name`, `description`, `updated_at`).

#### US-21: Ngừng sử dụng danh mục
- **User Story:** Là một `ADMIN`, tôi muốn ngừng sử dụng một danh mục sản phẩm, để không dùng danh mục này cho sản phẩm mới.
- **Acceptance Criteria:**
  - Kiểm tra nếu còn sản phẩm active thuộc danh mục thì cảnh báo/từ chối.
  - Cập nhật `is_active = FALSE`.
  - Giữ nguyên liên kết với các sản phẩm cũ.
- **Database Impact:** `categories` (update `is_active = FALSE`), `products` (read).

#### US-22: Tìm kiếm danh mục
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm danh mục sản phẩm theo tên hoặc mô tả, để tra cứu danh mục nhanh chóng.
- **Acceptance Criteria:**
  - Nhập từ khóa tìm kiếm.
  - Thực hiện tìm kiếm `WHERE category_name LIKE %kw% OR description LIKE %kw%`.
- **Database Impact:** `categories` (read).

#### US-23: Thêm nhà cung cấp
- **User Story:** Là một `ADMIN`, tôi muốn thêm nhà cung cấp mới, để quản lý danh sách đối tác cung ứng hàng hóa.
- **Acceptance Criteria:**
  - Nhập `supplier_name`, `phone`, `email`, `address`.
  - Mặc định đặt `is_active = TRUE`.
- **Database Impact:** `suppliers` (insert `supplier_name`, `phone`, `email`, `address`, `is_active`).

#### US-24: Xem danh sách nhà cung cấp
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách nhà cung cấp, để theo dõi thông tin các đối tác.
- **Acceptance Criteria:**
  - Hiển thị mã, tên, số điện thoại, email, địa chỉ và trạng thái hợp tác.
- **Database Impact:** `suppliers` (read).

#### US-25: Xem chi tiết nhà cung cấp
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem chi tiết thông tin liên hệ và lịch sử giao dịch của nhà cung cấp, để đánh giá tình hình hợp tác.
- **Acceptance Criteria:**
  - Hiển thị thông tin liên hệ nhà cung cấp.
  - Hiển thị danh sách sản phẩm đang đính kèm nhà cung cấp.
  - Hiển thị danh sách các phiếu nhập kho liên quan.
- **Database Impact:** `suppliers JOIN products JOIN transactions`.

#### US-26: Cập nhật nhà cung cấp
- **User Story:** Là một `ADMIN`, tôi muốn chỉnh sửa thông tin nhà cung cấp, để cập nhật thông tin liên hệ mới nhất.
- **Acceptance Criteria:**
  - Cho phép sửa tên, sđt, email, địa chỉ.
  - Tự động cập nhật `updated_at = NOW()`.
- **Database Impact:** `suppliers` (update thông tin).

#### US-27: Ngừng hợp tác nhà cung cấp
- **User Story:** Là một `ADMIN`, tôi muốn ngừng hợp tác với nhà cung cấp, để không tạo giao dịch nhập kho mới nhưng giữ nguyên lịch sử.
- **Acceptance Criteria:**
  - Kiểm tra không còn phiếu nhập kho dở dang (`DRAFT`, `PENDING`, `APPROVED`) gắn với nhà cung cấp.
  - Cập nhật `is_active = FALSE`.
  - Giữ nguyên toàn bộ lịch sử các phiếu nhập cũ.
- **Database Impact:** `suppliers` (update `is_active = FALSE`), `transactions` (read).

#### US-28: Tìm kiếm nhà cung cấp
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm nhà cung cấp theo tên, số điện thoại hoặc email, để nhanh chóng tra cứu thông tin đối tác.
- **Acceptance Criteria:**
  - Nhập từ khóa tìm kiếm.
  - Thực hiện `WHERE supplier_name LIKE %kw% OR phone LIKE %kw% OR email LIKE %kw%`.
- **Database Impact:** `suppliers` (read).

---

### III. QUẢN LÝ TỒN KHO

#### US-29: Xem danh sách tồn kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem danh sách tồn kho theo từng tổ hợp kho, sản phẩm và lô, để quản lý lượng hàng hiện có trong kho.
- **Acceptance Criteria:**
  - Hiển thị danh sách gồm sản phẩm, kho, mã lô, tồn thực tế (`stock_quantity`) và số lượng khả dụng (`available_quantity`).
- **Database Impact:** `inventory JOIN products JOIN warehouses`.

#### US-30: Xem chi tiết tồn kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem chi tiết số lượng tồn, hàng giữ chỗ và hạn sử dụng của từng lô, để kiểm soát chính xác trạng thái lô hàng.
- **Acceptance Criteria:**
  - Hiển thị `stock_quantity`, `reserved_quantity`, `available_quantity`, `batch_code`, `manufacture_date`, `expiry_date`.
- **Database Impact:** `inventory JOIN products JOIN warehouses`.

#### US-31: Theo dõi hàng giữ chỗ
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` đều được gọi API xem/cập nhật `reserved_quantity`; Android hiện chỉ hiển thị thao tác cập nhật cho `ADMIN`.
- **Acceptance Criteria:**
  - Cập nhật `reserved_quantity` khi xử lý phiếu xuất.
  - Ràng buộc kiểm tra: `reserved_quantity >= 0` và `reserved_quantity <= stock_quantity`.
- **Hiện trạng code:** Backend cho phép cả hai role gọi endpoint cập nhật; Android UI hiện chỉ hiển thị thao tác này cho ADMIN.
- **Database Impact:** `inventory` (update `reserved_quantity`).

#### US-32: Tính số lượng khả dụng
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống tự động tính toán số lượng khả dụng của hàng hóa, để biết chính xác lượng hàng có thể bán/xuất.
- **Acceptance Criteria:**
  - Sử dụng cột sinh tự động `available_quantity = stock_quantity - reserved_quantity` (`STORED`).
- **Database Impact:** `inventory` (cột sinh `available_quantity`).

#### US-33: Thiết lập ngưỡng tồn kho
- **User Story:** Là một `ADMIN`, tôi muốn thiết lập `min_stock` và `max_stock` cho sản phẩm, để phục vụ cơ chế cảnh báo tự động.
- **Acceptance Criteria:**
  - ADMIN cập nhật `min_stock` và `max_stock` cho từng sản phẩm; ADMIN và WAREHOUSE_STAFF đều xem được danh sách ngưỡng.
  - Kiểm tra điều kiện `min_stock >= 0` và `max_stock >= min_stock`.
- **Database Impact:** `products` (update `min_stock`, `max_stock`).

#### US-34: Cảnh báo tồn kho thấp
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận danh sách sản phẩm có tồn kho dưới `min_stock`, để kịp thời lên kế hoạch nhập hàng.
- **Acceptance Criteria:**
  - Tổng hợp `SUM(stock_quantity)` theo sản phẩm ở mọi kho.
  - Đưa vào danh sách cảnh báo các sản phẩm có tổng tồn < `min_stock`.
- **Database Impact:** `inventory GROUP BY product_id JOIN products JOIN warehouses`.

#### US-35: Cảnh báo tồn kho vượt mức
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận danh sách sản phẩm có tồn kho vượt `max_stock`, để kịp thời giải phóng hàng tồn dư.
- **Acceptance Criteria:**
  - Tổng hợp `SUM(stock_quantity)` theo sản phẩm ở mọi kho.
  - Đưa vào danh sách cảnh báo các sản phẩm có tổng tồn > `max_stock`.
- **Database Impact:** `inventory GROUP BY product_id JOIN products JOIN warehouses`.

#### US-36: Xem sổ kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem sổ kho tổng hợp toàn bộ biến động nhập, xuất, chuyển và điều chỉnh, để kiểm tra lịch sử hàng hóa.
- **Acceptance Criteria:**
  - Truy vấn toàn bộ các giao dịch có `status = 'COMPLETED'`.
  - Hiển thị chi tiết biến động tăng/giảm số lượng tồn theo thời gian.
- **Database Impact:** `transactions JOIN transaction_details JOIN products JOIN warehouses`.

#### US-37: Tra cứu lịch sử biến động
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tra cứu lịch sử biến động tồn kho theo các tiêu chí lọc, để dễ dàng kiểm tra các giao dịch phát sinh.
- **Acceptance Criteria:**
  - Lọc theo Sản phẩm, Kho, Loại giao dịch, Khoảng thời gian, Trạng thái, Người thực hiện.
- **Database Impact:** `transactions JOIN transaction_details JOIN products JOIN users JOIN warehouses`.

#### US-38: Truy vết giao dịch tồn kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn truy vết chi tiết một phiếu giao dịch kho, để xác minh người lập, người duyệt và các mặt hàng liên quan.
- **Acceptance Criteria:**
  - Chọn mã phiếu để xem toàn bộ thông tin: loại giao dịch, người lập (`user_id`), người duyệt (`approved_by`), thời gian, trạng thái và các dòng chi tiết sản phẩm/lô.
- **Database Impact:** `transactions JOIN transaction_details JOIN users JOIN products`.

#### US-39: Tính giá trị tồn kho
- **User Story:** Là một `ADMIN`, tôi muốn xem tổng giá trị tồn kho theo giá vốn hiện tại, để đánh giá tài sản kho hàng.
- **Acceptance Criteria:**
  - Tính bằng công thức `SUM(stock_quantity * products.cost_price)`.
  - Endpoint chi tiết nhóm theo kho + sản phẩm; summary có tổng giá trị và tổng theo kho. Không nhóm chi tiết theo lô trong valuation hiện tại.
- **Database Impact:** `inventory JOIN products`.

---

### IV. QUẢN LÝ NHẬP, XUẤT VÀ KIỂM KÊ

#### US-40: Tạo phiếu nhập kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu nhập kho mới ở trạng thái Nháp (`DRAFT`), để bắt đầu quy trình nhập hàng.
- **Acceptance Criteria:**
  - Chọn kho nhập (`warehouse_id`), nhà cung cấp (`supplier_id`), nhập ghi chú.
  - Ghi nhận `transaction_type = 'IMPORT'`, `transaction_subtype = 'PURCHASE'`, `user_id = current_user`, `status = 'DRAFT'`.
- **Database Impact:** `transactions` (insert bản ghi phiếu).

#### US-41: Thêm sản phẩm vào phiếu nhập
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn thêm các dòng sản phẩm vào phiếu nhập kho, để kê khai danh sách hàng nhập.
- **Acceptance Criteria:**
  - Chọn sản phẩm, số lượng (`quantity > 0`), đơn giá (`unit_price >= 0`), mã lô (`batch_code`), NSX (`manufacture_date`), HSD (`expiry_date`).
  - Lưu thành từng dòng chi tiết trong phiếu nhập.
- **Database Impact:** `transaction_details` (insert các dòng phiếu), `products`.

#### US-42: Cập nhật phiếu nhập
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn chỉnh sửa thông tin phiếu nhập và các dòng hàng khi phiếu ở trạng thái `DRAFT`, để sửa đổi sai sót trước khi gửi duyệt.
- **Acceptance Criteria:**
  - Cho phép sửa thông tin chung và các dòng sản phẩm khi `status = 'DRAFT'`.
  - Chặn sửa khi phiếu đã duyệt hoặc hoàn tất.
- **Database Impact:** `transactions` (update), `transaction_details` (update/insert/delete).

#### US-43: Xem chi tiết phiếu nhập
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem chi tiết phiếu nhập kho, để nắm rõ thông tin nhập hàng và các dòng sản phẩm.
- **Acceptance Criteria:**
  - Hiển thị thông tin kho, nhà cung cấp, người lập, thời gian, trạng thái, ghi chú và danh sách dòng sản phẩm (SL, đơn giá, mã lô, NSX/HSD).
- **Database Impact:** `transactions`, `transaction_details`, `suppliers`, `users`, `products`, `warehouses`.

#### US-44: Gửi duyệt phiếu nhập
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn gửi phiếu nhập kho đi phê duyệt, để chờ ADMIN xác thực phiếu.
- **Acceptance Criteria:**
  - Kiểm tra phiếu có ít nhất 1 dòng sản phẩm.
  - Chuyển `status = 'PENDING'`, gán `submitted_at = NOW()`.
- **Database Impact:** `transactions` (update `status = 'PENDING'`, `submitted_at`).

#### US-45: Phê duyệt phiếu nhập
- **User Story:** Là một `ADMIN`, tôi muốn phê duyệt hoặc từ chối phiếu nhập kho, để kiểm soát tính chính xác của phiếu.
- **Acceptance Criteria:**
  - Đồng ý: Đặt `status = 'APPROVED'`, lưu `approved_by` và `approved_at = NOW()`.
  - Từ chối: Đặt `status = 'REJECTED'`, nhập `rejection_reason`, lưu `approved_by` và `approved_at = NOW()`.
  - Đảm bảo người lập không tự duyệt phiếu của mình.
- **Database Impact:** `transactions` (update `status`, `approved_by`, `approved_at`, `rejection_reason`), `users`.

#### US-46: Xác nhận nhập kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xác nhận thực nhập hàng vào kho sau khi phiếu được duyệt, để tự động tăng tồn kho.
- **Acceptance Criteria:**
  - Chỉ thực thi khi `status = 'APPROVED'`. Thực hiện trong 1 DB Transaction với `FOR UPDATE`.
  - Upsert bảng `inventory`: nếu có tổ hợp `(warehouse_id, product_id, batch_code)` thì `stock_quantity += quantity`, nếu chưa có thì `INSERT`.
  - Cập nhật phiếu `status = 'COMPLETED'`, `completed_at = NOW()`.
- **Database Impact:** `transactions` (update `status = 'COMPLETED'`), `transaction_details`, `inventory` (upsert `stock_quantity`).

#### US-47: Tính giá vốn bình quân
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống tự động tính lại giá vốn bình quân của sản phẩm khi hoàn tất nhập kho, để cập nhật chi phí giá vốn chuẩn xác.
- **Acceptance Criteria:**
  - Tính: $\text{cost\_mới} = \frac{\text{tồn\_cũ} \times \text{cost\_cũ} + \text{SL\_nhập} \times \text{đơn\_giá}}{\text{tồn\_cũ} + \text{SL\_nhập}}$.
  - Cập nhật `cost_mới` vào `products.cost_price`.
- **Database Impact:** `products` (update `cost_price`), `transaction_details`, `transactions`, `inventory`.

#### US-48: Xem lịch sử nhập kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tra cứu danh sách lịch sử các phiếu nhập kho, để theo dõi tiến độ nhập hàng.
- **Acceptance Criteria:**
  - Tra cứu danh sách phiếu `IMPORT` theo thời gian, nhà cung cấp, kho, sản phẩm, trạng thái hoặc người lập.
- **Database Impact:** `transactions`, `transaction_details`, `suppliers`, `products`, `warehouses`.

#### US-49: Tạo phiếu xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu xuất kho mới ở trạng thái `DRAFT`, để bắt đầu quy trình xuất hàng.
- **Acceptance Criteria:**
  - Chọn kho xuất (`warehouse_id`), nhập ghi chú.
  - Đặt `transaction_type = 'EXPORT'`, `user_id = current_user`, `status = 'DRAFT'`.
- **Database Impact:** `transactions` (insert).

#### US-50: Chọn loại xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn phân loại mục đích xuất kho (Bán hàng, Xuất hủy, Xuất nội bộ), để quản lý đúng nghiệp vụ xuất kho.
- **Acceptance Criteria:**
  - Chọn `transaction_subtype` là `'SALE'` (Xuất bán), `'DISPOSAL'` (Xuất hủy), hoặc `'INTERNAL'` (Xuất nội bộ).
- **Database Impact:** `transactions` (insert/update `transaction_subtype`).

#### US-51: Thêm sản phẩm vào phiếu xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn thêm sản phẩm và lô hàng vào phiếu xuất kho, để kê khai các mặt hàng xuất.
- **Acceptance Criteria:**
  - Chọn sản phẩm, số lượng xuất, đơn giá, mã lô.
  - Lưu thành các dòng chi tiết trong `transaction_details`.
- **Database Impact:** `transaction_details` (insert), `products`, `inventory`.

#### US-52: Kiểm tra tồn kho khi xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống kiểm tra số lượng khả dụng của lô hàng trước khi cho phép lập phiếu xuất, để tránh xuất quá số hàng hiện có.
- **Acceptance Criteria:**
  - Kiểm tra `inventory.available_quantity >= quantity` tại kho và lô đã chọn.
  - Nếu không đủ tồn khả dụng, chặn thao tác và báo lỗi thiếu hàng.
- **Database Impact:** `inventory` (read `available_quantity`), `products`, `transaction_details`.

#### US-53: Cập nhật phiếu xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn chỉnh sửa thông tin phiếu xuất kho khi phiếu chưa duyệt, để điều chỉnh thông tin sai sót.
- **Acceptance Criteria:**
  - Cho phép sửa phiếu và các dòng hàng khi `status = 'DRAFT'`.
  - Chặn sửa khi phiếu đã duyệt hoặc hoàn tất.
- **Database Impact:** `transactions` (update), `transaction_details` (update/insert/delete).

#### US-54: Gửi duyệt phiếu xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn gửi phiếu xuất kho đi phê duyệt, để ADMIN xác nhận yêu cầu xuất hàng.
- **Acceptance Criteria:**
  - Chuyển `status = 'PENDING'`, lưu `submitted_at = NOW()`.
  - Tăng `reserved_quantity` trong `inventory` để giữ chỗ hàng xuất.
- **Database Impact:** `transactions` (update `status`), `inventory` (update `reserved_quantity`).

#### US-55: Phê duyệt phiếu xuất
- **User Story:** Là một `ADMIN`, tôi muốn phê duyệt hoặc từ chối phiếu xuất kho, để xác thực lệnh xuất hàng.
- **Acceptance Criteria:**
  - Phê duyệt: Đặt `status = 'APPROVED'`, lưu `approved_by` và `approved_at = NOW()`.
  - Từ chối: Đặt `status = 'REJECTED'`, nhập lý do, giải phóng `reserved_quantity` đã giữ chỗ.
- **Database Impact:** `transactions` (update `status`, `approved_by`, `approved_at`), `inventory` (update `reserved_quantity`), `users`.

#### US-56: Xác nhận xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xác nhận thực xuất hàng khỏi kho, để tự động trừ tồn kho hệ thống.
- **Acceptance Criteria:**
  - Thực thi khi phiếu `status = 'APPROVED'`. Chạy trong 1 DB Transaction với `FOR UPDATE`.
  - Giảm `stock_quantity -= quantity` và `reserved_quantity -= quantity` trong `inventory`.
  - Cập nhật `status = 'COMPLETED'`, `completed_at = NOW()`.
- **Database Impact:** `transactions` (update `status = 'COMPLETED'`), `transaction_details`, `inventory` (update `stock_quantity`, `reserved_quantity`).

#### US-57: Hủy phiếu xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hủy phiếu xuất kho chưa hoàn tất, để giải phóng lượng hàng đã giữ chỗ.
- **Acceptance Criteria:**
  - Đặt `status = 'CANCELLED'`, `cancelled_at = NOW()`.
  - Hoàn trả lại `reserved_quantity` đã giữ chỗ trong `inventory`.
  - Nếu phiếu đã `COMPLETED`, không được hủy trực tiếp mà phải tạo phiếu `ADJUSTMENT` hoàn tác.
- **Database Impact:** `transactions` (update `status = 'CANCELLED'`), `transaction_details`, `inventory` (update `reserved_quantity`).

#### US-58: Xem lịch sử xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem và lọc danh sách lịch sử phiếu xuất kho, để theo dõi hoạt động xuất hàng.
- **Acceptance Criteria:**
  - Báo cáo `GET /api/reports/exports` yêu cầu JWT và hỗ trợ các bộ lọc báo cáo.
  - Chưa thấy endpoint danh sách phiếu xuất riêng dưới `/api/transactions`; báo cáo xuất hiện tập trung các phiếu đã hoàn tất.
- **Database Impact:** `transactions`, `transaction_details`, `users`, `products`, `warehouses`.

#### US-59: Tạo phiếu kiểm kê
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tạo phiếu kiểm kê mới cho một kho, để bắt đầu quá trình đếm hàng thực tế.
- **Acceptance Criteria:**
  - Chọn kho kiểm kê (`warehouse_id`).
  - Tạo bản ghi `transactions` với `transaction_type = 'STOCKTAKE'`, `transaction_subtype = 'COUNT'`, `status = 'DRAFT'`.
- **Database Impact:** `transactions`, `warehouses`, `users`.

#### US-60: Lập danh sách kiểm kê
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lập danh sách các sản phẩm/lô cần kiểm kê và chụp số tồn hệ thống, để làm căn cứ so sánh đối soát.
- **Acceptance Criteria:**
  - Thêm các sản phẩm/lô vào phiếu kiểm kê.
  - Tự động ghi nhận `system_quantity = inventory.stock_quantity` tại thời điểm tạo danh sách.
- **Database Impact:** `transaction_details` (insert `system_quantity`), `inventory`, `products`.

#### US-61: Nhập số lượng thực tế
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhập số lượng đếm thực tế (`actual_quantity`) cho từng dòng kiểm kê, để ghi nhận kết quả đếm hàng.
- **Acceptance Criteria:**
  - Cập nhật `actual_quantity` cho từng dòng kiểm kê (cho phép nhập bằng 0).
- **Database Impact:** `transaction_details` (update `actual_quantity`).

#### US-62: Tính chênh lệch tồn kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống tự động tính toán số lượng chênh lệch kiểm kê, để xác định lượng thừa thiếu.
- **Acceptance Criteria:**
  - Sử dụng cột sinh tự động `difference_quantity = actual_quantity - system_quantity` (`STORED`).
- **Database Impact:** `transaction_details` (cột sinh `difference_quantity`).

#### US-63: Xem kết quả kiểm kê
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem bảng tổng hợp kết quả kiểm kê, để đánh giá mức độ chênh lệch tồn kho.
- **Acceptance Criteria:**
  - Hiển thị bảng chi tiết gồm: Tồn hệ thống (`system_quantity`), Thực tế (`actual_quantity`), Chênh lệch (`difference_quantity`), Sản phẩm, Mã lô.
- **Database Impact:** `transactions`, `transaction_details`, `inventory`, `products`.

#### US-64: Xác nhận kết quả kiểm kê
- **User Story:** Là một `ADMIN`, tôi muốn phê duyệt kết quả kiểm kê kho, để xác nhận tính chính xác trước khi điều chỉnh tồn.
- **Acceptance Criteria:**
  - Duyệt: Đặt `status = 'APPROVED'`, lưu `approved_by`, `approved_at`.
  - Từ chối: Đặt `status = 'REJECTED'`, nhập lý do từ chối.
- **Database Impact:** `transactions` (update `status`, `approved_by`, `approved_at`), `users`.

#### US-65: Tạo phiếu điều chỉnh tồn kho
- **User Story:** Là một `ADMIN`, tôi muốn tự động tạo phiếu điều chỉnh (`ADJUSTMENT`) từ kết quả kiểm kê đã duyệt, để ghi nhận lý do chênh lệch.
- **Acceptance Criteria:**
  - Với các dòng có `difference_quantity != 0`, tạo phiếu `ADJUSTMENT`.
  - Chênh lệch > 0: `transaction_subtype = 'SURPLUS'`.
  - Chênh lệch < 0: `transaction_subtype = 'SHORTAGE'` hoặc `'DAMAGE'`.
  - Ghi `quantity = ABS(difference_quantity)`.
- **Database Impact:** `transactions` (insert), `transaction_details` (insert).

#### US-66: Cập nhật tồn kho sau kiểm kê
- **User Story:** Là một `ADMIN`, tôi muốn áp dụng kết quả kiểm kê đã duyệt để hệ thống cập nhật tồn kho theo chênh lệch, để đồng bộ số liệu với thực tế.
- **Acceptance Criteria:**
  - Thực hiện trong 1 DB Transaction.
  - Cộng/Trừ `inventory.stock_quantity` đúng bằng giá trị chênh lệch.
  - Đặt phiếu kiểm kê và phiếu điều chỉnh thành `status = 'COMPLETED'`.
- **Database Impact:** `transactions` (update `status = 'COMPLETED'`), `transaction_details`, `inventory` (update `stock_quantity`).

#### US-67: Xem lịch sử kiểm kê
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tra cứu danh sách các đợt kiểm kê và phiếu điều chỉnh liên quan, để theo dõi lịch sử đối soát kho.
- **Acceptance Criteria:**
  - Xem danh sách/chi tiết phiếu kiểm kê, người duyệt và trạng thái.
  - **Hiện trạng code:** Apply trả về ID các phiếu điều chỉnh được tạo; chưa thấy cột/liên kết bền vững cho phép truy ngược điều chỉnh từ phiếu kiểm kê sau đó.
- **Database Impact:** `transactions`, `transaction_details`, `users`, `inventory`.

---

### V. CHỨC NĂNG NÂNG CAO

#### US-68: Quét mã sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn dùng thiết bị quét mã để đọc SKU hoặc Barcode sản phẩm, để xác định nhanh sản phẩm trong hệ thống.
- **Acceptance Criteria:**
  - Quét chuỗi mã từ camera/máy quét.
  - Truy vấn `products WHERE barcode = ? OR sku = ?` và `is_active = TRUE`.
- **Database Impact:** `products` (read).

#### US-69: Tra cứu nhanh bằng mã
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem thông tin sản phẩm và tồn kho ngay sau khi quét mã, để nắm bắt nhanh tình trạng mặt hàng.
- **Acceptance Criteria:**
  - Hiển thị ngay thông tin sản phẩm, đơn giá và chi tiết lượng tồn theo từng kho/lô.
- **Database Impact:** `products JOIN inventory JOIN warehouses`.

#### US-70: Thêm sản phẩm vào phiếu bằng mã
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quét mã sản phẩm để thêm vào phiếu nhập/xuất đang lập, để tiết kiệm thời gian nhập liệu.
- **Acceptance Criteria:**
  - Quét mã sản phẩm.
  - Tự động thêm sản phẩm vào danh sách `transaction_details` của phiếu đang lập.
- **Database Impact:** `products`, `transactions`, `transaction_details` (insert).

#### US-71: Kiểm kê bằng mã
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quét mã sản phẩm trong quá trình kiểm kê và nhập số lượng đếm, để kiểm kê kho nhanh chóng và chính xác.
- **Acceptance Criteria:**
  - Quét mã sản phẩm/lô trong phiếu kiểm kê.
  - Hệ thống định vị dòng kiểm kê tương ứng để nhân viên nhập `actual_quantity`.
- **Database Impact:** `products`, `inventory`, `transactions`, `transaction_details` (update `actual_quantity`).

#### US-72: Xử lý mã không hợp lệ
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận thông báo rõ ràng khi quét mã không hợp lệ, để xử lý sự cố mã vạch kịp thời.
- **Acceptance Criteria:**
  - Thông báo lỗi khi mã không tồn tại trong hệ thống, không xác định được sản phẩm hoặc sản phẩm đã ngừng kinh doanh (`is_active = FALSE`).
- **Database Impact:** `products` (read).

#### US-73: Quản lý lô hàng
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quản lý tồn kho gắn với mã lô (`batch_code`), để theo dõi chi tiết từng đợt hàng nhập.
- **Acceptance Criteria:**
  - Ghi nhận `batch_code` trên bản ghi `inventory` và dòng giao dịch `transaction_details`.
  - Hàng không quản lý lô lưu `batch_code = ''`.
- **Database Impact:** `inventory` (`batch_code`), `transaction_details` (`batch_code`).

#### US-74: Ghi nhận ngày sản xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lưu ngày sản xuất (`manufacture_date`) của lô hàng, để quản lý nguồn gốc thời gian sản xuất.
- **Acceptance Criteria:**
  - Nhập và lưu `manufacture_date` trong tồn kho và các dòng giao dịch nhập/chuyển kho.
- **Database Impact:** `inventory` (`manufacture_date`), `transaction_details` (`manufacture_date`).

#### US-75: Ghi nhận hạn sử dụng
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lưu hạn sử dụng (`expiry_date`) của lô hàng, để theo dõi và cảnh báo hàng cận hạn/hết hạn.
- **Acceptance Criteria:**
  - Nhập và lưu `expiry_date` trong tồn kho và các dòng giao dịch.
- **Database Impact:** `inventory` (`expiry_date`), `transaction_details` (`expiry_date`).

#### US-76: Theo dõi số lượng theo lô
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn theo dõi số lượng tồn chính xác theo từng tổ hợp kho, sản phẩm và mã lô, để quản lý biến động lô hàng.
- **Acceptance Criteria:**
  - Cập nhật chính xác `stock_quantity` của đúng kho, sản phẩm và `batch_code` khi nhập/xuất/chuyển.
- **Database Impact:** `inventory` (update `stock_quantity` theo UNIQUE key `uq_inventory_batch`).

#### US-77: Cảnh báo hàng cận hạn
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận cảnh báo các lô hàng sắp đến hạn sử dụng, để có kế hoạch giải phóng hàng sớm.
- **Acceptance Criteria:**
  - Sử dụng API `GET /api/inventory/expiry-alerts`.
  - Lọc các lô có `stock_quantity > 0`, `expiry_date` khác null và `expiry_date <= hôm nay + daysThreshold`.
  - Trả `alertLevel` hiện tại theo ngưỡng 7/30 ngày: `CRITICAL`, `WARNING`, `INFO`; ngày quá hạn cũng nằm trong kết quả.
- **Hiện trạng code:** `nearExpiryDays` đang là giá trị 30 hardcode trong `InventoryService`, chưa đọc từ `application.conf`.
- **Hiện trạng code cần lưu ý:** Truy vấn expiry alerts chưa lọc `warehouses.is_active` hoặc `products.is_active`; không mô tả rằng các bản ghi đó bị loại.
- **Database Impact:** `inventory JOIN products JOIN warehouses`.

#### US-78: Cảnh báo hàng hết hạn
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn nhận cảnh báo và ngăn xuất các lô hàng đã hết hạn sử dụng, để đảm bảo chất lượng hàng hóa xuất kho.
- **Acceptance Criteria:**
  - Phát hiện các lô có `stock_quantity > 0` và `expiry_date < CURDATE()`.
  - Chặn xuất lô hết hạn, ngoại trừ xuất hủy (`DISPOSAL`), khi tạo hoặc cập nhật nháp xuất.
- **Hiện trạng code:** Kiểm tra hạn chạy ở create/update export draft; cần test riêng nếu yêu cầu chặn lại lần nữa lúc hoàn tất phiếu.
- **Database Impact:** `inventory JOIN products JOIN warehouses`.

#### US-79: Tra cứu lô hàng
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn tìm kiếm lô hàng theo mã lô, sản phẩm, kho hoặc hạn sử dụng, để tra cứu thông tin lô nhanh chóng.
- **Acceptance Criteria:**
  - Lọc và tìm kiếm theo `batch_code`, `product_name`, `warehouse_id`, khoảng `manufacture_date`, `expiry_date`.
- **Database Impact:** `inventory`, `transaction_details`, `products`, `warehouses`.

#### US-80: Hỗ trợ chọn lô xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống đề xuất lô hàng xuất kho theo quy tắc FEFO (Hạn gần nhất xuất trước), để tối ưu hóa quản lý hạn dùng.
- **Acceptance Criteria:**
  - Sử dụng API `GET /api/inventory/recommend-fefo`.
  - Sắp xếp các lô còn tồn của sản phẩm theo `expiry_date ASC`.
  - Gợi ý chọn các lô còn hạn dùng và có `available_quantity > 0`.
  - Không gợi ý lô đã hết hạn; quyền gọi endpoint cho cả hai role.
- **Database Impact:** `inventory`, `transaction_details`, `products`.

#### US-81: Mở giao diện chatbot
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn mở cửa sổ chatbot trợ lý AI, để bắt đầu tương tác hỏi đáp quy trình kho.
- **Acceptance Criteria:**
  - Hiển thị khung chat trên giao diện.
  - Tải lịch sử hội thoại cũ nếu có theo `session_id`.
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag` (đọc lịch sử theo user/session).

#### US-82: Nhập câu hỏi
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn gửi câu hỏi bằng ngôn ngữ tự nhiên cho chatbot, để yêu cầu giải đáp thắc mắc.
- **Acceptance Criteria:**
  - Nhận câu hỏi và `session_id`; `user_id`/role được lấy từ access token ở backend, không tin giá trị do client tự gửi.
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag`.

#### US-83: Tra cứu tài liệu nội bộ
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống chatbot AI tra cứu các đoạn văn bản tài liệu phù hợp trong cơ sở tri thức, để làm căn cứ trả lời câu hỏi.
- **Acceptance Criteria:**
  - Tạo embedding câu hỏi qua Gemini; kết hợp tìm kiếm semantic bằng `sqlite-vec` với tìm kiếm từ khóa, rồi hợp nhất thứ hạng các đoạn.
  - Chỉ lấy tài liệu đang active và được `allowed_roles` cho role hiện tại truy cập.
- **Database Impact:** `knowledge_documents`, `document_chunks`, `chunk_vectors` và chỉ mục tìm kiếm toàn văn trong SQLite của `sis-rag` (read).

#### US-84: Trả lời dựa trên tài liệu
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống chatbot AI sinh câu trả lời dựa trên các đoạn tài liệu tra cứu được, để cung cấp thông tin chuẩn xác cho người dùng.
- **Acceptance Criteria:**
  - Đưa các đoạn truy xuất và lịch sử hội thoại của phiên vào ngữ cảnh sinh câu trả lời.
  - Chatbot không thực hiện giao dịch thay đổi MySQL nghiệp vụ.
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag`; đọc các đoạn tài liệu truy xuất.

#### US-85: Hiển thị nguồn tham khảo
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem trích dẫn nguồn tài liệu tham khảo dưới câu trả lời của AI, để xác minh độ tin cậy của thông tin.
- **Acceptance Criteria:**
  - Response hiện trả nguồn gồm `documentId`, `fileName`, `pageNumber`, `chunkId` và `distance`; không trả `title` hoặc nội dung excerpt trong citation DTO.
- **Database Impact:** `knowledge_documents`, `document_chunks`, `chunk_vectors` trong SQLite của `sis-rag` (read).

#### US-86: Lưu lịch sử hội thoại
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống chatbot AI lưu lại nội dung câu hỏi và câu trả lời vào cơ sở dữ liệu, để quản lý lịch sử hội thoại người dùng.
- **Acceptance Criteria:**
  - Lưu user/assistant messages và nguồn tham khảo gắn với phiên của user hiện tại.
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag`; không lưu chat history trong `knowledge_documents`.

#### US-87: Kiểm soát quyền truy cập tài liệu
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống chatbot AI kiểm tra quyền của người dùng trước khi trích xuất tài liệu, để không tiết lộ tài liệu nội bộ vượt quá thẩm quyền.
- **Acceptance Criteria:**
  - Backend lấy role từ JWT. Tìm kiếm chỉ dùng tài liệu active mà `allowed_roles` cho phép; ADMIN có thể đọc mọi tài liệu.
- **Database Impact:** `allowed_roles` trong `knowledge_documents` và bảng `chat_sessions` của SQLite `sis-rag`.

#### US-88: Xử lý câu hỏi không có dữ liệu
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn hệ thống chatbot AI thông báo từ chối khi không tìm thấy tài liệu phù hợp, để tránh suy đoán hoặc bịa đặt thông tin sai.
- **Acceptance Criteria:**
  - Khi không có đoạn truy xuất, `GeminiService` trả thông báo: "Không tìm thấy thông tin phù hợp trong tài liệu kho được cấp quyền để trả lời câu hỏi này."
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag`; không có dữ liệu MySQL nghiệp vụ bị thay đổi.

---

### VI. BÁO CÁO VÀ THỐNG KÊ

#### US-89: Xem Dashboard
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem trang Dashboard tổng quan, để nắm bắt nhanh toàn bộ số liệu kho hàng.
- **Acceptance Criteria:**
  - Hiển thị tổng quan tồn kho, nhập/xuất, hàng cận hạn, hàng sắp hết và sản phẩm biến động.
- **Database Impact:** `products`, `inventory`, `transactions`, `transaction_details`.

#### US-90: Thống kê số lượng sản phẩm
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem tổng số lượng sản phẩm đang có trong hệ thống, để quản lý quy mô danh mục hàng.
- **Acceptance Criteria:**
  - Đếm tổng số bản ghi sản phẩm có `is_active = TRUE`.
- **Database Impact:** `products` (COUNT).

#### US-91: Thống kê giá trị tồn kho
- **User Story:** Là một `ADMIN`, tôi muốn xem tổng giá trị tồn kho theo giá vốn hiện tại, để đánh giá quy mô tài sản trữ kho.
- **Acceptance Criteria:**
  - Tính tổng `SUM(stock_quantity * cost_price)` từ bảng `inventory` và `products`.
- **Database Impact:** `inventory JOIN products`.

#### US-92: Thống kê hàng sắp hết
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem thống kê các sản phẩm có tồn kho dưới ngưỡng tối thiểu, để chuẩn bị mua hàng bổ sung.
- **Acceptance Criteria:**
  - Thống kê danh sách sản phẩm có tổng tồn < `min_stock`.
- **Database Impact:** `inventory`, `products`, `warehouses`.

#### US-93: Thống kê hàng vượt mức tồn
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem thống kê các sản phẩm có tồn kho vượt ngưỡng tối đa, để dự phòng rủi ro ứ đọng vốn.
- **Acceptance Criteria:**
  - Thống kê danh sách sản phẩm có tổng tồn > `max_stock`.
- **Database Impact:** `inventory`, `products`, `warehouses`.

#### US-94: Thống kê hàng cận hạn
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem thống kê số lượng lô và sản phẩm sắp hết hạn, để kịp thời xả hàng.
- **Acceptance Criteria:**
  - Thống kê tổng số lô và số lượng sản phẩm có `expiry_date` nằm trong khoảng cận hạn.
- **Database Impact:** `inventory`, `products`, `warehouses`.

#### US-95: Thống kê nhập – xuất
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem biểu đồ/thống kê tổng lượng nhập và xuất kho trong kỳ, để đánh giá lưu lượng hàng qua kho.
- **Acceptance Criteria:**
  - Tổng hợp số phiếu và tổng số lượng hàng nhập/xuất theo khoảng thời gian từ các phiếu `COMPLETED`.
- **Database Impact:** `transactions JOIN transaction_details JOIN products`.

#### US-96: Thống kê sản phẩm biến động nhiều
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem xếp hạng top sản phẩm có số lượng nhập/xuất lớn nhất, để biết các mặt hàng chủ lực.
- **Acceptance Criteria:**
  - Tổng hợp `SUM(quantity)` theo `product_id`, sắp xếp `ORDER BY DESC LIMIT N`.
- **Database Impact:** `transactions JOIN transaction_details JOIN products`.

#### US-97: Lọc dữ liệu Dashboard
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn lọc dữ liệu Dashboard theo thời gian, kho hoặc danh mục, để xem số liệu kho chi tiết theo nhu cầu.
- **Acceptance Criteria:**
  - Cho phép chọn bộ lọc: Khoảng thời gian, Kho nhập/xuất, Danh mục sản phẩm.
  - Cập nhật lại toàn bộ các chỉ số thống kê trên Dashboard theo bộ lọc.
- **Database Impact:** `transactions`, `transaction_details`, `inventory`, `products`, `categories`, `warehouses`.

#### US-98: Báo cáo tồn kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất báo cáo Tồn kho (Tồn đầu + Nhập - Xuất ± Điều chỉnh = Tồn cuối), để đối soát tài sản kho hàng.
- **Acceptance Criteria:**
  - Tính tồn đầu kỳ từ các phiếu `COMPLETED` trước ngày bắt đầu.
  - Thống kê chi tiết lượng Nhập, Xuất, Điều chỉnh trong kỳ và Tồn cuối kỳ.
- **Database Impact:** `transactions`, `transaction_details`, `inventory`, `products`.

#### US-99: Báo cáo nhập kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất báo cáo chi tiết các đợt nhập kho, để theo dõi chi phí và số lượng nhập theo nhà cung cấp.
- **Acceptance Criteria:**
  - Tổng hợp danh sách phiếu nhập `COMPLETED`, sản phẩm, số lượng, đơn giá, thành tiền, nhà cung cấp.
- **Database Impact:** `transactions`, `transaction_details`, `suppliers`, `products`.

#### US-100: Báo cáo xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất báo cáo chi tiết các đợt xuất kho, để theo dõi sản lượng xuất theo từng loại xuất.
- **Acceptance Criteria:**
  - Tổng hợp phiếu xuất `COMPLETED` theo sản phẩm, số lượng, đơn giá xuất, thành tiền và loại xuất (Bán/Hủy/Nội bộ).
- **Database Impact:** `transactions`, `transaction_details`, `products`.

#### US-101: Báo cáo biến động kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xem báo cáo biến động kho theo từng sản phẩm và mã phiếu, để kiểm soát chi tiết tăng giảm tồn kho.
- **Acceptance Criteria:**
  - Thống kê chi tiết các giao dịch làm tăng/giảm tồn kho của từng sản phẩm tại từng kho.
- **Database Impact:** `transactions`, `transaction_details`, `inventory`, `products`.

#### US-102: Báo cáo hàng cận hạn
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn xuất báo cáo chi tiết các lô hàng sắp hết hạn, để trình phương án xử lý hàng tồn.
- **Acceptance Criteria:**
  - Liệt kê mã lô, tên sản phẩm, kho, hạn sử dụng và số lượng còn tồn kho.
- **Database Impact:** `inventory`, `products`, `warehouses`.

#### US-103: Báo cáo chênh lệch kiểm kê
- **User Story:** Là một `ADMIN`, tôi muốn xuất báo cáo chênh lệch sau kiểm kê, để đánh giá mức độ thất thoát hoặc sai lệch kho.
- **Acceptance Criteria:**
  - Tổng hợp số tồn hệ thống, tồn thực tế, chênh lệch, người duyệt và mã phiếu điều chỉnh tương ứng.
- **Database Impact:** `transactions`, `transaction_details`, `users`, `inventory`.

#### US-104: Lọc báo cáo theo thời gian
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` lọc được báo cáo thường theo thời gian; báo cáo chênh lệch kiểm kê chỉ cho `ADMIN`.
- **Acceptance Criteria:**
  - Cho phép chọn Từ ngày - Đến ngày. Lọc theo mốc `completed_at` của giao dịch.
- **Database Impact:** `transactions`, `transaction_details`.

#### US-105: Lọc báo cáo theo điều kiện
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` lọc được báo cáo thường theo điều kiện; báo cáo chênh lệch kiểm kê chỉ cho `ADMIN`.
- **Acceptance Criteria:**
  - Cho phép chọn kết hợp nhiều điều kiện lọc `WHERE` trong câu truy vấn báo cáo.
- **Database Impact:** `transactions`, `transaction_details`, `products`, `categories`, `suppliers`, `users`, `warehouses`.

#### US-106: Xuất báo cáo Excel
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` xuất được Excel cho báo cáo được phép truy cập; riêng báo cáo chênh lệch kiểm kê chỉ `ADMIN` được xuất.
- **Acceptance Criteria:**
  - Ứng dụng tạo file Excel chứa đầy đủ các dòng dữ liệu thỏa mãn bộ lọc.
- **Database Impact:** Các bảng liên quan theo từng loại báo cáo.

#### US-107: Xuất báo cáo PDF
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` xuất được PDF cho báo cáo được phép truy cập; riêng báo cáo chênh lệch kiểm kê chỉ `ADMIN` được xuất.
- **Acceptance Criteria:**
  - Tạo file PDF bao gồm tiêu đề, thời gian xuất, người xuất, bộ lọc áp dụng và bảng dữ liệu.
- **Database Impact:** Các bảng liên quan theo từng loại báo cáo.

#### US-108: In phiếu nhập kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn in mẫu phiếu nhập kho, để lưu trữ chứng từ kho.
- **Acceptance Criteria:**
  - Tạo mẫu in chuẩn gồm: Mã phiếu, Kho nhập, Nhà cung cấp, Người lập, Người duyệt, Chi tiết hàng (STT, Tên, Lô, HSD, SL, Đơn giá, Thành tiền) và Chữ ký.
- **Database Impact:** `transactions`, `transaction_details`, `products`, `suppliers`, `users`, `warehouses`.

#### US-109: In phiếu xuất kho
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn in mẫu phiếu xuất kho, để làm chứng từ bàn giao hàng xuất kho.
- **Acceptance Criteria:**
  - Tạo mẫu in chuẩn gồm: Mã phiếu, Loại xuất, Kho xuất, Người lập, Người duyệt, Chi tiết hàng xuất và Chữ ký xác nhận giao nhận.
- **Database Impact:** `transactions`, `transaction_details`, `products`, `users`, `warehouses`.

#### US-110: In phiếu kiểm kê
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn in phiếu kiểm kê kho, để lưu kết quả kiểm kê.
- **Acceptance Criteria:**
  - Tạo mẫu in gồm: Mã phiếu, Kho kiểm, Ngày kiểm, Chi tiết (Tồn hệ thống, Tồn thực tế, Chênh lệch) và Chữ ký hội đồng kiểm kê.
- **Database Impact:** `transactions`, `transaction_details`, `products`, `users`, `warehouses`.

#### US-111: Xuất dữ liệu theo bộ lọc
- **User Story:** `ADMIN` và `WAREHOUSE_STAFF` xuất đủ dữ liệu cho báo cáo được phép truy cập; báo cáo chênh lệch kiểm kê chỉ `ADMIN` được xuất.
- **Acceptance Criteria:**
  - Thực hiện truy vấn lấy tất cả bản ghi thỏa điều kiện lọc (loại bỏ `LIMIT`/`OFFSET` phân trang của giao diện).
- **Database Impact:** Các bảng liên quan theo từng loại báo cáo.

#### US-112: Danh sách kho cho dropdown
- **User Story:** Là client không cần xác thực, tôi muốn lấy danh sách kho đang hoạt động, để chọn kho trong bộ lọc và lập phiếu.
- **Acceptance Criteria:**
  - API `GET /api/warehouses` chỉ trả kho có `warehouses.is_active = TRUE`.
  - Response đủ `warehouseId`, `warehouseName`, `location`.
  - Đây là API dropdown; không triển khai CRUD kho trong backlog hiện tại.
- **Hiện trạng code:** Route hiện không gắn authentication/role; comment trong route có nói về hai role nhưng không có middleware thực thi.
- **Database Impact:** `warehouses` (read).

#### US-113: Reactivate và xóa dữ liệu danh mục
- **User Story:** Là một `ADMIN`, tôi muốn kích hoạt lại hoặc xóa vĩnh viễn danh mục, sản phẩm và nhà cung cấp, để quản lý dữ liệu không còn sử dụng.
- **Acceptance Criteria:**
  - Các endpoint reactivate/deactivate/delete đều yêu cầu role `ADMIN`.
  - Khi xóa bản ghi, hệ thống xử lý ràng buộc khóa ngoại và không để mất lịch sử phiếu giao dịch.
  - Danh mục/sản phẩm/nhà cung cấp đang được tham chiếu phải theo chính sách bảo toàn dữ liệu hoặc `is_active = FALSE`, không xóa thừa ngoài nghiệp vụ.
- **Database Impact:** `categories`, `products`, `suppliers`, `inventory`, `transactions`.

#### US-114: Quản lý phiên chat RAG
- **User Story:** Là một `ADMIN` hoặc `WAREHOUSE_STAFF`, tôi muốn quản lý các phiên chat RAG của chính mình, để tạo, đổi tên, xem, xóa từng phiên hoặc xóa toàn bộ.
- **Acceptance Criteria:**
  - Hỗ trợ danh sách, tạo, xem chi tiết, đổi tên và xóa phiên chat qua `/api/rag/sessions`.
  - Người dùng chỉ truy cập phiên chat của chính mình.
  - Tên phiên hợp lệ, từ 1 đến 80 ký tự; ID không hợp lệ trả lỗi 400.
- **Database Impact:** `chat_sessions`, `chat_messages` trong SQLite của `sis-rag`.

#### US-115: Quản trị tài liệu RAG
- **User Story:** Là một `ADMIN`, tôi muốn tải lên, xem, cập nhật và xóa tài liệu RAG, để duy trì cơ sở tri thức nội bộ đúng phân quyền.
- **Acceptance Criteria:**
  - Chỉ `ADMIN` được upload, thay nội dung, cập nhật metadata và xóa tài liệu.
  - Tài liệu upload là PDF; có thể cấu hình `allowedRoles`, `category`, `title`.
  - `ADMIN` và `WAREHOUSE_STAFF` chỉ xem tài liệu được phép theo role.
  - Câu hỏi RAG bị trống hoặc tài liệu không hợp lệ phải trả lỗi rõ ràng.
- **Database Impact:** `knowledge_documents`, `document_chunks`, `chunk_vectors` và chỉ mục toàn văn trong SQLite của `sis-rag`; file PDF trong thư mục upload cấu hình.