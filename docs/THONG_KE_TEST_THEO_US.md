# Thống kê test theo User Story

Tài liệu này kiểm kê các test và bộ kiểm thử hiện có trong repository, đối chiếu với US-01 đến US-115 tại [product_backlog_user_stories_warehouse_db.md](./product_backlog_user_stories_warehouse_db.md).

## Phạm vi và cách đọc

- Đây là kiểm kê tĩnh từ tên, nội dung test và các collection hiện có; **không phải kết quả chạy test**. Không thể suy ra test đã pass chỉ vì test source hoặc collection tồn tại.
- **Trực tiếp**: test có gắn rõ US hoặc kiểm tra gần như trực tiếp hành vi của US.
- **Liên quan**: test kiểm tra một phần logic/hành vi liên quan, nhưng không chứng minh đã bao phủ toàn bộ acceptance criteria.
- **Chưa tìm thấy**: chưa tìm được test có bằng chứng phù hợp trong các thư mục đã kiểm tra.
- Một test được nhắc ở nhiều US vì có thể dùng chung luồng. Một test tổng hợp không đồng nghĩa mọi tiêu chí của từng US đều đã được kiểm tra.

## Thống kê tổng quan

### Mức độ bao phủ theo User Story

| Mức độ | Số US | Tỷ lệ trên 115 US |
|---|---:|---:|
| Có test trực tiếp | 40 | 34.8% |
| Có test liên quan nhưng chưa đủ chứng minh toàn bộ US | 67 | 58.3% |
| Chưa tìm thấy test | 8 | 7.0% |
| **Có ít nhất test liên quan** | **107** | **93.0%** |

### Số US có test theo loại

Mỗi US chỉ được đếm một lần trong từng loại, nhưng có thể xuất hiện ở nhiều loại test; vì vậy các dòng **không cộng thành 115**.

| Loại test | Số US có loại test này |
|---|---:|
| Backend unit/service/security/DTO/util | 74 |
| Backend database/repository | 44 |
| Backend route/API | 30 |
| RAG unit | 4 |
| RAG database | 7 |
| Android JVM | 41 |
| Android instrumentation/UI | 2 |
| Appium E2E | 17 |
| Postman collection/request | 40 |

### Số lượng test source trong repository

Các con số dưới đây là số file và số khai báo test tĩnh trong source, **không phải số test đã chạy/pass**. Với Kotlin, số khai báo đếm annotation `@Test` và các annotation test phổ biến; test parameterized có thể chạy nhiều case hơn số khai báo.

| Nhóm | File test | Khai báo test / artifact |
|---|---:|---:|
| Backend Kotlin | 60 | 325 khai báo test |
| RAG Kotlin | 5 | 22 khai báo test |
| Android JVM | 29 | 96 khai báo test |
| Android instrumentation | 1 | 3 khai báo test |
| Appium | 2 | 24 khối `it()`/`test()` |
| Postman | — | 60 collection/request artifacts |

## Loại test

| Nhãn | Ý nghĩa |
|---|---|
| BE-Unit | Backend unit/service/security/DTO/util test; thường cô lập logic hoặc mock dependency. |
| BE-DB | Backend repository/workflow test dùng database test; kiểm tra truy vấn và tích hợp dữ liệu. |
| BE-API | Backend route/API test bằng Ktor `testApplication`; nhiều test dùng service mock. |
| RAG-Unit | Test đơn vị của dịch vụ RAG (chunking, tìm kiếm, LLM). |
| RAG-DB | Test repository/index của RAG trên SQLite. |
| Android-JVM | Test JVM trong `sis-android/app/src/test`; kiểm tra rule, ViewModel, format hoặc HTML. |
| Android-UI | Android instrumentation test trong `sis-android/app/src/androidTest`. |
| Appium-E2E | Kịch bản end-to-end qua ứng dụng Android/Appium. |
| Postman | Request/collection có thể chứa assertion hoặc mô tả kịch bản API; chưa xác nhận đã được chạy trong lần kiểm kê này. |

## Danh mục test source chính

Các mã trong bảng đối chiếu phía dưới trỏ đến những nhóm file sau:

| Mã | Test source |
|---|---|
| AUTH | Backend: [LoginSecurityBugTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/LoginSecurityBugTest.kt), [PasswordSecurityTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/PasswordSecurityTest.kt), [AuthServiceInactiveAccountTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/AuthServiceInactiveAccountTest.kt), [AuthRoutesInactiveAccountTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/AuthRoutesInactiveAccountTest.kt), [AuthenticationInactiveAccountTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/security/AuthenticationInactiveAccountTest.kt), [JwtServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/security/JwtServiceTest.kt). |
| PRODUCT | [ProductServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ProductServiceTest.kt), [ProductUseCase12RoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/ProductUseCase12RoutesTest.kt). |
| CATEGORY | [CategoryServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/CategoryServiceTest.kt). |
| SUPPLIER | [SupplierServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/SupplierServiceTest.kt). |
| INVENTORY | Backend: [InventoryServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/InventoryServiceTest.kt), [InventoryRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/InventoryRepositoryTest.kt), [InventoryRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/InventoryRoutesTest.kt), [ReservedQuantityServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ReservedQuantityServiceTest.kt), [ReservedQuantityTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/ReservedQuantityTest.kt), [ThresholdServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ThresholdServiceTest.kt), [ThresholdServiceUnitTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ThresholdServiceUnitTest.kt), [ThresholdRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/ThresholdRoutesTest.kt), [AlertRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/AlertRepositoryTest.kt), [InventoryExpiryAlertServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/InventoryExpiryAlertServiceTest.kt). |
| LEDGER | [StockLedgerRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/StockLedgerRepositoryTest.kt), [StockLedgerRepositoryParameterBindingTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/StockLedgerRepositoryParameterBindingTest.kt), [DeltaCalculatorTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/util/DeltaCalculatorTest.kt), [TransactionRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/TransactionRepositoryTest.kt). |
| IMPORT | [TransactionDraftServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/TransactionDraftServiceTest.kt), [TransactionImportRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/TransactionImportRoutesTest.kt), [TransactionImportWorkflowTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/TransactionImportWorkflowTest.kt). Workflow test ghi rõ phạm vi US-40 đến US-48. |
| EXPORT | Backend: [ExportTransactionServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ExportTransactionServiceTest.kt), [StockOutSubtypeServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutSubtypeServiceTest.kt), [StockOutItemServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutItemServiceTest.kt), [StockOutUpdateDraftServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutUpdateDraftServiceTest.kt), [StockOutSubmitApprovalServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutSubmitApprovalServiceTest.kt), [StockOutApproveRejectServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutApproveRejectServiceTest.kt), [StockOutAvailableStockServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutAvailableStockServiceTest.kt), [StockOutCompleteServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutCompleteServiceTest.kt), [StockOutCancelServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutCancelServiceTest.kt), [StockOutHistoryServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutHistoryServiceTest.kt), [TransactionInactiveExportProductServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/TransactionInactiveExportProductServiceTest.kt). |
| STOCKTAKE | Backend: [StocktakeServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StocktakeServiceTest.kt), [StocktakeRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/StocktakeRepositoryTest.kt), [StocktakeRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/StocktakeRoutesTest.kt). Android: [StocktakeUiRulesTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/stocktake/StocktakeUiRulesTest.kt), [StocktakeViewModelTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/viewmodel/StocktakeViewModelTest.kt). |
| EXPIRY-FEFO | [FefoRecommendationServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/FefoRecommendationServiceTest.kt), [StockOutExpiredCheckServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/StockOutExpiredCheckServiceTest.kt), Android [FefoRecommendationValidationTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/transactions/FefoRecommendationValidationTest.kt), [InventoryExpiryAlertValidationTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/transactions/InventoryExpiryAlertValidationTest.kt), [StockOutExpiredCheckValidationTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/transactions/StockOutExpiredCheckValidationTest.kt). |
| RAG | Backend [RagRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/rag/routes/RagRoutesTest.kt); RAG service: [RagRepositoryTest.kt](../sis-rag/src/test/kotlin/com/smartinventory/rag/repository/RagRepositoryTest.kt), [HybridSearchTest.kt](../sis-rag/src/test/kotlin/com/smartinventory/rag/repository/HybridSearchTest.kt), [GeminiServiceTest.kt](../sis-rag/src/test/kotlin/com/smartinventory/rag/llm/GeminiServiceTest.kt), [TextChunkerTest.kt](../sis-rag/src/test/kotlin/com/smartinventory/rag/ingestion/TextChunkerTest.kt), [ChunkFtsIndexTest.kt](../sis-rag/src/test/kotlin/com/smartinventory/rag/db/ChunkFtsIndexTest.kt). Android: [AssistantSourcesGroupingTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/assistant/AssistantSourcesGroupingTest.kt). |
| DASHBOARD | Backend [DashboardServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/DashboardServiceTest.kt), [DashboardRepositoryTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/DashboardRepositoryTest.kt), [DashboardTopMovingProductsTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/DashboardTopMovingProductsTest.kt), [DashboardTransactionStatisticsTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/repository/DashboardTransactionStatisticsTest.kt); Android [DashboardRulesTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/dashboard/DashboardRulesTest.kt), [DashboardScreenTest.kt](../sis-android/app/src/androidTest/java/com/sis/android/ui/dashboard/DashboardScreenTest.kt). |
| REPORT | [ReportCalculationsTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ReportCalculationsTest.kt), [ReportServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ReportServiceTest.kt), [ReportExportServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/ReportExportServiceTest.kt), [ReportPaginationParameterTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/ReportPaginationParameterTest.kt). |
| PRINT | Backend [TransactionPrintServiceTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/TransactionPrintServiceTest.kt), [TransactionPrintIntegrationTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/service/TransactionPrintIntegrationTest.kt), [TransactionPrintRoutesTest.kt](../sis-backend/src/test/kotlin/com/sis/backend/routes/TransactionPrintRoutesTest.kt); Android [TransactionPrintHtmlTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/transactions/TransactionPrintHtmlTest.kt), [TransactionPrintViewModelTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/viewmodel/TransactionPrintViewModelTest.kt). |
| ANDROID | Android JVM test sources nằm trong [sis-android/app/src/test](../sis-android/app/src/test); các test liên quan theo nhóm được nêu cụ thể ở các mã trên. |
| APPIUM | [inventory-import.test.js](../sis-android/appium-tests/tests/inventory-import.test.js), [train-agent-fixbug.test.js](../sis-android/appium-tests/tests/train-agent-fixbug.test.js). |
| POSTMAN | Các collection dashboard: [Dashboard](../postman/collections/Dashboard.postman_collection.json), [US-90](../postman/collections/US-90%20Product%20Statistics.postman_collection.json), [US-91](../postman/collections/US-91%20Inventory%20Value.postman_collection.json), [US-92](../postman/collections/US-92%20Low%20Stock.postman_collection.json), [US-93](../postman/collections/US-93%20Overstock.postman_collection.json), [US-94](../postman/collections/US-94%20Expiring%20Inventory.postman_collection.json); kiểm kê [SmartInventory-Stocktake](../postman/collections/SmartInventory-Stocktake.postman_collection.json); các request nghiệp vụ khác trong [CollectionSmartInventorySystem-API-Testing](../postman/collections/CollectionSmartInventorySystem-API-Testing). |

Postman collection/request artifacts là kịch bản được lưu trong repository; số artifact không đồng nghĩa số test case hay số lần chạy.

## Đối chiếu từng User Story

| US | Loại test tìm thấy | Mức độ | Test source / ghi chú |
|---|---|---|---|
| US-01 | BE-Unit, BE-API | Liên quan | AUTH kiểm tra BCrypt và tài khoản inactive. Chưa thấy test bao phủ trọn luồng login thành công, cấp access/refresh token và nhánh mật khẩu tạm theo toàn bộ AC. |
| US-02 | — | Chưa tìm thấy | Chưa thấy test thu hồi refresh token/logout. |
| US-03 | — | Chưa tìm thấy | Chưa thấy test CRUD/list user theo quyền và bộ lọc. |
| US-04 | — | Chưa tìm thấy | Chưa thấy test gán role cho user. |
| US-05 | — | Chưa tìm thấy | Chưa thấy test đọc/cập nhật profile self-service. |
| US-06 | BE-Unit | Liên quan | AUTH có kiểm tra bảo mật mật khẩu; chưa thấy test API đổi mật khẩu và thu hồi token sau đổi. |
| US-07 | BE-Unit | Liên quan | AUTH kiểm tra JWT, tài khoản inactive và một số hành vi xác thực; chưa thấy test ma trận quyền đầy đủ cho mọi route hoặc middleware `must_change_password`. |
| US-08 | BE-Unit | Liên quan | PRODUCT kiểm tra tạo sản phẩm/validation; chưa thấy test route create hoặc kiểm tra quyền ADMIN trực tiếp. |
| US-09 | BE-Unit | Liên quan | PRODUCT kiểm tra danh sách/phân trang; chưa thấy route test riêng cho danh sách sản phẩm. |
| US-10 | BE-Unit | Liên quan | PRODUCT có lấy chi tiết; INVENTORY kiểm tra chi tiết tồn. Chưa thấy một test tổng hợp toàn bộ chi tiết theo kho/lô. |
| US-11 | BE-Unit | Liên quan | PRODUCT kiểm tra update sản phẩm; chưa thấy test riêng cho cập nhật mọi trường và role. |
| US-12 | BE-Unit, BE-API, Appium-E2E | Liên quan | PRODUCT kiểm tra deactivate và cảnh báo khi còn tồn; ProductUseCase12RoutesTest/Appium bao phủ một số nhánh deactivate. |
| US-13 | BE-Unit, Android-JVM | Liên quan | PRODUCT kiểm tra lookup SKU/barcode; Android [InventoryListRulesTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/inventory/InventoryListRulesTest.kt) kiểm tra tìm theo barcode. |
| US-14 | BE-Unit, Android-JVM | Liên quan | PRODUCT kiểm tra truy vấn danh sách; Android InventoryListRulesTest kiểm tra lọc danh mục và sort. Chưa thấy test cho toàn bộ filter/sort API. |
| US-15 | BE-Unit | Liên quan | PRODUCT kiểm tra trùng SKU và barcode khi tạo; chưa thấy test route cho trùng lặp khi update. |
| US-16 | — | Chưa tìm thấy | Chưa thấy test sinh barcode/QR. |
| US-17 | — | Chưa tìm thấy | Chưa thấy test tạo/in nhãn barcode/QR. |
| US-18 | BE-Unit | Liên quan | CATEGORY kiểm tra tạo danh mục và validation; chưa thấy route test. |
| US-19 | BE-Unit | Liên quan | CATEGORY kiểm tra lấy danh sách; chưa thấy route/auth test. |
| US-20 | BE-Unit | Liên quan | CATEGORY kiểm tra update; chưa thấy route test. |
| US-21 | BE-Unit, Appium-E2E | Liên quan | CATEGORY kiểm tra deactivate có điều kiện; Appium có luồng deactivation liên quan. |
| US-22 | BE-Unit | Liên quan | CATEGORY có lấy danh mục; chưa thấy test tìm kiếm theo cả tên/mô tả ở route/API. |
| US-23 | BE-Unit | Liên quan | SUPPLIER kiểm tra tạo và validation; chưa thấy route test. |
| US-24 | BE-Unit | Liên quan | SUPPLIER kiểm tra lấy danh sách; chưa thấy route/auth test. |
| US-25 | BE-Unit | Liên quan | SUPPLIER kiểm tra chi tiết; chưa thấy test chứng minh lịch sử giao dịch nhà cung cấp. |
| US-26 | BE-Unit | Liên quan | SUPPLIER kiểm tra update; chưa thấy route test. |
| US-27 | BE-Unit, Appium-E2E | Liên quan | SUPPLIER kiểm tra deactivate; Appium có kiểm tra deactivation liên quan. |
| US-28 | BE-Unit | Liên quan | SUPPLIER kiểm tra tìm theo điện thoại; chưa thấy test bao phủ đồng thời tên/điện thoại/email qua API. |
| US-29 | BE-DB, BE-API, BE-Unit | Liên quan | INVENTORY kiểm tra danh sách, filter trạng thái và route truy cập; Android InventoryListRulesTest kiểm tra lọc/sort UI. |
| US-30 | BE-DB, BE-Unit | Liên quan | INVENTORY kiểm tra chi tiết inventory và hạn dùng; chưa thấy test response bao phủ đủ reserved quantity, lot và expiry. |
| US-31 | BE-DB, BE-API, Android-JVM | Liên quan | INVENTORY kiểm tra update reserved, khóa hàng và validation; Android InventoryReservationValidationTest kiểm tra biên số lượng. |
| US-32 | BE-DB, Android-JVM | Liên quan | INVENTORY kiểm tra tồn/reserved; Android [InventoryValuationRulesTest.kt](../sis-android/app/src/test/java/com/sis/android/ui/inventory/InventoryValuationRulesTest.kt) có rule liên quan. Chưa thấy test riêng chứng minh generated `available_quantity` ở DB. |
| US-33 | BE-Unit, BE-DB, BE-API, Android-JVM | Trực tiếp | INVENTORY có test GET/PATCH, validation và role STAFF không được PATCH; Android InventoryThresholdRulesTest kiểm tra ngưỡng. |
| US-34 | BE-DB, BE-Unit, Android-JVM, Postman | Liên quan | INVENTORY AlertRepositoryTest và DASHBOARD low-stock; Postman US-92; Android kiểm tra phân loại ngưỡng. |
| US-35 | BE-DB, BE-Unit, Postman | Liên quan | INVENTORY/DASHBOARD kiểm tra overstock; Postman US-93. |
| US-36 | BE-DB, BE-Unit | Trực tiếp | LEDGER kiểm tra closing quantity, phân trang và delta giao dịch; có test tham số truy vấn. |
| US-37 | BE-DB, BE-Unit | Liên quan | LEDGER kiểm tra delta và truy vấn sổ kho; chưa thấy test route/repository cho toàn bộ tiêu chí tìm kiếm/lọc lịch sử trong US. |
| US-38 | BE-DB | Liên quan | LEDGER có test map warehouse từ header giao dịch; chưa thấy test truy vết đầy đủ người lập, người duyệt và chi tiết. |
| US-39 | BE-DB, BE-Unit, Android-JVM, Postman | Trực tiếp | Valuation service/repository tests kiểm tra tổng giá trị, filter, phân trang, BigDecimal; Postman US-91 và Android InventoryValuationRulesTest. |
| US-40 | BE-DB, BE-API, BE-Unit, Postman, Appium-E2E | Trực tiếp | IMPORT có workflow test ghi rõ US-40–48, test tạo draft và route; Postman/Appium có luồng giao dịch liên quan. |
| US-41 | BE-DB, BE-API, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48; kiểm tra thêm dòng trong luồng import. |
| US-42 | BE-DB, BE-API, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48; chưa chứng minh mọi ràng buộc ownership/state ở từng trường hợp. |
| US-43 | BE-DB, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48; chưa thấy route test độc lập cho detail. |
| US-44 | BE-DB, BE-API, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48 và có route test tạo/gửi phiếu. |
| US-45 | BE-DB, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48; chưa thấy route test riêng cho cả approve/reject role cases. |
| US-46 | BE-DB, Postman, Appium-E2E | Trực tiếp | IMPORT workflow test ghi rõ US-40–48, kiểm tra luồng xác nhận; đây là workflow test trên database. |
| US-47 | BE-DB, BE-Unit | Trực tiếp | IMPORT workflow test ghi rõ US-40–48; chưa thấy test riêng đo các trường hợp tính lại giá vốn bình quân. |
| US-48 | BE-DB, Postman | Trực tiếp | IMPORT workflow test ghi rõ US-40–48 và tìm phiếu theo sản phẩm/lô; chưa thấy route test độc lập cho toàn bộ filter. |
| US-49 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT draft service/validation, Android stock-out validation và request Postman US-49. |
| US-50 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra subtype/chuẩn hóa subtype; Android StockOutSubtypeValidationTest. |
| US-51 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra item; Android StockOutItemValidationTest; Postman có request nhiều dòng. |
| US-52 | BE-Unit, Android-JVM, Postman | Trực tiếp | StockOutAvailableStockServiceTest và Android tương ứng kiểm tra vượt tồn; Postman có request US-52. |
| US-53 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra update draft; Android StockOutUpdateDraftValidationTest; Postman có request US-53. |
| US-54 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT có submit/approval service test; Android StockOutSubmitApprovalValidationTest. |
| US-55 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra approve/reject; Android StockOutApproveRejectValidationTest. |
| US-56 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra complete; Android StockOutCompleteValidationTest. Chưa thấy một workflow DB end-to-end xuất hoàn tất. |
| US-57 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT kiểm tra cancel; Android StockOutCancelValidationTest. |
| US-58 | BE-Unit, Android-JVM, Postman | Liên quan | EXPORT có history service; chưa thấy report route test riêng bao phủ export report theo US-58. |
| US-59 | BE-DB, BE-API, Android-JVM, Postman | Trực tiếp | STOCKTAKE kiểm tra tạo draft; route tests; Android StocktakeViewModelTest và collection kiểm kê. |
| US-60 | BE-DB, BE-API, Android-JVM, Postman | Trực tiếp | STOCKTAKE kiểm tra candidates/thêm dòng; Android ViewModel test thêm candidate. |
| US-61 | BE-DB, BE-API, Android-JVM, Postman | Trực tiếp | STOCKTAKE kiểm tra ghi số đếm, kể cả zero; Android StocktakeUiRulesTest/StocktakeViewModelTest. |
| US-62 | BE-DB, Android-JVM | Trực tiếp | STOCKTAKE kiểm tra difference được sinh; Android kiểm tra rule số lượng. |
| US-63 | BE-DB, BE-API, Android-JVM | Liên quan | STOCKTAKE kiểm tra detail/candidates và Android ViewModel tải detail; chưa thấy test riêng cho toàn bộ bảng tổng hợp kết quả. |
| US-64 | BE-DB, BE-API, Android-JVM | Trực tiếp | STOCKTAKE kiểm tra approve, không cho admin duyệt stocktake của chính mình và chặn quyền staff. |
| US-65 | BE-DB | Trực tiếp | STOCKTAKE repository test kiểm tra sinh adjustment surplus/shortage khi apply. |
| US-66 | BE-DB, BE-API, Android-JVM | Trực tiếp | STOCKTAKE kiểm tra apply cập nhật inventory/ledger và các trường hợp conflict, reserved quantity. |
| US-67 | BE-DB, BE-API, Android-JVM, Postman | Liên quan | STOCKTAKE kiểm tra history và kết quả apply; backlog ghi chú chưa có liên kết bền vững để truy ngược adjustment IDs. |
| US-68 | BE-Unit, Android-JVM, Appium-E2E | Liên quan | PRODUCT kiểm tra lookup barcode/SKU; Android BarcodeScanRulesTest kiểm tra dữ liệu scanner; chưa thấy E2E chuyên biệt chứng minh toàn bộ scan-to-result. |
| US-69 | BE-Unit, Android-JVM | Liên quan | PRODUCT lookup và Android scan rules; chưa thấy UI test hiển thị chi tiết kết quả sau quét. |
| US-70 | BE-Unit, Android-JVM, Appium-E2E | Liên quan | IMPORT/EXPORT kiểm tra item/lookup liên quan; chưa tìm thấy test riêng nối scanner với thao tác thêm dòng phiếu. |
| US-71 | BE-DB, BE-API, Android-JVM, Postman | Trực tiếp | STOCKTAKE repository/route kiểm tra scan và chọn batch; Android StocktakeViewModelTest kiểm tra scan/chọn kết quả. |
| US-72 | BE-API, Android-JVM, Postman | Liên quan | STOCKTAKE có test lỗi scan; Android ViewModel test surfaced failure. Chưa thấy test riêng cho thông báo mã không tìm được ở mọi màn hình quét. |
| US-73 | BE-DB, BE-Unit | Liên quan | INVENTORY/IMPORT kiểm tra dữ liệu theo batch; chưa thấy test CRUD lô độc lập ngoài các luồng inventory/transaction. |
| US-74 | BE-DB, BE-Unit, Android-JVM | Liên quan | IMPORT/EXPORT và STOCKTAKE fixtures có manufacture date; chưa thấy test acceptance riêng cho validation/ngày sản xuất. |
| US-75 | BE-DB, BE-Unit, Android-JVM | Liên quan | EXPIRY-FEFO và workflow inventory dùng expiry date; chưa thấy một test riêng bao phủ nhập/xuất và lưu expiry end-to-end. |
| US-76 | BE-DB, BE-Unit | Liên quan | INVENTORY/LEDGER kiểm tra tồn theo kho/lô và biến động; chưa thấy test xuyên suốt mọi loại giao dịch/lô. |
| US-77 | BE-Unit, Android-JVM, Postman | Trực tiếp | InventoryExpiryAlertServiceTest, Android InventoryExpiryAlertValidationTest và Postman US-94 kiểm tra cảnh báo cận hạn. |
| US-78 | BE-Unit, Android-JVM, Postman, Appium-E2E | Trực tiếp | StockOutExpiredCheckServiceTest, Android validation và request Postman US-78 kiểm tra chặn xuất hàng hết hạn. |
| US-79 | BE-DB, Postman | Liên quan | TransactionImportWorkflowTest có tìm theo sản phẩm/lô; chưa thấy test bao phủ tìm theo mọi bộ lọc kho/hạn dùng trên endpoint lô. |
| US-80 | BE-Unit, Android-JVM, Postman | Trực tiếp | EXPIRY-FEFO có service và Android validation; transaction Postman có kịch bản FEFO liên quan. |
| US-81 | — | Chưa tìm thấy | Chưa thấy test mở/đóng chatbot hoặc điều hướng đến màn hình chatbot. |
| US-82 | BE-API, RAG-Unit, RAG-DB, Appium-E2E | Liên quan | RAG kiểm tra query, tìm kiếm và dịch vụ trả lời; chưa thấy Appium test riêng gửi câu hỏi từ UI được gắn rõ US-82. |
| US-83 | RAG-Unit, RAG-DB | Trực tiếp | RAG kiểm tra hybrid search, FTS index và repository retrieval. |
| US-84 | RAG-Unit, BE-API | Liên quan | GeminiServiceTest và RagRoutesTest kiểm tra phần sinh/trả lời; không phải kiểm chứng chất lượng câu trả lời với mọi tình huống. |
| US-85 | RAG-DB, Android-JVM | Liên quan | RagRepositoryTest kiểm tra metadata/citation; AssistantSourcesGroupingTest kiểm tra gom nhóm nguồn trên Android. |
| US-86 | BE-API, RAG-DB, Appium-E2E | Trực tiếp | RagRoutesTest/RagRepositoryTest kiểm tra chat identity, history/session ownership; Appium có case gắn CHATBOT-US-86. |
| US-87 | BE-API, RAG-DB | Trực tiếp | RAG kiểm tra role-based document access, identity lấy từ verified token và ngăn đọc session người khác. |
| US-88 | RAG-Unit | Liên quan | GeminiServiceTest kiểm tra xử lý câu trả lời; chưa thấy test đầy đủ riêng cho mọi tình huống không có tài liệu phù hợp. |
| US-89 | BE-DB, BE-Unit, Android-UI, Postman | Trực tiếp | DASHBOARD kiểm tra dữ liệu/service; Android DashboardScreenTest và Dashboard collection. |
| US-90 | BE-DB, BE-Unit, Postman | Trực tiếp | DASHBOARD kiểm tra active product count; Postman có collection US-90. |
| US-91 | BE-DB, BE-Unit, Android-JVM, Postman | Trực tiếp | Valuation tests và DashboardServiceTest; Postman US-91 có kiểm tra quyền ADMIN-only cho valuation endpoint. |
| US-92 | BE-DB, BE-Unit, Postman | Trực tiếp | DASHBOARD low stock tests và collection Postman US-92. |
| US-93 | BE-DB, BE-Unit, Postman | Trực tiếp | DASHBOARD overstock tests và collection Postman US-93. |
| US-94 | BE-DB, BE-Unit, Android-JVM, Postman | Trực tiếp | Dashboard expiring-lot tests, expiry alert tests và Postman US-94. |
| US-95 | BE-DB, Postman | Trực tiếp | DashboardTransactionStatisticsTest/DashboardRepositoryTest kiểm tra movement/quantity; backlog/test mô tả gắn US-95. |
| US-96 | BE-DB, Postman | Trực tiếp | DashboardTopMovingProductsTest kiểm tra xếp hạng; DashboardRepositoryTest và Postman dashboard liên quan. |
| US-97 | BE-DB, BE-Unit, Android-UI, Postman | Trực tiếp | DASHBOARD kiểm tra filter kho/category/date; DashboardScreenTest kiểm tra callback filter. |
| US-98 | BE-Unit | Liên quan | REPORT có phép tính closing balance và movement; chưa thấy test repository/API tích hợp đầy đủ cho báo cáo tồn kho. |
| US-99 | BE-Unit | Liên quan | REPORT kiểm tra tính toán/export dùng chung; chưa thấy test riêng dữ liệu chi tiết báo cáo nhập theo supplier. |
| US-100 | BE-Unit | Liên quan | REPORT có calculation/export chung; chưa thấy test riêng dữ liệu báo cáo xuất theo subtype. |
| US-101 | BE-Unit | Liên quan | REPORT có phép tính movement delta; chưa thấy test repository/API đầy đủ cho báo cáo biến động. |
| US-102 | BE-Unit | Liên quan | REPORT có expiry calculations; chưa thấy test riêng nội dung report các lô cận hạn. |
| US-103 | BE-Unit | Liên quan | STOCKTAKE kiểm tra chênh lệch/apply; REPORT chưa có test chuyên biệt cho report `stocktake-discrepancies`. |
| US-104 | BE-Unit, BE-API | Liên quan | ReportServiceTest kiểm tra khoảng ngày và ReportPaginationParameterTest kiểm tra tham số; chưa thấy ma trận filter/role cho từng report type. |
| US-105 | BE-Unit | Liên quan | ReportServiceTest kiểm tra một số filter/export path; chưa thấy test đầy đủ các điều kiện lọc cho mọi report. |
| US-106 | BE-Unit | Liên quan | ReportExportServiceTest xác minh cấu trúc XLSX; chưa thấy test quyền/export cho từng report type. |
| US-107 | BE-Unit | Liên quan | ReportExportServiceTest xác minh PDF; chưa thấy test quyền/export cho từng report type. |
| US-108 | BE-API, BE-Unit, Android-JVM | Trực tiếp | PRINT kiểm tra print data import và route staff truy cập; Android kiểm tra dữ liệu/HTML in. |
| US-109 | BE-API, BE-Unit, Android-JVM | Trực tiếp | PRINT kiểm tra print data export, route và nội dung HTML. |
| US-110 | BE-API, BE-Unit, Android-JVM | Trực tiếp | PRINT kiểm tra stocktake print data, generated difference và HTML. |
| US-111 | BE-Unit, BE-API | Liên quan | ReportServiceTest kiểm tra export dùng phương thức không phân trang và ReportPaginationParameterTest kiểm tra pagination; chưa thấy test chuyên biệt theo role cho mọi report. |
| US-112 | — | Chưa tìm thấy | Chưa tìm thấy test route/collection rõ ràng cho `GET /api/warehouses`. |
| US-113 | BE-Unit, BE-API, Appium-E2E | Liên quan | PRODUCT/CATEGORY/SUPPLIER kiểm tra deactivate/reactivate; ProductUseCase12RoutesTest kiểm tra một số lỗi deactivate/export. Chưa thấy test xóa vĩnh viễn và ràng buộc lịch sử cho cả ba entity. |
| US-114 | BE-API, RAG-DB, Appium-E2E | Trực tiếp | RAG kiểm tra tạo/đổi tên/xóa session, history isolation và identity; Appium có case lịch sử chat gắn US-86 nhưng không chứng minh toàn bộ US-114. |
| US-115 | BE-API, RAG-DB | Liên quan | RAG kiểm tra role document access, thay thế PDF lỗi, soft/permanent delete và trạng thái tài liệu ở repository; route coverage cho toàn bộ upload/update/delete chưa đầy đủ. |

## Bảng số lượng Manual Test và Auto Test theo US

Quy ước đếm cho bảng này:

- **Manual test**: số request/scenario Postman được gán cho US theo tên hoặc nội dung kịch bản. Đây là test có thể chạy thủ công, không khẳng định đã chạy.
- **Auto test**: số khai báo test tự động (`@Test`/test method, Android test hoặc Appium test) được gán theo hành vi của US.
- Một scenario/test method bao phủ nhiều US được tính trong từng US liên quan, nên tổng các hàng có thể lớn hơn số test duy nhất trong repo. Các số là số case source được nhận diện, không phải số test pass.
- Cột loại test ghi tên loại cụ thể. `0` nghĩa là chưa tìm thấy case có thể gán cho US theo quy ước trên.

| US | Tên User Story | Loại test được tìm thấy | Manual test (số case) | Auto test (số case) |
|---|---|---|---:|---:|
| US-01 | Đăng nhập | Unit; API/route | 0 | 7 |
| US-02 | Đăng xuất | — | 0 | 0 |
| US-03 | Quản lý tài khoản | — | 0 | 0 |
| US-04 | Phân quyền người dùng | — | 0 | 0 |
| US-05 | Quản lý thông tin cá nhân | — | 0 | 0 |
| US-06 | Đổi mật khẩu | Unit (bảo mật mật khẩu, liên quan) | 0 | 23 |
| US-07 | Kiểm soát truy cập | Unit; API/route | 0 | 4 |
| US-08 | Thêm sản phẩm | Unit; Postman | 2 | 9 |
| US-09 | Xem danh sách sản phẩm | Unit; Postman | 1 | 2 |
| US-10 | Xem chi tiết sản phẩm | Unit; Postman | 1 | 2 |
| US-11 | Cập nhật sản phẩm | Unit; Postman | 1 | 2 |
| US-12 | Ngừng kinh doanh sản phẩm | Unit; API/route; Postman; Appium E2E | 1 | 6 |
| US-13 | Tìm kiếm sản phẩm | Unit; Android JVM; Postman | 2 | 4 |
| US-14 | Lọc và sắp xếp sản phẩm | Android JVM; Postman | 1 | 3 |
| US-15 | Kiểm tra trùng sản phẩm | Unit; Postman | 1 | 2 |
| US-16 | Tạo mã vạch/QR | — | 0 | 0 |
| US-17 | In mã vạch/QR | — | 0 | 0 |
| US-18 | Thêm danh mục | Unit; Postman | 1 | 4 |
| US-19 | Xem danh sách danh mục | Unit; Postman | 1 | 4 |
| US-20 | Cập nhật danh mục | Unit; Postman | 1 | 3 |
| US-21 | Ngừng sử dụng danh mục | Unit; Appium E2E; Postman | 1 | 3 |
| US-22 | Tìm kiếm danh mục | Unit (liên quan) | 0 | 0 |
| US-23 | Thêm nhà cung cấp | Unit; Postman | 2 | 4 |
| US-24 | Xem danh sách nhà cung cấp | Unit; Postman | 1 | 2 |
| US-25 | Xem chi tiết nhà cung cấp | Unit | 0 | 2 |
| US-26 | Cập nhật nhà cung cấp | Unit; Postman | 1 | 3 |
| US-27 | Ngừng hợp tác nhà cung cấp | Unit; Appium E2E; Postman | 1 | 2 |
| US-28 | Tìm kiếm nhà cung cấp | Unit; Postman | 1 | 2 |
| US-29 | Xem danh sách tồn kho | Unit; DB integration; API/route; Android JVM | 0 | 6 |
| US-30 | Xem chi tiết tồn kho | Unit; DB integration | 0 | 2 |
| US-31 | Theo dõi hàng giữ chỗ | Unit; DB integration; API/route; Android JVM | 0 | 10 |
| US-32 | Tính số lượng khả dụng | DB integration; Android JVM (liên quan) | 0 | 0 |
| US-33 | Thiết lập ngưỡng tồn kho | Unit; DB integration; API/route; Android JVM | 0 | 18 |
| US-34 | Cảnh báo tồn kho thấp | DB integration; Unit; Postman | 0 | 10 |
| US-35 | Cảnh báo tồn kho vượt mức | DB integration; Unit; Postman | 0 | 13 |
| US-36 | Xem sổ kho | DB integration; Unit | 0 | 13 |
| US-37 | Tra cứu lịch sử biến động | DB integration; Unit | 0 | 10 |
| US-38 | Truy vết giao dịch tồn kho | DB integration | 0 | 1 |
| US-39 | Tính giá trị tồn kho | DB integration; Unit; Android JVM; Postman | 0 | 21 |
| US-40 | Tạo phiếu nhập kho | Unit; DB integration; API/route | 0 | 4 |
| US-41 | Thêm sản phẩm vào phiếu nhập | DB integration | 0 | 1 |
| US-42 | Cập nhật phiếu nhập | DB integration | 0 | 1 |
| US-43 | Xem chi tiết phiếu nhập | DB integration | 0 | 1 |
| US-44 | Gửi duyệt phiếu nhập | DB integration; API/route | 0 | 1 |
| US-45 | Phê duyệt phiếu nhập | DB integration; API/route | 0 | 1 |
| US-46 | Xác nhận nhập kho | DB integration | 0 | 1 |
| US-47 | Tính giá vốn bình quân | DB integration | 0 | 1 |
| US-48 | Xem lịch sử nhập kho | DB integration | 0 | 1 |
| US-49 | Tạo phiếu xuất kho | Unit; Android JVM; Postman | 10 | 6 |
| US-50 | Chọn loại xuất kho | Unit; Android JVM; Postman | 3 | 10 |
| US-51 | Thêm sản phẩm vào phiếu xuất | Unit; Android JVM; Postman | 1 | 7 |
| US-52 | Kiểm tra tồn kho khi xuất | Unit; Android JVM; Postman | 1 | 6 |
| US-53 | Cập nhật phiếu xuất | Unit; Android JVM; Postman | 1 | 6 |
| US-54 | Gửi duyệt phiếu xuất | Unit; Android JVM; Postman | 1 | 5 |
| US-55 | Phê duyệt phiếu xuất | Unit; Android JVM; Postman | 2 | 8 |
| US-56 | Xác nhận xuất kho | Unit; Android JVM; Postman | 1 | 5 |
| US-57 | Hủy phiếu xuất | Unit; Android JVM; Postman | 1 | 9 |
| US-58 | Xem lịch sử xuất kho | Unit; Android JVM; Postman | 1 | 4 |
| US-59 | Tạo phiếu kiểm kê | Unit; DB integration; API/route; Android JVM; Postman | 3 | 7 |
| US-60 | Lập danh sách kiểm kê | DB integration; API/route; Android JVM; Postman | 1 | 5 |
| US-61 | Nhập số lượng thực tế | DB integration; API/route; Android JVM; Postman | 6 | 5 |
| US-62 | Tính chênh lệch tồn kho | DB integration; Android JVM; Postman | 4 | 5 |
| US-63 | Xem kết quả kiểm kê | DB integration; API/route; Android JVM; Postman | 1 | 3 |
| US-64 | Xác nhận kết quả kiểm kê | DB integration; API/route; Android JVM; Postman | 4 | 5 |
| US-65 | Tạo phiếu điều chỉnh tồn kho | DB integration; Postman | 5 | 5 |
| US-66 | Cập nhật tồn kho sau kiểm kê | DB integration; API/route; Android JVM; Postman | 6 | 9 |
| US-67 | Xem lịch sử kiểm kê | DB integration; API/route; Android JVM; Postman | 2 | 5 |
| US-68 | Quét mã sản phẩm | Unit; Android JVM; Appium E2E; Postman | 1 | 6 |
| US-69 | Tra cứu nhanh bằng mã | Unit; Android JVM; Postman | 1 | 6 |
| US-70 | Thêm sản phẩm vào phiếu bằng mã | Unit; Android JVM; Appium E2E (liên quan) | 0 | 1 |
| US-71 | Kiểm kê bằng mã | DB integration; API/route; Android JVM; Postman | 4 | 9 |
| US-72 | Xử lý mã không hợp lệ | API/route; Android JVM; Postman | 2 | 2 |
| US-73 | Quản lý lô hàng | DB integration; Unit (liên quan) | 0 | 1 |
| US-74 | Ghi nhận ngày sản xuất | DB integration; Unit; Android JVM (liên quan) | 0 | 0 |
| US-75 | Ghi nhận hạn sử dụng | DB integration; Unit; Android JVM; Postman | 2 | 4 |
| US-76 | Theo dõi số lượng theo lô | DB integration; Unit | 0 | 3 |
| US-77 | Cảnh báo hàng cận hạn | Unit; Android JVM; Postman | 1 | 4 |
| US-78 | Cảnh báo hàng hết hạn | Unit; Android JVM; Postman; Appium E2E | 1 | 6 |
| US-79 | Tra cứu lô hàng | DB integration; Postman (liên quan) | 0 | 1 |
| US-80 | Hỗ trợ chọn lô xuất kho | Unit; Android JVM; Postman | 1 | 3 |
| US-81 | Mở giao diện chatbot | — | 0 | 0 |
| US-82 | Nhập câu hỏi | API/route; RAG unit; RAG DB | 0 | 5 |
| US-83 | Tra cứu tài liệu nội bộ | RAG unit; RAG DB | 0 | 10 |
| US-84 | Trả lời dựa trên tài liệu | RAG unit; API/route | 0 | 5 |
| US-85 | Hiển thị nguồn tham khảo | RAG DB; Android JVM | 0 | 2 |
| US-86 | Lưu lịch sử hội thoại | API/route; RAG DB; Appium E2E | 0 | 9 |
| US-87 | Kiểm soát quyền truy cập tài liệu | API/route; RAG DB | 0 | 6 |
| US-88 | Xử lý câu hỏi không có dữ liệu | RAG unit | 0 | 1 |
| US-89 | Xem Dashboard | DB integration; Unit; Android UI; Postman | 3 | 6 |
| US-90 | Thống kê số lượng sản phẩm | DB integration; Unit; Postman | 2 | 4 |
| US-91 | Thống kê giá trị tồn kho | DB integration; Unit; Android JVM; Postman | 3 | 8 |
| US-92 | Thống kê hàng sắp hết | DB integration; Unit; Postman | 4 | 7 |
| US-93 | Thống kê hàng vượt mức tồn | DB integration; Unit; Postman | 4 | 8 |
| US-94 | Thống kê hàng cận hạn | DB integration; Unit; Android JVM; Postman | 4 | 7 |
| US-95 | Thống kê nhập – xuất | DB integration; Postman | 1 | 6 |
| US-96 | Thống kê sản phẩm biến động nhiều | DB integration; Postman | 1 | 2 |
| US-97 | Lọc dữ liệu Dashboard | DB integration; Unit; Android UI; Postman | 3 | 8 |
| US-98 | Báo cáo tồn kho | Unit | 0 | 1 |
| US-99 | Báo cáo nhập kho | Unit (liên quan) | 0 | 1 |
| US-100 | Báo cáo xuất kho | Unit (liên quan) | 0 | 1 |
| US-101 | Báo cáo biến động kho | Unit | 0 | 1 |
| US-102 | Báo cáo hàng cận hạn | Unit | 0 | 2 |
| US-103 | Báo cáo chênh lệch kiểm kê | Unit; DB integration (liên quan) | 0 | 1 |
| US-104 | Lọc báo cáo theo thời gian | Unit; API/route | 0 | 3 |
| US-105 | Lọc báo cáo theo điều kiện | Unit (liên quan) | 0 | 1 |
| US-106 | Xuất báo cáo Excel | Unit | 0 | 3 |
| US-107 | Xuất báo cáo PDF | Unit | 0 | 3 |
| US-108 | In phiếu nhập kho | Unit; DB integration; API/route; Android JVM; Postman | 1 | 6 |
| US-109 | In phiếu xuất kho | Unit; DB integration; API/route; Android JVM; Postman | 1 | 6 |
| US-110 | In phiếu kiểm kê | Unit; DB integration; API/route; Android JVM; Postman | 1 | 5 |
| US-111 | Xuất dữ liệu theo bộ lọc | Unit; API/route | 0 | 5 |
| US-112 | Danh sách kho cho dropdown | — | 0 | 0 |
| US-113 | Reactivate và xóa dữ liệu danh mục | Unit; API/route; Appium E2E; Postman | 2 | 4 |
| US-114 | Quản lý phiên chat RAG | API/route; RAG DB; Appium E2E | 0 | 10 |
| US-115 | Quản trị tài liệu RAG | API/route; RAG DB | 0 | 10 |

## Các khoảng trống đáng chú ý

- **Chưa tìm thấy test rõ ràng** cho logout (US-02), quản lý/gán role/profile (US-03–05), barcode/QR tạo nhãn (US-16–17), mở chatbot (US-81) và warehouse dropdown (US-112).
- Nhiều test hiện là service hoặc repository test; chưa có route/API coverage tương ứng cho CRUD sản phẩm/danh mục/nhà cung cấp, báo cáo, và một số luồng nhập/xuất.
- Các bộ Postman có request mang mã US là bằng chứng kịch bản được soạn, không phải bằng chứng collection đã thực thi thành công.
- Những test tổng hợp hoặc test logic tính toán không chứng minh toàn bộ acceptance criteria, quyền theo role, lỗi biên và tích hợp UI/API/DB của US đó.
