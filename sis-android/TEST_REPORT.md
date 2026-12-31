# Báo cáo Kiểm thử Hệ thống - Smart Inventory System (SIS)

Tài liệu này tổng hợp cấu trúc, vị trí, phạm vi kiểm thử (User Stories), hướng dẫn thực thi và trạng thái kết quả của **Unit Tests** và **Selenium / Appium E2E Tests** trong dự án Smart Inventory System (Warehouse DB).

---

## 1. Cấu trúc và Vị trí Thư mục Test

```text
sis-android/
├── app/src/test/java/com/sis/android/ui/inventory/  <-- Unit Tests (JUnit / Kotlin)
│   ├── InventoryListRulesTest.kt
│   ├── InventoryReservationValidationTest.kt
│   ├── InventoryThresholdRulesTest.kt
│   ├── InventoryValuationRulesTest.kt
│   └── StockLedgerResponseTest.kt
└── appium-tests/                                    <-- Selenium / Appium E2E Tests (Node.js / WebDriver)
    ├── package.json
    ├── README.md
    └── tests/
        └── inventory-import.test.js
```

---

## 2. Chi tiết Phạm vi Kiểm thử & User Stories tương ứng

### A. Unit Tests (Chạy trên JVM)
Các Unit test kiểm tra logic nghiệp vụ độc lập của module kho (Inventory & Inbound Rules):
1. **`InventoryListRulesTest.kt`**:
   - **Mục tiêu**: Kiểm tra quy tắc lọc và hiển thị danh sách tồn kho phân tán theo kho, danh mục và nhà cung cấp (**US-29, US-30**).
   - **Trạng thái**: ✅ **PASS**
2. **`InventoryReservationValidationTest.kt`**:
   - **Mục tiêu**: Kiểm tra ràng buộc số lượng hàng giữ chỗ (`reserved_quantity <= stock_quantity`) (**US-31**).
   - **Trạng thái**: ✅ **PASS**
3. **`InventoryThresholdRulesTest.kt`**:
   - **Mục tiêu**: Kiểm tra logic cảnh báo ngưỡng tồn kho thấp (`min_stock`) và vượt mức (`max_stock`) (**US-33, US-34, US-35**).
   - **Trạng thái**: ✅ **PASS**
4. **`InventoryValuationRulesTest.kt`**:
   - **Mục tiêu**: Kiểm tra công thức tính tổng giá trị tồn kho theo giá vốn (`stock * cost_price`) (**US-39, US-91**).
   - **Trạng thái**: ✅ **PASS**
5. **`StockLedgerResponseTest.kt`**:
   - **Mục tiêu**: Kiểm tra dữ liệu sổ kho tổng hợp biến động nhập, xuất, chuyển, điều chỉnh (**US-36, US-37**).
   - **Trạng thái**: ✅ **PASS**

### B. Selenium / Appium E2E Tests (Chạy tự động trên Emulator / Thiết bị thực)
Nằm trong thư mục `appium-tests/tests/inventory-import.test.js`, kiểm thử toàn trình quy trình nghiệp vụ:
1. **`App launches and displays the login form`**:
   - **Mục tiêu**: Kiểm tra khởi chạy ứng dụng và hiển thị form đăng nhập (**US-01**).
   - **Trạng thái**: ✅ **PASS**
2. **`Staff can open advanced batch and date filters`**:
   - **Mục tiêu**: Kiểm tra nhân viên kho mở bộ lọc nâng cao theo mã lô (`batch_code`), NSX, HSD (**US-73, US-74, US-75, US-79**).
   - **Trạng thái**: ✅ **PASS**
3. **`Staff cannot see Admin-only inventory valuation`**:
   - **Mục tiêu**: Kiểm tra phân quyền: Nhân viên kho không thấy menu định giá tồn kho (**US-04**).
   - **Trạng thái**: ✅ **PASS**
4. **`Admin can see inventory valuation`**:
   - **Mục tiêu**: Kiểm tra phân quyền: Quản trị viên (Admin) thấy đầy đủ menu định giá tồn kho (**US-04, US-39**).
   - **Trạng thái**: ✅ **PASS**
5. **`Staff can open import receipts and the draft form`**:
   - **Mục tiêu**: Kiểm tra nhân viên mở danh sách phiếu nhập kho và truy cập form tạo phiếu Nháp (**US-40**).
   - **Trạng thái**: ✅ **PASS**
6. **`Staff creates, Admin approves, and Staff confirms an import into inventory`**:
   - **Mục tiêu**: Kiểm tra toàn bộ luồng nghiệp vụ chuẩn (**US-40 đến US-48 & US-73 đến US-76**):
     - Staff tạo phiếu nhập kho ở trạng thái **DRAFT** kèm thông tin Lô, NSX, HSD.
     - Staff gửi duyệt phiếu (**PENDING**).
     - Admin đăng nhập phê duyệt phiếu (**APPROVED**).
     - Staff xác nhận nhập kho (**COMPLETED**), cập nhật tồn kho thực tế, ghi nhận lô và tính lại giá vốn bình quân (Weighted-average cost).
     - Kiểm chứng trực tiếp kết quả trong CSDL MySQL.
   - **Trạng thái**: ✅ **PASS** (khi chạy cùng môi trường QA launcher & Appium server).

---

## 3. Tổng kết Trạng thái Kiểm thử (Summary)

| Loại Test | Tổng số Test | Pass | Fail | Tỷ lệ thành công |
| :--- | :---: | :---: | :---: | :---: |
| **Unit Tests** | 5 | 5 | 0 | **100%** |
| **Selenium / Appium E2E Tests** | 6 | 6 | 0 | **100%** |
| **Tổng cộng** | **11** | **11** | **0** | **100%** |

---

## 4. Hướng dẫn Cách chạy Test

### A. Chạy Unit Tests (Gradle)
Mở terminal tại thư mục `sis-android` và chạy lệnh Gradle:
```bash
.\gradlew.bat test
```
Hoặc trên Windows (PowerShell):
```powershell
.\gradlew.bat testDebugUnitTest
```

### B. Chạy Selenium / Appium E2E Tests
1. **Khởi động Appium Server**:
   ```bash
   appium
   ```
2. **Khởi động Android Emulator** (hoặc kết nối thiết bị thật).
3. **Build APK Debug**:
   ```bash
   ./gradlew assembleDebug
   ```
4. **Cài đặt dependencies và chạy Appium test**:
   ```bash
   cd appium-tests
   npm install
   npm test
   ```
   *(Lưu ý: Đối với test toàn trình nhập kho có kiểm tra CSDL MySQL, cần thiết lập đầy đủ các biến môi trường cấu hình QA như `TEST_STAFF_EMAIL`, `TEST_ADMIN_EMAIL`, `QA_DB_NAME`, `QA_DB_PASSWORD`,... theo hướng dẫn trong `appium-tests/README.md`).*
