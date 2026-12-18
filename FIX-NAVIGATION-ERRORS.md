# Tích hợp menu điều hướng Android

## Điểm vào ứng dụng

- `sis-android/app/src/main/java/com/sis/android/MainActivity.kt` khôi phục session, hiện Login khi chưa đăng nhập và khởi tạo `MainScreen` khi đã đăng nhập.
- `ui/navigation/NavigationDrawer.kt` tạo menu theo role; route được xử lý tại `MainActivity`.
- `ui/inventory/InventoryModuleHost.kt` điều phối các màn hình tồn kho, phiếu, chi tiết, sửa phiếu nháp và in phiếu.

## Các route đang được nối

- `inventory/list`, `inventory/alerts`, `inventory/ledger`, `inventory/valuation`, `inventory/thresholds` mở đúng màn hình tồn kho tương ứng.
- `inventory/transactions` mở lịch sử biến động, có lọc, phân trang và liên kết đến chi tiết phiếu.
- `receipts/import`, `receipts/export`, `receipts/history` mở dashboard phiếu với tab Nhập, Xuất hoặc Tất cả.
- `stock-take` mở module kiểm kê.
- Từ chi tiết phiếu có thể quay lại danh sách trước đó, sửa phiếu nhập nháp và in phiếu nếu loại phiếu được hỗ trợ.

`ApiService` giữ các endpoint giao dịch, kiểm kê và in phiếu trong cùng một interface. Khi hợp nhất thay đổi, không bỏ một nhóm endpoint để lấy nhóm còn lại.

## Kiểm tra

Từ thư mục `sis-android`, chạy `gradlew.bat :app:compileDebugKotlin` và `gradlew.bat :app:testDebugUnitTest`.

Điều chỉnh tồn kho chưa có API tạo phiếu tương ứng nên không còn hiện trong menu để tránh chuyển nhầm về danh sách tồn kho. Một số mục khác (Bảng điều khiển, Lô hàng, Trợ lý AI, một số Báo cáo và Quản lý hệ thống) vẫn hiện thông báo đang phát triển; chưa có màn hình/API nghiệp vụ tương ứng.
