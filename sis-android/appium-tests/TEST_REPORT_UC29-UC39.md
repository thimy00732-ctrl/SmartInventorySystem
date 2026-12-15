# Báo cáo kiểm thử Android E2E UC29–UC39

## 1. Cấu trúc bộ test

```text
sis-android/
├── app/
│   └── build/outputs/apk/debug/app-debug.apk
└── appium-tests/
    ├── package.json                 # npm test, npm run check
    ├── package-lock.json            # khóa phiên bản dependency
    ├── README.md                    # hướng dẫn và prerequisites
    ├── TEST_REPORT_UC29-UC39.md     # báo cáo này
    └── test/
        └── inventory.e2e.test.cjs   # helper Appium và 10 test E2E
```

`node_modules/` được npm tạo khi cài dependency và không cần đưa vào Git. Test chính gồm kiểm tra login, UC29, UC30–32, UC33, UC34–35, UC36, UC37, UC38, UC39 và quyền Staff.

## 2. Cách chạy lại test

### Yêu cầu

- JDK 17 để build Android, Node.js 22+ và npm.
- Android Emulator/device đang hoạt động, thấy trong `adb devices`.
- Appium có driver UiAutomator2 (`appium driver list --installed`).
- Backend chạy ở cổng 8080; Android Emulator truy cập backend qua `http://10.0.2.2:8080/`.
- Tài khoản Admin/Staff và dữ liệu mẫu trong database kiểm thử. Không dùng tài khoản hoặc dịch vụ production.

### Build APK và khởi động dịch vụ

```powershell
# Terminal 1, từ thư mục repository
Set-Location .\sis-android
.\gradlew.bat :app:assembleDebug
```

Nếu backend chưa chạy, khởi động backend trong terminal riêng:

```powershell
Set-Location .\sis-backend
.\gradlew.bat run
```

Khởi động Appium trong terminal khác:

```powershell
appium --address 127.0.0.1 --port 4723
```

### Cấu hình dữ liệu và chạy

Trong terminal chạy test, từ thư mục repository, đặt credentials kiểm thử bằng biến môi trường (không ghi mật khẩu thật vào file):

```powershell
$env:SIS_ADMIN_EMAIL = 'admin@example.test'
$env:SIS_ADMIN_PASSWORD = '<test-only-password>'
$env:SIS_STAFF_EMAIL = 'staff@example.test'
$env:SIS_STAFF_PASSWORD = '<test-only-password>'
$env:SIS_TEST_INVENTORY_PRODUCT = 'DEMO-IMPORT-001'
$env:SIS_TEST_TRANSACTION_ID = '7'
$env:ANDROID_UDID = 'emulator-5554' # tùy chọn
Set-Location .\sis-android\appium-tests
npm install # chỉ cần khi chưa cài dependency
npm run check
npm test
```

`SIS_TEST_TRANSACTION_CODE` vẫn được chấp nhận thay cho `SIS_TEST_TRANSACTION_ID`. Nếu thiếu tài khoản hoặc dữ liệu mẫu tương ứng, một số test sẽ bị skip. Có thể chạy riêng UC37 bằng `node --test --test-reporter=spec --test-name-pattern='UC37:' test/inventory.e2e.test.cjs`.

## 3. Kết quả tổng quan

- **Ngày chạy:** 15/12/2026
- **Suite:** Appium + Selenium WebDriver trên Android Emulator `emulator-5554`; backend local.
- **Code:** nhánh `test/my-sprint2`, nền code tại commit `40fa088` sau khi merge nhánh integration.
- **Tổng số test:** 10
- **Đạt:** 10
- **Thất bại:** 0
- **Bỏ qua:** 0
- **Dữ liệu test:** tài khoản Admin và Staff; sản phẩm mẫu SKU `DEMO-IMPORT-001`; giao dịch ID `7`.
- Mật khẩu và token không được ghi vào báo cáo.

> Một test E2E có thể bao phủ nhiều UC. Vì vậy, bảng theo UC bên dưới mô tả phạm vi test, không cộng các UC để tính lại tổng runner. PASS nghĩa là các bước UI được test đã chạy qua; không đồng nghĩa toàn bộ tiêu chí nghiệm thu API, SQL, tính toán và dữ liệu trong `docs/SPEC_inventory.md` đều đã được xác minh.

## 4. Kết quả từng test chạy

**File chứa test:** `sis-android/appium-tests/test/inventory.e2e.test.cjs` (đường dẫn tương đối từ thư mục gốc repository).

| # | Tên test | Vị trí trong file test | Kết quả | Nội dung đã chạy |
|---|---|---|---|---|
| 1 | `login form rejects empty and malformed email values` | `inventory.e2e.test.cjs:186-198` | **PASS** | Form báo lỗi với email rỗng và email sai định dạng. |
| 2 | `UC29: inventory list shows the sample product, lot, stock and availability` | `inventory.e2e.test.cjs:200-217` | **PASS** | Tìm thấy sản phẩm mẫu, thông tin lô, tồn/khả dụng và thao tác các chip trạng thái. |
| 3 | `UC34-35: alerts show low-stock and over-stock lists` | `inventory.e2e.test.cjs:219-231` | **PASS** | Mở danh sách tồn thấp và chuyển sang danh sách vượt mức. |
| 4 | `UC36: stock ledger exposes period and warehouse filters` | `inventory.e2e.test.cjs:233-248` | **PASS** | Mở sổ ghi nhận và kiểm tra các bộ lọc ngày, kho, danh mục, tìm kiếm. |
| 5 | `UC39: admin valuation shows current-cost summary` | `inventory.e2e.test.cjs:250-262` | **PASS** | Kiểm tra chú thích giá vốn hiện tại và các nhãn tổng số lượng/tổng giá trị. |
| 6 | `WAREHOUSE_STAFF can view thresholds read-only but not valuation` | `inventory.e2e.test.cjs:264-294` | **PASS** | Staff xem được ngưỡng ở chế độ chỉ đọc, không thấy nút lưu và không thấy menu định giá; mở được sổ kho. |
| 7 | `UC30-32: inventory row opens detail and validates reserved quantity` | `inventory.e2e.test.cjs:301-330` | **PASS** | Mở chi tiết SKU mẫu; kiểm tra thông tin lô/khả dụng và lỗi giữ chỗ âm hoặc vượt tồn. |
| 8 | `UC33: admin threshold form rejects maximum below minimum` | `inventory.e2e.test.cjs:332-354` | **PASS** | Nhập mức tối đa thấp hơn tối thiểu và thấy thông báo validation. |
| 9 | `UC37: transaction history filters by product, warehouse, type, dates, status and user` | `inventory.e2e.test.cjs:356-390` | **PASS** | Kiểm tra các trường lọc và áp dụng khoảng ngày hợp lệ. |
| 10 | `UC38: transaction trace shows header, status and product lines` | `inventory.e2e.test.cjs:392-409` | **PASS** | Mở giao dịch ID `7`; kiểm tra header, trạng thái, dòng sản phẩm và nhãn tổng hợp. |

## 5. Chi tiết theo UC

| UC | Test liên quan | Kết quả | Đã kiểm tra / giới hạn |
|---|---|---|---|
| **UC29 – Danh sách tồn kho** | Test UC29; test Staff | **PASS** | Tìm thấy sản phẩm mẫu, lô, nhãn tồn/khả dụng và thao tác chip trạng thái. Chưa đối chiếu số lượng hiển thị với API hoặc kiểm tra phân trang/sắp xếp. |
| **UC30 – Chi tiết tồn kho** | 1 lượt trong test UC30–32 | **PASS** | Mở chi tiết SKU `DEMO-IMPORT-001`; kiểm tra thông tin lô, ngày và công thức khả dụng được hiển thị. Chưa đối chiếu mọi giá trị chi tiết với API. |
| **UC31 – Giữ chỗ** | 1 lượt trong test UC30–32 | **PASS một phần** | Số âm và số vượt tồn đều bị từ chối đúng thông báo. Chưa kiểm tra giá trị hợp lệ, lưu thay đổi hoặc request đồng thời. |
| **UC32 – Số lượng khả dụng** | Test UC29 và UC30–32 | **PASS một phần** | Nhãn khả dụng và công thức `Tồn thực tế − Giữ chỗ` hiển thị. Chưa kiểm tra phép tính số học trên dữ liệu mẫu. |
| **UC33 – Thiết lập ngưỡng** | Test UC33; test phân quyền Staff | **PASS** | Admin thấy lỗi khi `max < min`; Staff xem được ngưỡng nhưng không có nút lưu. Chưa kiểm tra mọi biên min/max hoặc API phân quyền. |
| **UC34 – Cảnh báo tồn thấp** | Test UC34–35; test Staff | **PASS** | Màn hình cảnh báo và danh sách tồn thấp mở được. Chưa đối chiếu các sản phẩm/số liệu cảnh báo với dữ liệu backend. |
| **UC35 – Cảnh báo vượt mức** | Test UC34–35 | **PASS** | Chuyển được tab và thấy danh sách vượt mức. Chưa kiểm tra tính toán ngưỡng hoặc từng dòng kết quả. |
| **UC36 – Sổ kho** | Test UC36; test Staff | **PASS** | Mở được sổ ghi nhận và thấy các trường lọc ngày, kho, danh mục, tìm kiếm. Chưa xác minh delta, số dư đầu/cuối, tổng hoặc phân trang. |
| **UC37 – Lịch sử biến động** | 1 test UC37 | **PASS** | Các bộ lọc được hiển thị; khoảng ngày hợp lệ được áp dụng và sheet đóng. Chưa lần lượt xác minh kết quả của từng filter với dữ liệu cụ thể. |
| **UC38 – Truy vết giao dịch** | 1 test UC38 | **PASS** | Mở được giao dịch ID `7`; thấy thời gian, kho, người lập, trạng thái, chi tiết sản phẩm và nhãn tổng hợp. Chưa đối chiếu từng dòng/giá trị với API. |
| **UC39 – Giá trị tồn kho** | Test UC39; test phân quyền Staff | **PASS** | Admin thấy chú thích giá vốn hiện tại và các nhãn tổng hợp; Staff không thấy menu định giá. Chưa đối chiếu tổng tiền/số lượng với dữ liệu backend. |

## 6. Tổng hợp trạng thái theo UC

- **Test UI có kết quả PASS:** UC29–UC39; mọi UC trong phạm vi đều có ít nhất một bước UI được kiểm tra.
- **Phạm vi kiểm tra còn một phần:** các tính toán số lượng/tiền, kết quả dữ liệu của từng bộ lọc, lưu dữ liệu giữ chỗ và các biên nghiệp vụ đầy đủ chưa được xác minh bằng suite UI này.
- **Kết quả runner:** 10 test, **10 PASS / 0 FAIL / 0 SKIP**. Các test theo UC có phần bao phủ chồng lặp nên không cộng số UC để tính tổng runner.

## 7. Giới hạn và phạm vi báo cáo

- UC31 chưa kiểm tra lưu giữ chỗ với giá trị hợp lệ hoặc đồng thời; UC32 chưa đối chiếu số khả dụng bằng phép tính.
- UC34–35 kiểm tra được danh sách/tab, nhưng chưa xác minh từng cảnh báo và điều kiện ngưỡng trên dữ liệu.
- UC36 chưa kiểm tra số dư/delta; UC37 chưa chạy từng filter riêng để xác minh dữ liệu trả về.
- UC38 và UC39 kiểm tra giao diện/nhãn nhưng chưa so sánh mọi dòng, tổng số lượng hoặc tổng giá trị với API/DB.
- Đây là kết quả **suite Appium E2E Android**; không thay thế test Kotlin/backend cho validation nghiệp vụ, phân quyền endpoint, SQL hoặc tính toán tiền/tồn kho.
