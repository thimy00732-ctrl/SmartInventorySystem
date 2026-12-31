<!--
  Tài liệu tổng quan toàn bộ dự án Smart Inventory System.
  Dùng để ghi chép kiến trúc hệ thống, module chính, dữ liệu và phạm vi nghiệp vụ
  trong giai đoạn phát triển đầu của dự án.
-->
# Smart Inventory System — Tài liệu tổng quan dự án

## 1. Mục tiêu dự án

Smart Inventory System là hệ thống quản lý kho gồm backend API, mobile client và dịch vụ RAG. Mục tiêu chính là giúp doanh nghiệp theo dõi hàng tồn kho, chứng từ nhập/xuất/điều chỉnh, cảnh báo mức tồn, tính giá trị kho và truy vết biến động hàng hóa.

Dự án hiện có ba thành phần chính:

- Backend API: Kotlin + Ktor, repository JDBC/HikariCP, chạy trên MySQL
- RAG service: dịch vụ tri thức được backend gọi qua HTTP
- Mobile client: Android Jetpack Compose, gọi API từ backend

Cấu trúc tài liệu này dựa trên code hiện có trong repo và schema tại [database/schema.sql](../database/schema.sql), đồng thời tham khảo [SPEC_inventory.md](./SPEC_inventory.md). Một số quy tắc từng ghi trong `CLAUDE.md` là mục tiêu/convention và có thể chưa khớp cách triển khai hiện tại; file này hiện không có trong worktree.

---

## 2. Tổng quan kiến trúc

### 2.1 Kiến trúc hệ thống

| Thành phần | Mô tả | Công nghệ |
|---|---|---|
| Backend API | Cung cấp API nghiệp vụ, xác thực, phân quyền, truy vấn dữ liệu và xử lý nghiệp vụ kho | Kotlin, Ktor, Gradle Kotlin DSL |
| Database nghiệp vụ | Lưu dữ liệu giao dịch, sản phẩm, kho, phiếu và người dùng | MySQL 8 |
| Android client | Giao diện thao tác danh mục, sản phẩm, tồn kho và phiếu giao dịch | Kotlin, Jetpack Compose, Retrofit |
| RAG service | Xử lý truy vấn tri thức, PDF, embedding và chat; backend proxy qua HTTP | Kotlin, Ktor, SQLite + sqlite-vec, Gemini client |
| Docs & Spec | Quy định nghiệp vụ, schema, quy ước API và luồng phát triển | Markdown |

### 2.2 Kiến trúc ứng dụng backend

Backend theo mô hình layer rõ ràng:

- `routes`: định nghĩa endpoint và gắn quyền truy cập
- `controller`: nhận request, parse tham số, gọi service
- `service`: xử lý nghiệp vụ và validation
- `repository`: truy vấn DB bằng JDBC và thao tác dữ liệu
- `mapper`: chuyển model/row thành DTO
- `entity`: model và enum nghiệp vụ; backend hiện không dùng Exposed DSL
- `dto`: request/response model JSON
- `exception`: định nghĩa lỗi và mã lỗi
- `security`: JWT, claim, role authorization

Đây là kiến trúc chuẩn hóa trong dự án, và được thể hiện rõ ở file [Application.kt](../sis-backend/src/main/kotlin/com/sis/backend/Application.kt).

---

## 3. Cấu trúc thư mục dự án

```text
SmartInventorySystem/
├─ docs/
│  ├─ API_CONVENTIONS.md
│  ├─ ARCHITECTURE.md
│  ├─ GIT_WORKFLOW.md
│  ├─ SPEC_inventory.md
│  ├─ ACCOUNTS.md
│  ├─ product_backlog_user_stories_warehouse_db.md
│  └─ PROJECT_DOCUMENTATION.md
├─ database/
│  ├─ schema.sql
│  ├─ 01_schema.sql
│  ├─ 02_seed_data.sql
│  └─ 03_test_queries.sql
├─ sis-backend/
│  ├─ src/main/kotlin/com/sis/backend/
│  ├─ src/test/kotlin/com/sis/backend/
│  ├─ build.gradle.kts
│  └─ settings.gradle.kts
├─ sis-android/
│  ├─ app/src/main/java/com/sis/android/
│  ├─ app/build.gradle.kts
│  └─ settings.gradle.kts
├─ sis-rag/
│  ├─ src/main/kotlin/com/smartinventory/rag/
│  ├─ build.gradle.kts
│  └─ data/ (SQLite runtime files)
├─ README.md
├─ CLAUDE.md
└─ .gitignore
```

### 3.1 Module backend

Module backend nằm trong [sis-backend](../sis-backend). Đây là lõi của hệ thống, chuyên xử lý:

- Authentication / authorization
- CRUD danh mục và sản phẩm
- Quản lý vật tư và nhà cung cấp
- Theo dõi tồn kho theo kho / theo lô
- Tính ngưỡng và cảnh báo
- Sổ kho và giao dịch
- Định giá tồn kho

### 3.2 Module Android

Module Android nằm trong [sis-android](../sis-android). Đây là client UI, tập trung vào:

- Đăng nhập
- Quản lý sản phẩm
- Quản lý danh mục
- Quản lý tồn kho
- Gửi dữ liệu qua Retrofit
- Scan mã vạch / trợ lý AI

### 3.3 RAG service

Module [sis-rag](../sis-rag) là dịch vụ Kotlin/Ktor riêng. Nó lưu documents/chunks/chat sessions trong SQLite, dùng `sqlite-vec` cho embedding search và gọi Gemini cho embedding/chat. Backend chính proxy các endpoint RAG cho Android.

### 3.4 Database scripts

Thư mục [database](../database) chứa các script SQL mẫu, bao gồm:

- schema cơ sở dữ liệu
- dữ liệu mẫu
- truy vấn kiểm thử

Schema hiện hành được xác định trong [database/schema.sql](../database/schema.sql). `database/01_schema.sql` cũng là script khởi tạo được seed tham chiếu; kiểm tra/đồng bộ hai file khi thay đổi cấu trúc.

---

## 4. Hệ thống nghiệp vụ

### 4.1 Tài khoản và phân quyền

Theo schema, hệ thống quản lý người dùng với 2 vai trò chính:

- `ADMIN`
- `WAREHOUSE_STAFF`

Bảng `users` lưu thông tin người dùng, mật khẩu hash, trạng thái, thời gian đăng nhập và quyền. Bảng `refresh_tokens` quản lý phiên đăng nhập theo refresh token.

Trong backend, security layer hỗ trợ xác thực JWT và kiểm tra role. Từ code, các route dùng `RoleAuthorization` và `AuthContract` để xác định người dùng, claim và quyền truy cập.

### 4.2 Quản lý danh mục

Hệ thống hỗ trợ các danh mục nghiệp vụ chính:

- `categories`: danh mục sản phẩm
- `suppliers`: nhà cung cấp
- `warehouses`: kho hàng
- `products`: sản phẩm

Đây là nền tảng cho các nghiệp vụ thực thi sau đó như tồn kho, giao dịch và cảnh báo.

### 4.3 Quản lý sản phẩm và kho

Cấu trúc dữ liệu chính:

- `products`: thông tin sản phẩm, giá vốn, giá bán, ngưỡng tối thiểu/tối đa, trạng thái hoạt động
- `warehouses`: thông tin kho, trạng thái hoạt động
- `inventory`: tồn kho theo kho-sản phẩm-lô hàng

Điểm đặc biệt:

- `inventory.stock_quantity` là số lượng tồn thực tế
- `inventory.reserved_quantity` là số lượng đang giữ chỗ
- `available_quantity` là cột sinh: `stock_quantity - reserved_quantity`
- Không ghi trực tiếp vào cột này qua nghiệp vụ, mà chỉ đọc từ DB

### 4.4 Phiếu giao dịch và sổ kho

Hệ thống lưu và xử lý các loại giao dịch:

- `IMPORT`
- `EXPORT`
- `TRANSFER`
- `STOCKTAKE`
- `ADJUSTMENT`

Mỗi phiếu có `transaction_details`, chứa chi tiết sản phẩm, số lượng, giá và các trường kiểm kê như `system_quantity`, `actual_quantity`, `difference_quantity`.

Dữ liệu này là nền tảng cho:

- sổ kho (stock ledger)
- truy vết biến động
- báo cáo tồn kho theo thời gian
- định giá và cảnh báo

### 4.5 Cảnh báo và ngưỡng

Các nghiệp vụ warning được đặc tả trong các use case Sprint 2:

- ngưỡng tồn tối thiểu / tối đa của sản phẩm
- cảnh báo hết hàng / tồn thấp
- cảnh báo quá mức
- tổng hợp cảnh báo

Logic này được định nghĩa rõ trong [SPEC_inventory.md](./SPEC_inventory.md), đặc biệt các API từ UC29 đến UC39.

---

## 5. Cơ sở dữ liệu chính

### 5.1 Bảng chính

Các bảng chính trong schema:

- `users`
- `refresh_tokens`
- `categories`
- `suppliers`
- `products`
- `warehouses`
- `inventory`
- `transactions`
- `transaction_details`

RAG documents, chunks, embeddings và sessions thuộc storage riêng của `sis-rag` (SQLite + sqlite-vec), không phải các bảng trong `database/schema.sql`. `database/01_schema.sql` còn định nghĩa các bảng RAG; hai file schema đang không đồng nhất, cần chọn/đồng bộ nguồn chuẩn khi thay đổi database.

### 5.2 Các ràng buộc quan trọng

- `products.min_stock >= 0`
- `products.max_stock >= min_stock`
- `inventory.stock_quantity >= 0`
- `inventory.reserved_quantity >= 0`
- `inventory.reserved_quantity <= stock_quantity`
- `transaction_details.quantity > 0`
- `difference_quantity` là cột sinh từ `actual_quantity - system_quantity`
- `available_quantity` là cột sinh từ `stock_quantity - reserved_quantity`

### 5.3 Ghi chú quan trọng về business rule

Theo quy ước dự án, không được tự ý cập nhật cột sinh tự động:

- `inventory.available_quantity`
- `transaction_details.difference_quantity`

Điều này là cơ sở của các quy tắc nghiệp vụ và kiểm thử trong spec.

---

## 6. Api và functional scope

### 6.1 Các API hiện có trong backend

`ApiRoutes.kt` tập trung một phần hằng số đường dẫn; nhiều route được khai báo trực tiếp trong các route module. Nhóm API hiện có:

- Inventory
  - `/api/inventory`
  - `/api/inventory/{id}`
  - `/api/inventory/by-product/{productId}`
  - `/api/inventory/{id}/reserved`
- Products thresholds
  - `/api/products/thresholds`
  - `/api/products/{id}/thresholds`
- Alerts
  - `/api/inventory/alerts/low-stock`
  - `/api/inventory/alerts/over-stock`
  - `/api/inventory/alerts/summary`
- Stock ledger
  - `/api/stock-ledger`
- Transactions
  - `/api/transactions/movements`
  - `/api/transactions/{id}`
  - `/api/transactions/{id}/print`
- Valuation
  - `/api/inventory/valuation`
  - `/api/inventory/valuation/summary`
- Stocktake
  - `/api/stocktakes`
  - `/api/stocktakes/{id}`
- Auth / danh mục
  - `/api/auth`
  - `/api/products`, `/api/categories`, `/api/suppliers`
  - `/api/warehouses` (GET hiện public)
- Dashboard / reports / RAG
  - `/api/dashboard`
  - `/api/reports`
  - `/api/rag`

Xem [API_CONVENTIONS.md](./API_CONVENTIONS.md) để biết route tiêu biểu, auth và khác biệt response. Không thêm `/api/v1` vào URL nếu route hiện tại không khai báo tiền tố đó.

### 6.2 Tập trung nghiệp vụ theo Sprint 2

Theo [SPEC_inventory.md](./SPEC_inventory.md), dự án đang phát triển theo các use case sau:

- UC29: Danh sách tồn kho
- UC30: Chi tiết tồn kho
- UC31: Giữ chỗ hàng
- UC32: Số lượng khả dụng
- UC33: Thiết lập ngưỡng
- UC34: Cảnh báo tồn thấp
- UC35: Cảnh báo vượt mức
- UC36: Sổ kho
- UC37: Di chuyển / biến động giao dịch
- UC38: Chi tiết giao dịch
- UC39: Định giá tồn kho

Backend hiện có các module/API tương ứng; mức hoàn tất của từng tiêu chí cần được đối chiếu riêng với source và test.

### 6.3 Kiểm kê kho (US59–67, US70–72, US108–110)

Các API kiểm kê dùng dữ liệu giao dịch và chi tiết giao dịch hiện có trong schema:

| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| POST | `/api/stocktakes` | ADMIN, WAREHOUSE_STAFF | Tạo phiếu kiểm kê ở trạng thái nháp |
| GET | `/api/stocktakes` | ADMIN, WAREHOUSE_STAFF | Tra cứu lịch sử; hỗ trợ `warehouseId`, `status`, `page`, `size` |
| GET | `/api/stocktakes/{id}` | ADMIN, WAREHOUSE_STAFF | Xem phiếu và các dòng kiểm kê |
| GET | `/api/stocktakes/{id}/candidates` | ADMIN, WAREHOUSE_STAFF | Liệt kê lô tồn kho hiện có để kiểm đếm |
| POST | `/api/stocktakes/{id}/items` | ADMIN, WAREHOUSE_STAFF | Thêm lô tồn kho vào phiếu |
| POST | `/api/stocktakes/{id}/scan` | ADMIN, WAREHOUSE_STAFF | Quét SKU/barcode; trả danh sách lựa chọn nếu khớp nhiều lô |
| PATCH | `/api/stocktakes/{id}/items/{detailId}/count` | ADMIN, WAREHOUSE_STAFF | Ghi số lượng thực tế, chấp nhận số 0 |
| POST | `/api/stocktakes/{id}/submit` | ADMIN, WAREHOUSE_STAFF | Gửi phiếu chờ duyệt |
| POST | `/api/stocktakes/{id}/approve` | ADMIN | Duyệt phiếu |
| POST | `/api/stocktakes/{id}/reject` | ADMIN | Từ chối phiếu |
| POST | `/api/stocktakes/{id}/apply` | ADMIN | Áp dụng chênh lệch vào tồn kho |

Luồng là `DRAFT → PENDING → APPROVED → COMPLETED`; duyệt và áp dụng là hai thao tác riêng. Chỉ các dòng tồn kho/lô đã tồn tại mới được kiểm đếm. Nếu tồn kho thay đổi sau lúc chụp số liệu hệ thống, thao tác áp dụng bị từ chối để người dùng kiểm đếm lại. Chênh lệch tạo giao dịch điều chỉnh; UC36/UC37 loại các giao dịch điều chỉnh tự sinh này khỏi tổng biến động để tránh tính cùng chênh lệch hai lần.

Các bảng quyền trên là quyền gọi API. Nhân viên chỉ sửa/thao tác dòng và gửi phiếu kiểm kê `DRAFT` do mình lập; `ADMIN` có thể thao tác phiếu của người khác nếu trạng thái cho phép. Tham khảo [PHAN_QUYEN.md](./PHAN_QUYEN.md) cho khác biệt quyền sở hữu ở từng loại phiếu.

API in giao dịch trả JSON tại `GET /api/transactions/{id}/print`. Postman collection 43 request kiểm thử luồng kiểm kê nằm tại [SmartInventory-Stocktake.postman_collection.json](../postman/collections/SmartInventory-Stocktake.postman_collection.json); collection kiểm tra cả luồng từ chối, mã không hợp lệ, số đếm âm/0, phân quyền, lịch sử và các loại phiếu in. Hai lượt điều chỉnh thiếu/thừa trên cùng lô đưa số tồn cuối về mức ban đầu, nhưng vẫn ghi các phiếu kiểm kê/điều chỉnh và làm tồn kho thay đổi tạm thời. Collection yêu cầu xác nhận rõ cơ sở dữ liệu trước các request có thể ghi dữ liệu; các kiểm thử in phiếu nhập/xuất cần có giao dịch hoàn tất tương ứng trong database.

---

## 7. Tích hợp auth và phân quyền

Chi tiết thực tế từ code dựa trên [Application.kt](../sis-backend/src/main/kotlin/com/sis/backend/Application.kt):

- `configureStatusPages()` được gọi trong module
- `ContentNegotiation` được cài đặt với JSON serialization
- JWT authentication được cài đặt và dùng bởi các route được bảo vệ
- `AuthContract` định nghĩa provider và claim; authorization kiểm tra role trong route/service

Nghiệp vụ phân quyền cố định theo role:

- `ADMIN`: có quyền thao tác ngưỡng và các chức năng quản trị
- `WAREHOUSE_STAFF`: quyền đọc và vận hành theo từng API, trạng thái phiếu và giới hạn quyền sở hữu.
- Không có bảng gán kho riêng cho người dùng trong schema hiện tại; không mô tả quyền theo một kho được phân công.
- `GET /api/warehouses` hiện public; xem [PHAN_QUYEN.md](./PHAN_QUYEN.md) để biết ngoại lệ và khác biệt API/UI.

---

## 8. Stack kỹ thuật

### 8.1 Backend

- Kotlin 2.2.20
- Gradle toolchain JDK 25; JVM target 24 theo build file backend
- Ktor 3.3.1
- HikariCP + MySQL Connector/J
- kotlinx.serialization
- JWT (Auth0)
- JUnit 5 + MockK + Ktor test host

### 8.2 Android

- Kotlin Android
- Jetpack Compose
- Retrofit + Gson
- CameraX
- ML Kit Barcode Scanning
- Lifecycle ViewModel / Compose

### 8.3 Database

- MySQL 8
- UTF-8 MB4
- Schema hiện hành: [database/schema.sql](../database/schema.sql); `database/01_schema.sql` là script khởi tạo tham chiếu

---

## 9. Quy ước phát triển và coding rules

Dự án có các quy ước được mô tả trong [SPEC_inventory.md](./SPEC_inventory.md). `CLAUDE.md` hiện không có trong worktree; các convention còn được nhắc trong tài liệu cũ không nhất thiết mô tả implementation hiện hành.

- Backend hiện dùng JDBC/HikariCP; repository/service điều phối I/O và quản lý transaction JDBC. `CLAUDE.md` còn ghi convention Exposed/`newSuspendedTransaction`, nên tài liệu hướng dẫn đó chưa đồng nhất với implementation.
- Tiền tệ dùng `BigDecimal` với scale 2, format `HALF_UP`
- SQL raw phải dùng parameter binding, không nối chuỗi
- `LIKE` phải escape `%`, `_`, `\`
- Không update cột sinh tự động
- Không dùng `SchemaUtils.create*`; schema do SQL file quản lý
- Lỗi DB constraint phải trả `400` thay vì `500`
- API trả về thông báo lỗi bằng tiếng Việt, rõ ràng
- Một số API lựa chọn dữ liệu đã tồn tại; kiểm tra route hiện hành trước khi thêm API dropdown trùng lặp.

---

## 10. Cách chạy dự án

### 10.1 Backend

1. Mở terminal trong thư mục [sis-backend](../sis-backend)
2. Đảm bảo MySQL đang chạy
3. Tạo / đồng bộ schema theo [database/schema.sql](../database/schema.sql)
4. Chạy:

```bash
./gradlew build
./gradlew test
./gradlew integrationTest
./gradlew run
```

Integration tests được cấu hình riêng trong Gradle; xác nhận datasource test trước khi chạy và không trỏ test vào cơ sở dữ liệu đang dùng thật.

### 10.2 Android

1. Mở project [sis-android](../sis-android) trong Android Studio
2. Cài đặt SDK phù hợp
3. Chạy app trên emulator hoặc thiết bị thật
4. Cấu hình base URL backend nếu cần (thường là `http://10.0.2.2:8080` trên emulator)

---

## 11. Module có trong repository

Các module hiện diện trong repository (không khẳng định mọi acceptance criteria đã hoàn tất):

- inventory & stock control
- alerting & threshold management
- valuation
- stock ledger and movement traceability

Một số module đã có code và test thực tế như:

- `InventoryController`, `InventoryService`, `InventoryRepository`
- `AlertService`, `AlertRepository`
- `ValuationService`, `ValuationRepository`
- `StocktakeService`, `StocktakeRepository` và các route kiểm kê
- test classes trong [sis-backend/src/test/kotlin/com/sis/backend](../sis-backend/src/test/kotlin/com/sis/backend)

Phạm vi và tiêu chí nghiệm thu được mô tả trong [SPEC_inventory.md](./SPEC_inventory.md); đối chiếu phần quyền/hành vi thực tế với route, service và repository trước khi kết luận mức hoàn tất.

---

## 12. Tài liệu liên quan

- [README.md](../README.md)
- `CLAUDE.md` (hiện không có trong worktree)
- [SPEC_inventory.md](./SPEC_inventory.md)
- [database/schema.sql](../database/schema.sql)
- [API_CONVENTIONS.md](./API_CONVENTIONS.md)
- [ARCHITECTURE.md](./ARCHITECTURE.md)
- [Thiết kế giao diện Android theo code hiện tại](./design/README.md)
- [Danh mục sơ đồ UML](./uml/README.md)
- [GIT_WORKFLOW.md](./GIT_WORKFLOW.md)
- [THONG_KE_TEST_THEO_US.md](./THONG_KE_TEST_THEO_US.md)

---

## 13. Kết luận

Smart Inventory System là một dự án warehouse management system hiện đại, kết hợp backend API và mobile client, tập trung vào kiểm soát hàng tồn kho, cảnh báo ngưỡng, sổ kho, giao dịch và định giá. Nó có kiến trúc phân lớp rõ ràng, quy tắc nghiệp vụ chặt chẽ, và tài liệu mô tả hệ thống đầy đủ trong các file docs của repo.

Nếu cần mở rộng trong tương lai, điểm nên ưu tiên là:

1. hoàn thiện JWT và auth policy
2. kiểm thử toàn bộ API theo spec UC29–UC39
3. mở rộng module AI / knowledge document
4. đồng bộ contract backend-mobile để tránh sai lệch dữ liệu
