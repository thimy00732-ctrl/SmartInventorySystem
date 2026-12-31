# Báo cáo hoàn thiện chức năng phiếu nhập kho

Ngày cập nhật: 10/12/2026

> Đây là báo cáo trạng thái tại ngày ghi ở trên, không phải xác nhận trạng thái hiện tại của branch/repository. Code và kết quả test có thể đã thay đổi sau snapshot này; hãy chạy lại kiểm tra tương ứng trước khi dùng làm bằng chứng hiện hành.

## Đã thực hiện

### Backend — `sis-backend`

- Thêm API tạo phiếu nhập `IMPORT` ở trạng thái `DRAFT`; cho phép tạo nháp chưa có dòng sản phẩm.
- Thêm cập nhật nháp, gửi duyệt, duyệt, từ chối, xác nhận nhập kho và hủy phiếu; kiểm tra trạng thái, người tạo và quyền tương ứng.
- Khi xác nhận, cập nhật tồn theo kho/sản phẩm/lô, lưu ngày sản xuất và hạn sử dụng, tính lại giá vốn bình quân và hoàn tất phiếu trong cùng quy trình giao dịch.
- Thêm API danh sách phiếu nhập có phân trang và bộ lọc; bổ sung lọc tồn kho theo mã lô, ngày sản xuất và hạn sử dụng. Tìm mã lô có escape ký tự wildcard.
- Cập nhật chính sách phân quyền và tài liệu quyền hạn.

Các file chính:
- `src/main/kotlin/com/sis/backend/dto/CreateTransactionRequest.kt`, `dto/TransactionWorkflowDto.kt`, `serializer/RequestBigDecimalSerializer.kt`
- `src/main/kotlin/com/sis/backend/repository/TransactionRepository.kt`, `service/TransactionService.kt`
- `src/main/kotlin/com/sis/backend/controller/TransactionController.kt`, `routes/TransactionRoutes.kt`, `routes/ApiRoutes.kt`
- `src/main/kotlin/com/sis/backend/repository/InventoryRepository.kt`, `controller/InventoryController.kt`, `dto/FilterDto.kt`
- `src/main/kotlin/com/sis/backend/security/RolePolicy.kt`

### Android — `sis-android/app`

- Form tạo phiếu gửi đúng loại `IMPORT`, cho phép lưu nháp rỗng, kiểm tra số lượng/đơn giá và nhập mã lô, ngày sản xuất, hạn sử dụng.
- Dùng lại form để sửa phiếu DRAFT; màn hình chi tiết có thao tác gửi duyệt, duyệt/từ chối và xác nhận nhập. Nút duyệt/từ chối chỉ hiển thị với ADMIN.
- Màn hình phiếu nhập tải danh sách từ API riêng nên hiển thị được cả DRAFT rỗng; thêm phân trang danh sách.
- Bổ sung bộ lọc tồn kho theo mã lô, ngày sản xuất và hạn sử dụng.

Các file chính:
- `app/src/main/java/com/sis/android/data/model/TransactionImport.kt`, `data/model/TransactionRequest.kt`
- `app/src/main/java/com/sis/android/data/remote/ApiService.kt`, `data/repository/InventoryRepository.kt`
- `app/src/main/java/com/sis/android/ui/viewmodel/InventoryViewModel.kt`
- `app/src/main/java/com/sis/android/ui/transactions/TransactionFormScreen.kt`, `TransactionDetailScreen.kt`, `ReceiptsDashboardScreen.kt`
- `app/src/main/java/com/sis/android/ui/inventory/InventoryModuleHost.kt`, `InventoryScreen.kt`, `InventoryFilterBottomSheet.kt`

## Kiểm thử

- Backend: thêm `TransactionDraftServiceTest`, `CreateTransactionRequestTest`, `TransactionImportRoutesTest` và `TransactionImportWorkflowTest`.
- Android: chạy bộ unit test hiện có bằng `:app:testDebugUnitTest`.
- Đã xác nhận thành công: `sis-backend/gradlew build`, Android `:app:compileDebugKotlin` và `:app:testDebugUnitTest`.
- Test tích hợp `TransactionImportWorkflowTest` đã biên dịch nhưng chưa chạy thành công: môi trường không có database `warehouse_test` (`Unknown database 'warehouse_test'`). Vì vậy, SQL cập nhật tồn, tính giá vốn và truy vấn lọc lô chưa được xác minh bằng DB integration test trong lần kiểm tra này.

## Ghi chú

- Kiểu giao dịch hợp lệ theo schema là `IMPORT`, không phải `INBOUND`.
- Test tích hợp chỉ được chạy trên database tách biệt `warehouse_test`; không thay bằng database ứng dụng.
