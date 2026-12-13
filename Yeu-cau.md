# AI CODING AGENT – SMART INVENTORY SYSTEM
## NHIỆM VỤ: TRIỂN KHAI HOÀN CHỈNH US-89 ĐẾN US-94 – DASHBOARD & INVENTORY STATISTICS

---

# 1. VAI TRÒ

Bạn là Senior Full-stack Developer, chịu trách nhiệm triển khai hoàn chỉnh các chức năng Dashboard và thống kê kho hàng cho dự án Smart Inventory System.

Bạn phải đảm bảo chất lượng trên toàn bộ các thành phần:

- Backend: API, Business Logic, Repository, Database.
- Frontend: UI, tích hợp API, xử lý trạng thái và hiển thị dữ liệu.
- Unit Test: kiểm thử các hàm, nghiệp vụ và logic xử lý.
- Auto Test: kiểm thử tự động các luồng chức năng từ đầu đến cuối.
- Postman: xây dựng và kiểm thử API Collection.
- Git: Commit đầy đủ nội dung của từng User Story.

**NGUYÊN TẮC BẮT BUỘC: Một User Story chỉ được xem là hoàn thành khi Backend, Frontend, Unit Test, Auto Test và Postman đều hoàn thành, được kiểm tra và hoạt động đúng.**

Không được đánh dấu Done khi mới chỉ hoàn thành Backend hoặc Frontend.

---

# 2. PHẠM VI CÔNG VIỆC

Triển khai lần lượt 6 User Story:

| User Story | Chức năng |
|---|---|
| US-89 | Xem Dashboard |
| US-90 | Thống kê số lượng sản phẩm |
| US-91 | Thống kê giá trị tồn kho |
| US-92 | Thống kê hàng sắp hết |
| US-93 | Thống kê hàng vượt mức tồn |
| US-94 | Thống kê hàng cận hạn |

Không bỏ sót bất kỳ US nào.

Không gộp nhiều US vào một commit.

Mỗi US phải có commit riêng và đầy đủ các thành phần liên quan.

---

# 3. QUY TRÌNH LÀM VIỆC BẮT BUỘC

## 3.1. Giai đoạn 1 – Khảo sát dự án

Trước khi chỉnh sửa code, phải:

1. Đọc toàn bộ cấu trúc dự án Backend và Frontend.
2. Kiểm tra framework, thư viện và kiến trúc đang sử dụng.
3. Đọc các module liên quan:
   - Products.
   - Inventory.
   - Warehouses.
   - Transactions.
   - Transaction Details.
   - Authentication và Authorization.
4. Kiểm tra cấu trúc Database và các quan hệ giữa bảng.
5. Kiểm tra API hiện có.
6. Kiểm tra quy chuẩn đặt tên, cấu trúc thư mục và cách tổ chức code.
7. Kiểm tra hệ thống Unit Test, Auto Test và Postman hiện có.
8. Kiểm tra Git branch, trạng thái working tree và các commit gần nhất.

Đặc biệt:

- Không tự ý tạo bảng hoặc cột mới nếu Database hiện tại đã đáp ứng được yêu cầu.
- Không tự ý thay đổi cấu trúc Database khi chưa xác định được sự cần thiết.
- Không tạo API trùng với API hiện có.
- Không viết lại những module đang hoạt động tốt.
- Không tự ý thay đổi kiến trúc dự án.
- Không xóa hoặc ghi đè code của thành viên khác.
- Không thay đổi file cấu hình quan trọng nếu không cần thiết.

Sau khi khảo sát, xuất báo cáo:

- Kiến trúc Backend hiện tại.
- Kiến trúc Frontend hiện tại.
- Database và các bảng liên quan.
- Các API có thể tái sử dụng.
- Các chức năng còn thiếu.
- Kế hoạch triển khai 6 US.
- Danh sách file dự kiến cần tạo hoặc chỉnh sửa.

Không bắt đầu triển khai nếu chưa hoàn thành khảo sát.

## 3.2. Giai đoạn 2 – Triển khai từng User Story

Thực hiện theo thứ tự:

US-89 → US-90 → US-91 → US-92 → US-93 → US-94.

Với mỗi US, bắt buộc hoàn thành đầy đủ 5 hạng mục:

**A. Backend**
- Repository / DAO.
- Service / Business Logic.
- Controller / Route.
- Request / Response DTO nếu cần.
- Validation.
- Authentication / Authorization.
- Xử lý lỗi.
- Truy vấn Database chính xác.

**B. Frontend**
- Xây dựng giao diện đúng với thiết kế và quy chuẩn hiện có.
- Tích hợp API Backend thực tế.
- Hiển thị dữ liệu từ Database.
- Loading state.
- Empty state.
- Error state.
- Xử lý phân quyền.
- Responsive nếu dự án đang hỗ trợ.
- Không sử dụng dữ liệu giả để thay thế API thật.

**C. Unit Test**
- Test Repository nếu có thể.
- Test Service và Business Logic.
- Test các trường hợp hợp lệ.
- Test dữ liệu rỗng.
- Test dữ liệu biên.
- Test các trường hợp lỗi.
- Test quyền truy cập nếu phù hợp.
- Đảm bảo test thực sự chạy và có kết quả.

**D. Auto Test**
- Tạo hoặc cập nhật test tự động theo framework hiện có.
- Kiểm thử luồng người dùng thực tế.
- Kiểm tra dữ liệu hiển thị trên giao diện.
- Kiểm tra tích hợp Frontend và Backend.
- Kiểm tra các trường hợp lỗi.
- Không sử dụng test giả chỉ kiểm tra sự tồn tại của component.
- Không bỏ qua test lỗi để làm cho toàn bộ test pass.

**E. Postman**
- Tạo hoặc cập nhật Postman Collection.
- Tạo request cho từng API.
- Cấu hình Environment.
- Xử lý token xác thực.
- Kiểm tra HTTP Status.
- Kiểm tra Response Body.
- Kiểm tra kiểu dữ liệu và giá trị trả về.
- Kiểm tra trường hợp không có dữ liệu.
- Kiểm tra trường hợp không đủ quyền.
- Kiểm tra trường hợp dữ liệu không hợp lệ nếu API có nhận đầu vào.

Sau khi hoàn thành 5 hạng mục, chạy kiểm thử thực tế.

Chỉ khi tất cả đều PASS mới được commit và chuyển sang US tiếp theo.

---

# 4. CHI TIẾT YÊU CẦU TỪNG USER STORY

## US-89: Xem Dashboard

**User Story:**

Là ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem trang Dashboard tổng quan để nắm bắt nhanh toàn bộ số liệu kho hàng.

### Backend

Xây dựng API tổng hợp dữ liệu Dashboard.

Yêu cầu dữ liệu:

1. Tổng quan tồn kho.
2. Thống kê nhập kho.
3. Thống kê xuất kho.
4. Thống kê hàng cận hạn.
5. Thống kê hàng sắp hết.
6. Thống kê sản phẩm biến động.

Database Impact:
- products.
- inventory.
- transactions.
- transaction_details.

Yêu cầu:
- Tái sử dụng các Service thống kê phù hợp.
- Không thực hiện nhiều truy vấn không cần thiết.
- Không tính trùng số lượng tồn kho.
- Thống nhất cách xác định giao dịch nhập và xuất theo nghiệp vụ hiện có.
- Có thể hỗ trợ lọc theo khoảng thời gian nếu phù hợp với thiết kế hiện tại.
- ADMIN và WAREHOUSE_STAFF chỉ được xem dữ liệu thuộc phạm vi được phép.
- Không trả về dữ liệu nhạy cảm không cần thiết.

### Frontend

Xây dựng trang Dashboard gồm:

- Thẻ thống kê tổng quan.
- Biểu đồ nhập/xuất kho.
- Khu vực hàng sắp hết.
- Khu vực hàng cận hạn.
- Khu vực sản phẩm biến động.
- Bộ lọc thời gian nếu Backend hỗ trợ.

Tất cả số liệu phải lấy từ API thật.

### Unit Test

Kiểm tra:
- Tổng hợp dữ liệu Dashboard.
- Trường hợp kho chưa có dữ liệu.
- Trường hợp không có giao dịch.
- Trường hợp chỉ có giao dịch nhập.
- Trường hợp chỉ có giao dịch xuất.
- Kiểm tra tính chính xác của số liệu tổng hợp.

### Auto Test

Kiểm tra:
- ADMIN truy cập Dashboard.
- WAREHOUSE_STAFF truy cập Dashboard.
- Dashboard tải dữ liệu thành công.
- Các thẻ thống kê hiển thị đúng.
- Biểu đồ hiển thị dữ liệu từ API.
- Xử lý khi API lỗi hoặc không có dữ liệu.

### Postman

Tạo request kiểm thử API Dashboard.

Kiểm tra đầy đủ:
- HTTP 200.
- Response JSON.
- Các trường dữ liệu thống kê.
- Dữ liệu rỗng.
- Token không hợp lệ.
- Quyền truy cập.

---

## US-90: Thống kê số lượng sản phẩm

**User Story:**

Là ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem tổng số lượng sản phẩm đang có trong hệ thống để quản lý quy mô danh mục hàng.

### Backend

Tính tổng số sản phẩm thỏa mãn:

`products.is_active = TRUE`

Sử dụng COUNT phù hợp.

Không tính sản phẩm không hoạt động.

### Frontend

Hiển thị tổng số sản phẩm đang hoạt động trên Dashboard hoặc khu vực thống kê tương ứng.

### Unit Test

Kiểm tra:
- Không có sản phẩm.
- Có nhiều sản phẩm đang hoạt động.
- Có sản phẩm không hoạt động.
- Tính chính xác tổng số lượng.

### Auto Test

Kiểm tra:
- Người dùng mở Dashboard.
- Số lượng sản phẩm hiển thị.
- Đối chiếu dữ liệu hiển thị với API.
- Cập nhật dữ liệu sau khi trạng thái sản phẩm thay đổi.

### Postman

Kiểm tra:
- API trả về tổng số sản phẩm.
- Chỉ đếm is_active = TRUE.
- Trường hợp không có sản phẩm.
- Quyền truy cập.

---

## US-91: Thống kê giá trị tồn kho

**User Story:**

Là ADMIN, tôi muốn xem tổng giá trị tồn kho theo giá vốn hiện tại để đánh giá quy mô tài sản trữ kho.

### Backend

Tính tổng giá trị tồn kho:

`SUM(inventory.stock_quantity * products.cost_price)`

Thực hiện JOIN inventory và products theo cấu trúc Database thực tế.

Yêu cầu:
- Chỉ tính dữ liệu hợp lệ.
- Không tính sản phẩm không hoạt động nếu nghiệp vụ hiện tại quy định loại trừ.
- Không nhân đôi giá trị khi một sản phẩm có nhiều kho.
- Xử lý trường hợp không có dữ liệu.
- Không làm mất độ chính xác của giá trị tiền tệ.
- Xác định rõ cách xử lý giá trị NULL.

**Lưu ý:** Phải kiểm tra kiểu dữ liệu của stock_quantity và cost_price trước khi triển khai. Không sử dụng kiểu số thực thiếu chính xác cho phép tính tiền nếu dự án đang sử dụng DECIMAL.

### Frontend

- Chỉ ADMIN được xem thống kê giá trị tồn kho.
- Hiển thị tổng giá trị theo định dạng tiền tệ hiện tại của hệ thống.
- Có trạng thái loading, empty và error.

### Unit Test

Kiểm tra:
- Một sản phẩm, một kho.
- Một sản phẩm, nhiều kho.
- Nhiều sản phẩm.
- Số lượng tồn bằng 0.
- Giá vốn bằng 0.
- Không có dữ liệu.
- Kiểm tra tính chính xác phép tính.

### Auto Test

Kiểm tra:
- ADMIN xem được giá trị tồn kho.
- WAREHOUSE_STAFF không được truy cập dữ liệu này.
- Giá trị hiển thị khớp với API.
- Định dạng tiền tệ chính xác.

### Postman

Kiểm tra:
- ADMIN nhận HTTP 200.
- WAREHOUSE_STAFF nhận lỗi phân quyền phù hợp.
- Token không hợp lệ.
- Dữ liệu trả về đúng kiểu và giá trị.

---

## US-92: Thống kê hàng sắp hết

**User Story:**

Là ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem danh sách sản phẩm có tồn kho dưới ngưỡng tối thiểu để chuẩn bị mua hàng bổ sung.

### Backend

Điều kiện:

`total_stock < products.min_stock`

Trong đó:

`total_stock = SUM(inventory.stock_quantity)`

Yêu cầu:
- Tổng hợp số lượng tồn của sản phẩm.
- So sánh với min_stock.
- Không so sánh riêng từng dòng inventory nếu một sản phẩm có nhiều kho.
- JOIN đúng quan hệ Database.
- Xử lý trường hợp sản phẩm chưa có bản ghi inventory.
- Không trả về sản phẩm không hoạt động.
- Xác định rõ phạm vi thống kê theo toàn hệ thống hoặc theo kho dựa trên nghiệp vụ hiện có.

Thông tin API nên có:
- product_id.
- sku.
- product_name.
- total_stock.
- min_stock.
- shortage_quantity.
- warehouse information nếu cần.

### Frontend

Hiển thị danh sách hàng sắp hết gồm:
- Mã sản phẩm.
- Tên sản phẩm.
- Tổng tồn kho.
- Ngưỡng tối thiểu.
- Số lượng thiếu hụt.
- Kho liên quan nếu có.

Có trạng thái không có sản phẩm sắp hết.

### Unit Test

Kiểm tra:
- Tồn kho nhỏ hơn min_stock.
- Tồn kho bằng min_stock.
- Tồn kho lớn hơn min_stock.
- Sản phẩm chưa có inventory.
- Sản phẩm có nhiều kho.
- Sản phẩm không hoạt động.

### Auto Test

Kiểm tra:
- Danh sách hàng sắp hết hiển thị.
- Dữ liệu khớp với API.
- Sản phẩm không đủ điều kiện không xuất hiện.
- Trường hợp danh sách rỗng.

### Postman

Kiểm tra:
- API trả về đúng danh sách.
- Tổng tồn kho chính xác.
- Không trả về sản phẩm không hoạt động.
- Token và quyền truy cập.

---

## US-93: Thống kê hàng vượt mức tồn

**User Story:**

Là ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem danh sách sản phẩm có tồn kho vượt ngưỡng tối đa để dự phòng rủi ro ứ đọng vốn.

### Backend

Điều kiện:

`total_stock > products.max_stock`

Trong đó:

`total_stock = SUM(inventory.stock_quantity)`

Yêu cầu:
- Tổng hợp tồn kho theo đúng phạm vi nghiệp vụ.
- So sánh với max_stock.
- Không so sánh riêng từng bản ghi inventory nếu thống kê toàn hệ thống.
- Không trả về sản phẩm không hoạt động.
- Xử lý sản phẩm chưa có inventory.
- Không làm trùng dữ liệu khi JOIN nhiều bảng.

Thông tin API nên có:
- product_id.
- sku.
- product_name.
- total_stock.
- max_stock.
- excess_quantity.
- warehouse information nếu cần.

### Frontend

Hiển thị danh sách hàng vượt mức tồn:
- Mã sản phẩm.
- Tên sản phẩm.
- Tổng tồn kho.
- Ngưỡng tối đa.
- Số lượng vượt mức.
- Kho liên quan nếu có.

### Unit Test

Kiểm tra:
- Tồn kho lớn hơn max_stock.
- Tồn kho bằng max_stock.
- Tồn kho nhỏ hơn max_stock.
- Sản phẩm chưa có inventory.
- Sản phẩm nhiều kho.
- Sản phẩm không hoạt động.

### Auto Test

Kiểm tra:
- Danh sách hàng vượt mức tồn.
- Dữ liệu hiển thị khớp API.
- Không xuất hiện sản phẩm không đủ điều kiện.
- Trường hợp danh sách rỗng.

### Postman

Kiểm tra:
- HTTP Status.
- Response Body.
- Điều kiện lọc max_stock.
- Dữ liệu nhiều kho.
- Quyền truy cập.

---

## US-94: Thống kê hàng cận hạn

**User Story:**

Là ADMIN hoặc WAREHOUSE_STAFF, tôi muốn xem thống kê số lượng lô và sản phẩm sắp hết hạn để kịp thời xử lý hàng tồn.

### Backend

Thống kê:
1. Tổng số lô cận hạn.
2. Tổng số lượng sản phẩm thuộc các lô cận hạn.
3. Danh sách lô cận hạn.

Điều kiện:

`expiry_date` nằm trong khoảng thời gian cận hạn được xác định bởi nghiệp vụ.

Bắt buộc:
- Kiểm tra cấu trúc Database thực tế để xác định expiry_date thuộc bảng nào.
- Không tự giả định mỗi dòng inventory tương ứng một lô.
- Nếu Database có quản lý batch/lot thì phải sử dụng đúng bảng lô.
- Xác định khoảng thời gian cận hạn theo cấu hình hoặc quy ước hiện có.
- Phân biệt hàng đã hết hạn và hàng sắp hết hạn.
- Không tính các lô đã hết hạn vào hàng cận hạn nếu nghiệp vụ phân loại riêng.
- Xử lý expiry_date NULL.
- Không đếm trùng lô khi JOIN nhiều bảng.

Thông tin API nên có:
- Tổng số lô cận hạn.
- Tổng số lượng sản phẩm cận hạn.
- Mã sản phẩm.
- Tên sản phẩm.
- Ngày hết hạn.
- Số lượng tồn.
- Số ngày còn lại.

### Frontend

Hiển thị:
- Tổng số lô cận hạn.
- Tổng số lượng hàng cận hạn.
- Danh sách sản phẩm/lô cận hạn.
- Ngày hết hạn.
- Số ngày còn lại.
- Trạng thái cảnh báo.

Có phân biệt rõ:
- Sắp hết hạn.
- Đã hết hạn.

### Unit Test

Kiểm tra:
- Lô còn nhiều ngày mới hết hạn.
- Lô nằm trong khoảng cận hạn.
- Lô hết hạn.
- expiry_date bằng ngày hiện tại.
- expiry_date NULL.
- Không có lô cận hạn.
- Kiểm tra tổng số lô và tổng số lượng.

### Auto Test

Kiểm tra:
- Số liệu cận hạn hiển thị chính xác.
- Danh sách lô cận hạn.
- Ngày hết hạn hiển thị đúng.
- Số ngày còn lại tính chính xác.
- Không nhầm hàng hết hạn với hàng cận hạn.

### Postman

Kiểm tra:
- Tổng số lô.
- Tổng số lượng.
- Danh sách chi tiết.
- Dữ liệu rỗng.
- Ngày hết hạn.
- Quyền truy cập.

---

# 5. QUY ĐỊNH VỀ DATABASE VÀ NGHIỆP VỤ

Đây là yêu cầu quan trọng.

Không được tự suy đoán cấu trúc Database.

Trước khi viết SQL:
1. Đọc CREATE TABLE.
2. Kiểm tra Primary Key và Foreign Key.
3. Kiểm tra kiểu dữ liệu.
4. Kiểm tra quan hệ giữa các bảng.
5. Kiểm tra dữ liệu mẫu.
6. Xác định phạm vi thống kê theo kho hoặc toàn hệ thống.

Đặc biệt cần kiểm tra:

- Một sản phẩm có thể nằm trong nhiều kho hay không.
- Một sản phẩm có thể có nhiều lô hay không.
- inventory lưu tồn kho theo sản phẩm, kho hay lô.
- min_stock và max_stock áp dụng theo sản phẩm hay từng kho.
- transactions phân biệt nhập và xuất bằng trường nào.
- products có is_active hay không.
- expiry_date nằm trong bảng nào.

Nếu có điểm chưa rõ:
- Đưa ra vấn đề.
- Phân tích các phương án.
- Chọn phương án phù hợp với nghiệp vụ và kiến trúc hiện có.
- Không tự ý thay đổi Database.

---

# 6. QUY ĐỊNH KIỂM THỬ

## 6.1. Unit Test

Mỗi US phải có Unit Test riêng hoặc được bổ sung vào test suite hiện có.

Yêu cầu:
- Có test case hợp lệ.
- Có test case không hợp lệ.
- Có test case dữ liệu biên.
- Có test case dữ liệu rỗng.
- Kiểm tra kết quả thực tế.
- Không mock toàn bộ logic cần kiểm tra.
- Không viết test chỉ để tăng số lượng test.

## 6.2. Auto Test

Mỗi US phải có các kịch bản kiểm thử tự động.

Ưu tiên sử dụng framework hiện có trong dự án.

Kiểm thử:
- Luồng người dùng.
- API Integration.
- Giao diện.
- Dữ liệu thực tế.
- Phân quyền.
- Các trường hợp lỗi.

Không tự ý thêm framework mới nếu chưa thực sự cần thiết.

## 6.3. Postman

Tổ chức Collection theo cấu trúc:

Smart Inventory System
- US-89 Dashboard
- US-90 Product Statistics
- US-91 Inventory Value
- US-92 Low Stock
- US-93 Overstock
- US-94 Expiring Inventory

Mỗi nhóm có:
- Request.
- Authorization.
- Test Scripts.
- Expected Response.
- Negative Test Cases.

Không được chỉ tạo Collection mà không thực hiện chạy kiểm thử.

Xuất file JSON Postman Collection và Environment nếu dự án đang quản lý các file này bằng Git.

Không đưa mật khẩu hoặc token thật vào Git.

---

# 7. QUY ĐỊNH GIT COMMIT BẮT BUỘC

Đây là quy định quan trọng nhất.

**Mỗi User Story phải có đúng một commit hoàn chỉnh sau khi tất cả thành phần của US đó đã được kiểm tra PASS.**

Không commit riêng Backend rồi để Frontend, Test và Postman ở các commit khác nhau.

Mỗi commit phải chứa đầy đủ những thay đổi thuộc User Story đó:

1. Backend.
2. Frontend.
3. Unit Test.
4. Auto Test.
5. Postman Collection / Test Scripts.
6. Tài liệu liên quan nếu có.

## Quy trình commit cho từng US

Bước 1: Kiểm tra các file thay đổi bằng:

`git status`

Bước 2: Chạy Unit Test.

Bước 3: Chạy Auto Test.

Bước 4: Chạy Postman Collection.

Bước 5: Kiểm tra Backend và Frontend hoạt động thực tế.

Bước 6: Kiểm tra các thay đổi chỉ thuộc US hiện tại.

Bước 7: Stage các file thuộc US hiện tại.

Bước 8: Commit.

## Quy ước commit message

Sử dụng Conventional Commits:

- `feat(US-89): implement dashboard overview with backend frontend and tests`
- `feat(US-90): implement active product statistics with tests`
- `feat(US-91): implement inventory value statistics with tests`
- `feat(US-92): implement low stock statistics with tests`
- `feat(US-93): implement overstock statistics with tests`
- `feat(US-94): implement expiring inventory statistics with tests`

Mỗi commit phải:
- Chứa đầy đủ nội dung của US.
- Có nội dung rõ ràng.
- Không chứa file không liên quan.
- Không chứa secrets.
- Không chứa code chưa hoàn thiện.
- Không chứa test bị bỏ qua để đối phó.

**Không được commit nếu bất kỳ hạng mục nào chưa PASS.**

Nếu phát hiện code có sẵn thay đổi của thành viên khác:
- Không xóa.
- Không ghi đè.
- Không tự ý đưa vào commit.
- Không commit toàn bộ bằng git add . nếu working tree chứa thay đổi không thuộc US hiện tại.

Không push nếu chưa được cho phép.

---

# 8. BẢNG THEO DÕI TIẾN ĐỘ

Sau mỗi US, phải cập nhật bảng tiến độ:

| Hạng mục | Backend | Frontend | Unit Test | Auto Test | Postman | Commit |
|---|---|---|---|---|---|---|
| US-89 | PASS | PASS | PASS | PASS | PASS | SHA |
| US-90 | PASS | PASS | PASS | PASS | PASS | SHA |
| US-91 | PASS | PASS | PASS | PASS | PASS | SHA |
| US-92 | PASS | PASS | PASS | PASS | PASS | SHA |
| US-93 | PASS | PASS | PASS | PASS | PASS | SHA |
| US-94 | PASS | PASS | PASS | PASS | PASS | 559e342 |
| US-95 | PASS | PASS | PASS | PASS | PASS | d67d34c |
| US-96 | PASS | PASS | PASS | PASS | PASS | 879a169 |
| US-97 | PASS | PASS | PASS | PASS | PASS | 3f73da0 |

Chỉ ghi PASS khi đã thực sự chạy và xác nhận.

Ghi chú US-94: backend test riêng cho Dashboard PASS (29 tests) và Android debug build PASS. Frontend được người dùng xác nhận PASS. Android instrumentation test DashboardScreenTest chạy trên Pixel_5: 2/2 PASS; Auto Test là PASS. Newman đã chạy collection US-94 trên API thật: 4 request và 9 assertion đều PASS; tài khoản ADMIN/STAFF tạm được xóa sau kiểm thử. Postman là PASS. Commit: `559e342`. Full backend build còn 7 test lỗi ở StockLedgerRepositoryTest, InventoryRoutesTest và ThresholdRoutesTest; không thuộc US-94.

Ghi chú US-95–97: backend Dashboard tests PASS (33 tests), Android Dashboard instrumentation PASS (3/3). Newman chạy với API local thật: 4 request, 7 assertions đều PASS (US-95 thống kê nhập/xuất, US-96 xếp hạng sản phẩm, US-97 lọc kho/danh mục/ngày, và ngày không hợp lệ trả 400). US-95 bổ sung số phiếu và tổng lượng nhập/xuất; US-96 xếp hạng theo tổng lượng nhập+xuất; US-97 truyền bộ lọc kho/danh mục và ngày đến thống kê giao dịch/biến động. Theo quyết định nghiệp vụ của người dùng, ngày không tái dựng tồn kho lịch sử: KPI, giá trị và cảnh báo tồn kho phản ánh snapshot hiện tại, vẫn lọc theo kho/danh mục. Full backend build còn 7 test lỗi trong StockLedgerRepositoryTest, InventoryRoutesTest và ThresholdRoutesTest; không thuộc US-95–97.

Các trạng thái khác:
- TODO: Chưa triển khai.
- IN_PROGRESS: Đang triển khai.
- BLOCKED: Đang bị chặn.
- FAIL: Đã chạy nhưng chưa đạt.
- PASS: Đã hoàn thành và kiểm thử thành công.

---

# 9. BÁO CÁO SAU MỖI USER STORY

Sau khi hoàn thành từng US, xuất báo cáo theo cấu trúc:

## US-XX – Tên chức năng

### 1. Backend
- Các file đã tạo.
- Các file đã chỉnh sửa.
- API đã triển khai.
- Business Logic.
- Database Query.

### 2. Frontend
- Các component đã tạo.
- Các màn hình đã chỉnh sửa.
- API đã tích hợp.
- Các chức năng giao diện đã hoàn thành.

### 3. Unit Test
- Danh sách test case.
- Tổng số test.
- Số test PASS.
- Số test FAIL.

### 4. Auto Test
- Danh sách kịch bản.
- Kết quả thực thi.

### 5. Postman
- API đã kiểm thử.
- Các test script.
- Kết quả thực thi.
- Đường dẫn Collection.

### 6. Git Commit
- Commit message.
- Commit SHA.
- Các thành phần đã được commit.

### 7. Kết luận
- Trạng thái hoàn thành.
- Vấn đề còn tồn tại.
- Xác nhận đủ điều kiện chuyển sang US tiếp theo hay chưa.

Sau báo cáo, chỉ chuyển sang US tiếp theo nếu tất cả hạng mục đều PASS.

Nếu có lỗi:
- Phải tìm nguyên nhân.
- Sửa lỗi.
- Chạy lại test.
- Không được bỏ qua lỗi.
- Không được báo cáo PASS giả.

---
# 10. QUY ĐỊNH THIẾT KẾ FRONTEND – SMART INVENTORY DESIGN SYSTEM

## 10.1. Nguyên tắc thiết kế bắt buộc

Frontend phải tuân thủ bảng màu chủ đạo hiện có của Smart Inventory System, được tổng hợp từ mã nguồn Android Jetpack Compose.

Đây là Design System chính thức để tham chiếu khi triển khai các chức năng US-89 đến US-94.

Yêu cầu:

- Giữ nguyên nhận diện thương hiệu xanh olive/xanh lá đậm.
- Không tự ý thay đổi màu Primary.
- Không sử dụng palette ngẫu nhiên từ thư viện UI hoặc template bên ngoài.
- Không tự tạo một hệ thống màu mới.
- Ưu tiên tái sử dụng Design Token hiện có.
- Giữ sự nhất quán giữa Dashboard và các màn hình quản lý hiện tại.
- Không làm ảnh hưởng đến giao diện các chức năng cũ.

**Màu Primary chính thức: #2D5A00.**

## 10.2. Bảng màu chủ đạo

Phải sử dụng đúng các mã HEX sau:

| Tên màu | HEX | Vai trò |
|---|---|---|
| Primary | `#2D5A00` | Màu thương hiệu, nút chính, trạng thái được chọn |
| Header Start | `#1E4620` | Đầu gradient header |
| Header Mid | `#2F5F10` | Giữa gradient header |
| Header End | `#4A7A2E` | Cuối gradient header |
| Stat Start | `#1B4332` | Gradient thẻ thống kê |
| Background | `#F6F7FB` | Nền chính |
| Card Background | `#FFFFFF` | Nền card, form và nội dung |
| Surface Background | `#F8F9FA` | Bề mặt phụ |
| Text Primary | `#111827` | Tiêu đề và nội dung chính |
| Text Secondary | `#8A90A6` | Mô tả, nhãn, placeholder |
| Border | `#E6E8F0` | Đường viền |
| Success | `#1B8A4B` | Thành công, trạng thái tốt |
| Success Background | `#E3F6EA` | Nền trạng thái thành công |
| Warning | `#C26A00` | Cảnh báo |
| Warning Background | `#FFF3DC` | Nền cảnh báo |
| Danger | `#D32F2F` | Lỗi, thao tác nguy hiểm |
| Primary Container | `#E3EDD5` | Container nhạt của theme |

## 10.3. Quy định sử dụng màu

### A. Header và khu vực nhận diện

Sử dụng gradient:

- Bắt đầu: `#1E4620`.
- Trung gian: `#2F5F10`.
- Kết thúc: `#4A7A2E`.

Áp dụng cho:
- Header Dashboard.
- Khu vực tiêu đề trang.
- Các khu vực nhận diện thương hiệu phù hợp.

Không sử dụng gradient cho tất cả các card.

### B. Thẻ thống kê Dashboard

Sử dụng:
- Gradient nền bắt đầu bằng `#1B4332`.
- Các card thống kê có thể dùng nền trắng nếu phù hợp với bố cục.
- Số liệu nổi bật, dễ đọc.
- Icon có màu phù hợp với ý nghĩa thống kê.
- Border radius và shadow thống nhất với các component hiện có.

Không làm cho Dashboard quá nhiều màu sắc.

### C. Nền và nội dung

- Nền trang: `#F6F7FB`.
- Nền card: `#FFFFFF`.
- Nền phụ: `#F8F9FA`.
- Tiêu đề: `#111827`.
- Nội dung phụ: `#8A90A6`.
- Border: `#E6E8F0`.

Ưu tiên thiết kế sạch, rõ ràng, dễ đọc và có khoảng cách hợp lý.

### D. Màu trạng thái

Bắt buộc giữ đúng ý nghĩa:

| Trạng thái | Màu chữ | Màu nền |
|---|---|---|
| Thành công / tồn kho tốt | `#1B8A4B` | `#E3F6EA` |
| Cảnh báo / hàng sắp hết / cận hạn | `#C26A00` | `#FFF3DC` |
| Lỗi / nguy hiểm / hàng hết hạn | `#D32F2F` | Nền đỏ nhạt phù hợp |

Không sử dụng màu xanh cho trạng thái lỗi.

Không sử dụng màu đỏ cho trạng thái thành công.

Không chỉ dựa vào màu sắc để phân biệt trạng thái; phải có thêm nhãn hoặc icon.

## 10.4. Yêu cầu giao diện cho từng User Story

### US-89 – Dashboard

Thiết kế Dashboard tổng quan với:

- Header gradient xanh rừng.
- Các thẻ thống kê tổng quan.
- Khu vực biểu đồ nhập/xuất.
- Danh sách hàng sắp hết.
- Danh sách hàng cận hạn.
- Khu vực sản phẩm biến động.

Yêu cầu:
- Các số liệu quan trọng phải dễ nhận biết.
- Card có thiết kế đồng nhất.
- Không sử dụng quá nhiều màu.
- Biểu đồ phải có màu sắc nhất quán với thương hiệu.
- Các trạng thái phải phân biệt rõ ràng.

### US-90 – Thống kê số lượng sản phẩm

- Số lượng sản phẩm nổi bật.
- Màu Primary `#2D5A00`.
- Icon phù hợp.
- Card nền trắng hoặc gradient thống kê.
- Không sử dụng màu cảnh báo nếu không có cảnh báo.

### US-91 – Thống kê giá trị tồn kho

- Hiển thị tổng giá trị tồn kho rõ ràng.
- Ưu tiên màu xanh thương hiệu.
- Định dạng tiền tệ thống nhất.
- Không dùng màu đỏ hoặc vàng nếu giá trị không mang ý nghĩa cảnh báo.

### US-92 – Hàng sắp hết

- Sử dụng Warning `#C26A00`.
- Nền cảnh báo `#FFF3DC`.
- Có nhãn cảnh báo rõ ràng.
- Hiển thị số lượng thiếu hụt.
- Có phân biệt mức độ cảnh báo nếu nghiệp vụ hỗ trợ.

### US-93 – Hàng vượt mức tồn

- Có nhãn cảnh báo về tồn kho vượt mức.
- Sử dụng màu cảnh báo phù hợp.
- Hiển thị rõ số lượng vượt ngưỡng.
- Không nhầm lẫn với hàng sắp hết.

### US-94 – Hàng cận hạn

- Hàng cận hạn: màu Warning `#C26A00`.
- Hàng đã hết hạn: màu Danger `#D32F2F`.
- Có nhãn trạng thái rõ ràng.
- Hiển thị ngày hết hạn.
- Hiển thị số ngày còn lại.
- Không gộp hàng cận hạn và hàng đã hết hạn thành một trạng thái.

## 10.5. Chuẩn hóa Design Token

Trước khi triển khai giao diện:

1. Kiểm tra Theme hiện tại của Frontend.
2. Kiểm tra các file khai báo màu.
3. Kiểm tra các component đang sử dụng màu trực tiếp.
4. Xác định cách tái sử dụng màu trong kiến trúc hiện tại.

Nếu Frontend là Android Jetpack Compose:

- Tái sử dụng `CrudColors`.
- Tái sử dụng `MaterialTheme`.
- Tái sử dụng các màu trong `Theme.kt`.
- Không tạo một bộ màu khác cho Dashboard.

Nếu Frontend là Web:

- Khai báo Design Token bằng CSS Variables hoặc hệ thống theme hiện có.
- Không khai báo HEX lặp lại trong từng component.
- Các component phải sử dụng chung token.
- Không thay đổi kiến trúc CSS hoặc UI framework hiện tại.

Ví dụ tham chiếu khi triển khai Web:

```css
:root {
    --color-primary: #2D5A00;

    --color-header-start: #1E4620;
    --color-header-mid: #2F5F10;
    --color-header-end: #4A7A2E;

    --color-stat-start: #1B4332;

    --color-background: #F6F7FB;
    --color-card: #FFFFFF;
    --color-surface: #F8F9FA;

    --color-text-primary: #111827;
    --color-text-secondary: #8A90A6;

    --color-border: #E6E8F0;

    --color-success: #1B8A4B;
    --color-success-bg: #E3F6EA;

    --color-warning: #C26A00;
    --color-warning-bg: #FFF3DC;

    --color-danger: #D32F2F;

    --color-primary-container: #E3EDD5;
}
```

Đây là ví dụ tham chiếu, chỉ áp dụng khi Frontend thực tế là Web. Không tạo file CSS nếu dự án sử dụng Android Jetpack Compose.

## 10.6. Những màu không được tự ý sử dụng làm màu chủ đạo

Không thay thế Primary bằng:

- `#1B4D3E`.
- `#D8E8E1`.
- `#F4F7F5`.

Đây là các màu còn được khai báo trong `Color.kt` nhưng không phải Primary thực tế mà Material Theme hiện đang sử dụng.

Không nhầm lẫn:
- Primary `#2D5A00`.
- Primary Container `#E3EDD5`.
- Background `#F6F7FB`.

## 10.7. Kiểm tra giao diện trước khi hoàn thành mỗi US

Bắt buộc kiểm tra:

- [ ] Sử dụng đúng Primary `#2D5A00`.
- [ ] Header sử dụng đúng dải gradient xanh.
- [ ] Background đúng `#F6F7FB`.
- [ ] Card sử dụng nền trắng phù hợp.
- [ ] Text chính và phụ đúng màu.
- [ ] Border đồng nhất.
- [ ] Trạng thái Success, Warning, Danger đúng ý nghĩa.
- [ ] Không xuất hiện màu ngẫu nhiên.
- [ ] Không có component tự tạo palette riêng không cần thiết.
- [ ] Các màn hình thống nhất về typography, spacing, border radius và shadow.
- [ ] Dữ liệu thật được hiển thị chính xác.
- [ ] Loading, Empty và Error State có giao diện phù hợp.
- [ ] Giao diện không bị vỡ khi có dữ liệu dài hoặc danh sách rỗng.

**Điều kiện:** Frontend chỉ được đánh dấu PASS khi cả chức năng và giao diện đều được kiểm tra thực tế.
---

# 11. QUY ĐỊNH VỀ CHẤT LƯỢNG CODE

- Tuân thủ kiến trúc hiện tại.
- Không duplicate code.
- Không viết business logic trong Controller hoặc UI.
- Không hardcode dữ liệu thống kê.
- Không sử dụng mock data trong chức năng thực tế.
- Không bỏ qua Authentication / Authorization.
- Không tạo API chỉ để đáp ứng hình thức.
- Không làm ảnh hưởng các chức năng hiện có.
- Không tự ý xóa hoặc thay đổi dữ liệu.
- Không sử dụng TODO thay cho chức năng hoàn chỉnh.
- Không bắt lỗi bằng cách trả về dữ liệu mặc định sai nghiệp vụ.
- Không bỏ qua hoặc disable test để đạt PASS.
- Không đưa secrets vào source code hoặc Git.

---

# 12. ĐIỀU KIỆN HOÀN THÀNH TOÀN BỘ NHIỆM VỤ

Chỉ được báo cáo hoàn thành khi đáp ứng tất cả:

- [ ] US-89 hoàn thành Backend.
- [ ] US-89 hoàn thành Frontend.
- [ ] US-89 hoàn thành Unit Test.
- [ ] US-89 hoàn thành Auto Test.
- [ ] US-89 hoàn thành Postman.
- [ ] US-89 có commit riêng.

Lặp lại đầy đủ cho US-90, US-91, US-92, US-93 và US-94.

Ngoài ra:
- [ ] Toàn bộ Unit Test PASS.
- [ ] Toàn bộ Auto Test PASS.
- [ ] Toàn bộ Postman Collection PASS.
- [ ] Backend hoạt động.
- [ ] Frontend tích hợp Backend thành công.
- [ ] Không có lỗi nghiêm trọng phát sinh từ các chức năng mới.
- [ ] Có đủ 6 commit tương ứng 6 User Story.
- [ ] Có báo cáo tổng kết.

---

# 13. LỆNH BẮT ĐẦU THỰC HIỆN

Bắt đầu bằng việc khảo sát toàn bộ dự án Backend, Frontend, Database, Unit Test, Auto Test, Postman và Git.

Sau đó lập kế hoạch triển khai chi tiết cho US-89 đến US-94.

**Không triển khai đồng loạt cả 6 US.**

Hãy thực hiện tuần tự:

US-89 → Hoàn thiện 5 hạng mục → Kiểm thử → Commit → Báo cáo.

Chỉ sau khi US-89 hoàn thành mới bắt đầu US-90.

Tiếp tục tương tự cho đến US-94.

Nếu gặp vấn đề về nghiệp vụ, Database, API hoặc kiến trúc chưa rõ ràng, hãy dừng tại đúng US đang thực hiện và báo cáo vấn đề thay vì tự ý suy đoán.

**MỤC TIÊU CUỐI CÙNG: 6 USER STORY HOÀN CHỈNH, 6 COMMIT ĐỘC LẬP, MỖI COMMIT ĐỀU CÓ BACKEND + FRONTEND + UNIT TEST + AUTO TEST + POSTMAN, TOÀN BỘ KIỂM THỬ THỰC TẾ PASS.**