package com.sis.backend.config

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import javax.sql.DataSource

/**
 * Cấu hình database cho các integration tests.
 * 
 * Kết nối đến cùng server với ứng dụng, nhưng chỉ vào database warehouse_test.
 * Không chạy cleanup trên warehouse_db.
 */
object TestDatabaseConfig {
    private const val TEST_DATABASE_NAME = "warehouse_test"

    /**
     * Tạo DataSource cho test, kết nối warehouse_test.
     * 
     * Mỗi test tự quản lý dữ liệu mẫu và dọn dẹp sau khi chạy.
     */
    fun createTestDataSource(): DataSource {
        val applicationJdbcUrl = System.getenv("DB_URL")
            ?: "jdbc:mysql://localhost:3306/warehouse_db"
        val jdbcUrl = resolveTestDatabaseUrl(
            applicationJdbcUrl = applicationJdbcUrl,
            configuredTestJdbcUrl = System.getenv("TEST_DB_URL")
        )
        val config = HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            username = System.getenv("TEST_DB_USER")
                ?: System.getenv("DB_USER")
                ?: "root"
            password = System.getenv("TEST_DB_PASSWORD")
                ?: System.getenv("DB_PASSWORD")
                ?: "220305"
            driverClassName = when {
                jdbcUrl.startsWith("jdbc:mysql:") -> "com.mysql.cj.jdbc.Driver"
                jdbcUrl.startsWith("jdbc:mariadb:") -> "org.mariadb.jdbc.Driver"
                else -> error("TEST_DB_URL phải dùng MySQL hoặc MariaDB.")
            }
            
            // Pool nhỏ cho test
            maximumPoolSize = 5
            minimumIdle = 1
            connectionTimeout = 5_000
            poolName = "TestInventoryPool"
            
            // Auto-commit true cho test đơn giản
            // Test cần transaction sẽ tự setAutoCommit(false)
            isAutoCommit = true
        }

        return HikariDataSource(config)
    }

    /**
     * Dọn dữ liệu trong các bảng nghiệp vụ được integration tests sử dụng.
     * 
     * Thứ tự xóa tuân thủ foreign key constraints:
     * 1. transaction_details (FK đến transactions, products)
     * 2. transactions (FK đến warehouses, products, users, suppliers)
     * 3. inventory (FK đến warehouses, products)
     * 4. products (FK đến categories, suppliers)
     * 5. warehouses, categories, suppliers, users
     * 
     * KHÔNG xóa cấu trúc bảng, chỉ xóa dữ liệu (DELETE, không DROP).
     */
    fun cleanupTestData(dataSource: DataSource) {
        dataSource.connection.use { conn ->
            check(conn.catalog == TEST_DATABASE_NAME) {
                "Refusing cleanup: expected database '$TEST_DATABASE_NAME', connected to '${conn.catalog}'."
            }
            conn.createStatement().use { stmt ->
                // Tắt foreign key checks tạm thời
                stmt.execute("SET FOREIGN_KEY_CHECKS = 0")
                
                // Xóa dữ liệu test (giữ nguyên cấu trúc bảng)
                stmt.execute("DELETE FROM transaction_details")
                stmt.execute("DELETE FROM transactions")
                stmt.execute("DELETE FROM inventory")
                stmt.execute("DELETE FROM products")
                stmt.execute("DELETE FROM warehouses")
                stmt.execute("DELETE FROM categories")
                stmt.execute("DELETE FROM suppliers")
                stmt.execute("DELETE FROM users")
                stmt.execute("DELETE FROM refresh_tokens")
                
                // Reset AUTO_INCREMENT về 1
                stmt.execute("ALTER TABLE transaction_details AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE transactions AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE inventory AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE products AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE warehouses AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE categories AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE suppliers AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE users AUTO_INCREMENT = 1")
                stmt.execute("ALTER TABLE refresh_tokens AUTO_INCREMENT = 1")
                
                // Bật lại foreign key checks
                stmt.execute("SET FOREIGN_KEY_CHECKS = 1")
            }
        }
    }

    internal fun resolveTestDatabaseUrl(
        applicationJdbcUrl: String,
        configuredTestJdbcUrl: String?
    ): String {
        val testJdbcUrl = configuredTestJdbcUrl
            ?.takeIf(String::isNotBlank)
            ?: replaceJdbcDatabaseName(applicationJdbcUrl, "warehouse_test")
        val databaseName = jdbcDatabaseName(testJdbcUrl)
        require(databaseName == "warehouse_test") {
            "Backend tests may only connect to 'warehouse_test', not '${databaseName ?: "unknown"}'."
        }
        return testJdbcUrl
    }

    private fun replaceJdbcDatabaseName(jdbcUrl: String, databaseName: String): String {
        val optionIndex = jdbcUrl.indexOfAny(charArrayOf('?', ';')).let {
            if (it == -1) jdbcUrl.length else it
        }
        val baseUrl = jdbcUrl.substring(0, optionIndex)
        val options = jdbcUrl.substring(optionIndex)
        val schemeIndex = baseUrl.indexOf("://")
        require(schemeIndex >= 0) { "DB_URL phải là URL JDBC MySQL hoặc MariaDB." }
        val databaseSeparator = baseUrl.indexOf('/', schemeIndex + 3)
        require(databaseSeparator >= 0 && databaseSeparator < baseUrl.lastIndex) {
            "DB_URL phải chỉ định tên database."
        }
        return baseUrl.substring(0, databaseSeparator + 1) + databaseName + options
    }

    private fun jdbcDatabaseName(jdbcUrl: String): String? {
        if (!jdbcUrl.startsWith("jdbc:mysql://") && !jdbcUrl.startsWith("jdbc:mariadb://")) {
            return null
        }
        val urlWithoutOptions = jdbcUrl.substringBefore('?').substringBefore(';')
        val schemeIndex = urlWithoutOptions.indexOf("://")
        if (schemeIndex < 0) return null
        val databaseSeparator = urlWithoutOptions.indexOf('/', schemeIndex + 3)
        if (databaseSeparator < 0) return null
        return urlWithoutOptions.substring(databaseSeparator + 1).takeIf(String::isNotBlank)
    }

    /**
     * Kiểm tra kết nối đến warehouse_test có hoạt động không.
     * 
     * @return true nếu kết nối thành công, false nếu thất bại.
     */
    fun testConnection(): Boolean {
        return try {
            createTestDataSource().connection.use { conn ->
                conn.createStatement().use { stmt ->
                    stmt.executeQuery("SELECT 1").use { rs ->
                        rs.next() && rs.getInt(1) == 1
                    }
                }
            }
        } catch (e: Exception) {
            println("❌ TestDatabaseConfig: Không kết nối được warehouse_test")
            println("   Lỗi: ${e.message}")
            false
        }
    }
}
