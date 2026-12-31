# Thiết kế giao diện Android (hiện trạng theo code)

Tài liệu này ghi lại cấu trúc điều hướng, màn hình và quy ước giao diện đang có trong Android client. Đây là mô tả implementation hiện tại, không phải thiết kế mục tiêu hay cam kết rằng mọi chức năng trong backlog đã hoàn tất.

## 1. Phạm vi và nguồn xác định

- Ứng dụng Android dùng Kotlin và Jetpack Compose.
- Activity launcher được khai báo là `MainActivity` trong [AndroidManifest.xml](../../sis-android/app/src/main/AndroidManifest.xml); luồng giao diện thực tế được điều phối tại [MainActivity.kt](../../sis-android/app/src/main/java/com/sis/android/MainActivity.kt).
- Menu và các mục điều hướng theo role nằm trong [NavigationDrawer.kt](../../sis-android/app/src/main/java/com/sis/android/ui/navigation/NavigationDrawer.kt).
- Tên màn hình trong bảng dưới đây lấy từ route và nhãn được khai báo trong code. Màn hình placeholder được đánh dấu riêng, không xem là chức năng đã triển khai.
- Quyền ở đây là cách Android ẩn/hiện điều khiển. Backend vẫn là nơi quyết định quyền API; xem [PHAN_QUYEN.md](../PHAN_QUYEN.md).

## 2. Bố cục và luồng điều hướng

1. Khi khởi chạy, `MainActivity` kiểm tra session đã lưu. Nếu chưa đăng nhập hoặc session không dùng được, ứng dụng hiện màn hình đăng nhập.
2. Sau đăng nhập thành công, role và thông tin người dùng được lấy từ session/API. Màn hình đầu tiên hiện tại là danh sách sản phẩm (`LIST`).
3. Màn hình chính dùng `ModalNavigationDrawer`, nội dung trong `Scaffold`, và thanh điều hướng dưới cho các khu vực phù hợp.
4. Drawer có phần hồ sơ ở đầu, các nhóm menu có thể mở rộng, nút đăng xuất có hộp thoại xác nhận và phần thông tin phiên bản.
5. Chạm hồ sơ trong drawer mở trang cá nhân. Nút menu trên các màn hình mở/đóng drawer.
6. Kéo xuống làm mới được bật cho một số màn hình danh sách và báo cáo; không phải mọi màn hình đều hỗ trợ thao tác này.

### Thanh điều hướng dưới

Các mục đang khai báo:

| Nhãn | Khu vực |
|---|---|
| Sản phẩm | Danh sách sản phẩm; cũng được chọn khi ở form/chi tiết sản phẩm |
| Danh mục | Danh sách danh mục |
| NCC | Danh sách nhà cung cấp |
| Quét | Quét barcode/QR |

Thanh dưới bị ẩn ở các màn hình quản lý nhân viên, hồ sơ và quản lý tài liệu RAG; các màn chi tiết khác có thể dùng chung shell theo điều kiện trong `MainActivity`.

## 3. Danh mục màn hình theo code

| Nhóm | Màn hình/route | Nội dung hiện có | Khác biệt hiển thị theo role |
|---|---|---|---|
| Tổng quan | `dashboard` | Dashboard tồn kho, nhập/xuất, sản phẩm biến động và cảnh báo | Dashboard nhận cờ `isAdmin` để điều chỉnh dữ liệu/hiển thị |
| Sản phẩm | `products`, `products/add`; màn chi tiết và form | Danh sách, tìm kiếm/lọc, xem chi tiết, thêm/sửa/ngừng hoạt động; từ chi tiết có thể mở form | Thêm/sửa và thao tác quản trị được kiểm soát ở UI theo `isAdmin` |
| Danh mục | `categories`; chi tiết và form | Danh sách, chi tiết, thêm/sửa, kích hoạt/ngừng hoạt động | Thao tác ghi chỉ dành cho ADMIN trong UI |
| Nhà cung cấp | `suppliers`, `suppliers/add`; chi tiết và form | Danh sách, chi tiết và form quản lý | Thêm/sửa chỉ dành cho ADMIN trong UI |
| Tồn kho | `inventory/list` | Danh sách tồn kho theo dữ liệu module inventory | Có phân biệt role qua `InventoryRolePolicy` |
| Cảnh báo | `inventory/alerts`, `inventory/expiry-alerts` | Cảnh báo tồn thấp/vượt ngưỡng và hàng cận hạn; route cận hạn mở tab tương ứng | Khả năng chỉnh ngưỡng phụ thuộc role |
| Sổ và biến động | `inventory/ledger`, `inventory/transactions` | Sổ ghi nhận, lịch sử biến động và chi tiết giao dịch | Đọc theo quyền API; UI dùng chung module tồn kho |
| Ngưỡng | `inventory/thresholds` | Xem ngưỡng và màn chỉnh ngưỡng | Cả hai role có thể xem; chỉ ADMIN được chỉnh theo policy UI |
| Định giá | `inventory/valuation` | Màn định giá tồn kho | Chỉ ADMIN được mở theo `InventoryRolePolicy` |
| Phiếu | `receipts/import`, `receipts/export`, `receipts/history` | Dashboard phiếu nhập/xuất, danh sách, form, chi tiết và in phiếu | Các thao tác cụ thể còn phụ thuộc role, trạng thái phiếu và backend |
| Kiểm kê | `stock-take` | Danh sách, chi tiết, quét mã trong kiểm kê và in phiếu | Role và người lập được truyền vào module để điều khiển thao tác |
| Quét mã | `barcode/scan` hoặc `SCANNER` | Quét barcode/QR để tra sản phẩm; có thể mở từ danh sách sản phẩm hoặc kiểm kê | Cần quyền camera trên thiết bị |
| Trợ lý AI | `assistant` | Chat, lịch sử phiên, đổi tên/xóa phiên và hiển thị câu trả lời | Dùng tài khoản hiện tại làm định danh phiên; quyền tài liệu khác nhau theo role |
| Tài liệu AI | `assistant/documents` | Tải lên/quản lý tài liệu RAG | Chỉ ADMIN được hiển thị trong drawer |
| Báo cáo | `reports/inventory`, `reports/movements`, `reports/expiry`, `reports/stocktake` | Báo cáo tồn kho, nhập/xuất, hàng cận hạn và kiểm kê | Menu báo cáo kiểm kê chỉ được thêm cho ADMIN; màn báo cáo cũng nhận `isAdmin` |
| Nhân viên | `STAFF_LIST` và các màn thêm/sửa/chi tiết | Danh sách, hồ sơ nhân viên, thêm/sửa và bật/tắt trạng thái | Chỉ ADMIN; mục menu không xuất hiện với role khác |
| Hồ sơ | `PROFILE` | Xem/cập nhật hồ sơ hiện tại | Mở từ phần thông tin người dùng trong drawer |

### Các mục chưa phải màn chức năng hoàn chỉnh

- Route `batches` hiện trả về `PlaceholderScreen` với thông báo đang phát triển; route này chưa được liệt kê trong menu hiện tại.
- Các route `settings/*`, `warehouses`, `locations`, `parameters`, `audit-log` nếu được gọi sẽ hiển thị placeholder quản lý hệ thống; hiện không có mục tương ứng trong `buildNavigationItems`.
- Mục “Quản lý tài liệu AI” là màn riêng cho ADMIN. Với role khác, nhánh xử lý dự phòng mở màn hình trợ lý thay vì màn quản lý tài liệu.

## 4. Định hướng thị giác đang thể hiện trong code

Đây là các giá trị đang được dùng, không phải bộ design token đã được áp dụng đồng nhất cho mọi màn hình.

| Thành phần | Cách thể hiện hiện tại |
|---|---|
| Theme ứng dụng | Material 3 light theme, nền và surface trắng; màu primary `#2D5A00`, primary container `#E3EDD5`, màu lỗi `#D32F2F` |
| Đăng nhập | Nền gradient xanh đậm; thẻ trắng bo góc 28dp; trường nhập bo góc 17dp; nút chính xanh đậm |
| Drawer | Nền xám rất nhạt; header gradient xanh; mục chọn nền xanh nhạt; các nhóm menu mở rộng có animation |
| Màu trạng thái | Cảnh báo dùng tông vàng/cam; trạng thái tốt dùng xanh; hành động nguy hiểm dùng đỏ |
| Kiểu chữ chung | Material typography được tùy chỉnh: title lớn 22sp đậm, body lớn 16sp, body vừa 14sp |
| Hình dạng dùng chung | Card 16dp, item card/nút/input 12dp theo `CrudStyles` |
| Khoảng cách dùng chung | Padding màn hình và card 16dp; khoảng cách section 16dp, item 12dp |

Màn đăng nhập tự định nghĩa một phần màu và kích thước riêng. Bố cục có cuộn dọc; padding ngang thay đổi theo chiều rộng và khoảng cách dọc giảm khi chiều cao màn hình dưới 750dp.

## 5. Đăng nhập và role: hành vi cần hiểu đúng

- Màn hình có nút chọn `ADMIN` và `NHÂN VIÊN`, nhưng `selectedRole` hiện chỉ điều khiển trạng thái hiển thị của tab; giá trị đó **không được truyền** vào `AuthRepository.login`.
- Request đăng nhập gửi email và mật khẩu; role thực tế được lấy từ response backend và lưu trong session. Không thể dùng tab giao diện để chọn hoặc nâng role tài khoản.
- “Quên mật khẩu?” hiện chỉ hiện thông báo liên hệ quản trị viên; chưa có luồng tự đặt lại mật khẩu trong màn này.
- Nhãn role hợp lệ trong schema/code nghiệp vụ là `ADMIN` và `WAREHOUSE_STAFF`. Drawer còn nhánh hiển thị `WAREHOUSE_MANAGER`, nhưng đây không phải role trong schema hiện hành.

Chi tiết triển khai xem [LoginScreen.kt](../../sis-android/app/src/main/java/com/sis/android/ui/auth/LoginScreen.kt), [AuthRepository.kt](../../sis-android/app/src/main/java/com/sis/android/data/repository/AuthRepository.kt) và [schema.sql](../../database/schema.sql).

## 6. Lưu ý tránh nhầm với code cũ hoặc thiết kế dự kiến

- [AppNavigation.kt](../../sis-android/app/src/main/java/com/sis/android/ui/navigation/AppNavigation.kt) có luồng màn hình mẫu riêng, nhưng không phải Activity launcher được khai báo trong manifest. Khi cập nhật thiết kế hiện trạng, ưu tiên `MainActivity` và các module được nó gọi.
- Nhãn hoặc comment trong source có thể mô tả backlog rộng hơn giao diện đã chạy. Bảng màn hình ở tài liệu này phân biệt menu/màn hình thực tế với placeholder.
- Menu ẩn nút không phải ranh giới bảo mật; backend vẫn phải xác thực role và trạng thái nghiệp vụ.
- Code hiện dùng route dạng chuỗi trong Activity và module host; tên route trong tài liệu phản ánh các giá trị đang được truyền, không phải deep link ổn định cho bên ngoài.

## 7. Source map

| Phần giao diện | Source |
|---|---|
| Entry point, shell, điều hướng màn hình | [MainActivity.kt](../../sis-android/app/src/main/java/com/sis/android/MainActivity.kt), [AndroidManifest.xml](../../sis-android/app/src/main/AndroidManifest.xml) |
| Drawer, nhóm menu và mục theo role | [NavigationDrawer.kt](../../sis-android/app/src/main/java/com/sis/android/ui/navigation/NavigationDrawer.kt) |
| Đăng nhập | [LoginScreen.kt](../../sis-android/app/src/main/java/com/sis/android/ui/auth/LoginScreen.kt) |
| Module tồn kho và phiếu | [InventoryModuleHost.kt](../../sis-android/app/src/main/java/com/sis/android/ui/inventory/InventoryModuleHost.kt), [InventoryRolePolicy.kt](../../sis-android/app/src/main/java/com/sis/android/ui/inventory/InventoryRolePolicy.kt) |
| Module kiểm kê | [StocktakeModuleHost.kt](../../sis-android/app/src/main/java/com/sis/android/ui/stocktake/StocktakeModuleHost.kt) |
| Theme, màu, kiểu chữ và kích thước | [Theme.kt](../../sis-android/app/src/main/java/com/sis/android/ui/theme/Theme.kt), [CrudColors.kt](../../sis-android/app/src/main/java/com/sis/android/ui/theme/color/CrudColors.kt), [Type.kt](../../sis-android/app/src/main/java/com/sis/android/ui/theme/Type.kt), [Dimens.kt](../../sis-android/app/src/main/java/com/sis/android/ui/theme/Dimens.kt), [CrudStyles.kt](../../sis-android/app/src/main/java/com/sis/android/ui/theme/style/CrudStyles.kt) |

Khi giao diện thay đổi, cập nhật bảng màn hình và ghi rõ route nào đã được nối vào điều hướng, route nào còn placeholder. Đặc tả nghiệp vụ và quyền API vẫn tham chiếu [SPEC_inventory.md](../SPEC_inventory.md) và [PHAN_QUYEN.md](../PHAN_QUYEN.md).
