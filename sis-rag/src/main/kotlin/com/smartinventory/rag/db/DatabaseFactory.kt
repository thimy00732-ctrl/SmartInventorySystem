package com.smartinventory.rag.db

import com.smartinventory.rag.config.AppConfig
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

object DatabaseFactory {
    private var connection: Connection? = null

    fun init(config: AppConfig): Connection {
        File(config.dbPath).parentFile?.mkdirs()
        File(config.uploadDir).mkdirs()

        val dllFile = File(config.sqliteVecDllPath)
        require(dllFile.exists()) {
            "Không tìm thấy sqlite-vec DLL tại: ${dllFile.absolutePath}"
        }

        val sqliteConfig = SQLiteConfig().apply {
            enableLoadExtension(true)
            enforceForeignKeys(true)
        }

        val conn = DriverManager.getConnection("jdbc:sqlite:${config.dbPath}", sqliteConfig.toProperties())

        conn.createStatement().use { stmt ->
            stmt.execute("PRAGMA foreign_keys = ON;")
            stmt.execute("PRAGMA journal_mode = WAL;")

            val normalizedDll = dllFile.absolutePath.replace("\\", "/")
            stmt.execute("SELECT load_extension('$normalizedDll');")

            stmt.executeQuery("SELECT vec_version();").use { rs ->
                if (rs.next()) {
                    println("[RAG-DB] Nạp sqlite-vec thành công. Phiên bản: ${rs.getString(1)}")
                }
            }
        }

        SchemaInitializer.createAllTables(conn, config.embeddingDimension)
        connection = conn
        return conn
    }

    fun getConnection(): Connection =
        connection ?: error("Database chưa được khởi tạo. Hãy gọi DatabaseFactory.init() trước.")
}
