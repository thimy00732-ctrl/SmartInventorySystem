package com.smartinventory.rag

import com.smartinventory.rag.config.AppConfig
import com.smartinventory.rag.db.DatabaseFactory
import com.smartinventory.rag.ingestion.PdfChunkerService
import com.smartinventory.rag.llm.GeminiConfig
import com.smartinventory.rag.llm.GeminiService
import com.smartinventory.rag.repository.RagRepository
import com.smartinventory.rag.routes.ragRoutes
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.calllogging.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.PrintWriter
import java.sql.Connection
import java.sql.SQLException
import java.util.logging.Logger
import javax.sql.DataSource

fun main(args: Array<String>) {
    io.ktor.server.netty.EngineMain.main(args)
}

fun Application.module() {
    val appConfig = AppConfig.from(environment)
    var dbConn = DatabaseFactory.init(appConfig)

    install(CallLogging)
    install(ContentNegotiation) {
        json(
            json = Json {
                prettyPrint = true
                ignoreUnknownKeys = true
            },
            contentType = ContentType.Application.Json.withCharset(Charsets.UTF_8)
        )
    }

    val singleConnectionDataSource = SingleConnectionDataSource(appConfig, dbConn)
    val pdfChunkerService = PdfChunkerService()

    val geminiConfig = GeminiConfig(
        apiKey = appConfig.geminiApiKey.ifBlank {
            System.getenv("GEMINI_API_KEY").orEmpty().also {
                require(it.isNotBlank()) { "Thiếu GEMINI_API_KEY trong cấu hình hoặc biến môi trường" }
            }
        },
        embeddingModel = normalizeModel(appConfig.embeddingModel),
        chatModel = normalizeModel(appConfig.llmModel),
        embeddingDimension = appConfig.embeddingDimension
    )
    val geminiService = GeminiService(config = geminiConfig)

    val ragRepository = RagRepository(
        dataSource = singleConnectionDataSource,
        pdfChunkerService = pdfChunkerService,
        geminiService = geminiService
    )

    val uploadDir = File(appConfig.uploadDir).toPath().toAbsolutePath().normalize().toFile()
    log.info("RAG PDF uploads will be stored in ${uploadDir.absolutePath}")

    environment.monitor.subscribe(ApplicationStopped) {
        geminiService.close()
        runCatching { dbConn.close() }
    }

    routing {
        get("/health") {
            val vecVer = try {
                synchronized(dbConn) {
                    dbConn.createStatement().use { stmt ->
                        stmt.executeQuery("SELECT vec_version();").use { rs ->
                            if (rs.next()) rs.getString(1) else "unknown"
                        }
                    }
                }
            } catch (exception: SQLException) {
                log.error("Không thể đọc phiên bản sqlite-vec: ${exception.message}")
                "unavailable"
            }
            call.respond(
                HealthResponse(
                    status = if (vecVer == "unavailable") "DEGRADED" else "UP",
                    service = "sis-rag",
                    port = 8081,
                    sqliteVecVersion = vecVer,
                    embeddingDimension = appConfig.embeddingDimension
                )
            )
        }

        ragRoutes(
            ragRepository = ragRepository,
            uploadDir = uploadDir
        )
    }
}

private fun normalizeModel(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("models/")) trimmed else "models/$trimmed"
}

/**
 * Bọc một SQLite Connection duy nhất thành DataSource cho các thao tác đồng bộ/tuần tự.
 * Khi gọi conn.close() trong khối `use`, connection gốc vẫn giữ mở cho vòng đời ứng dụng.
 */
private class SingleConnectionDataSource(
    private val appConfig: AppConfig,
    private var connection: Connection
) : DataSource {

    @Synchronized
    private fun ensureOpenConnection(): Connection {
        if (connection.isClosed) {
            connection = DatabaseFactory.init(appConfig)
        }
        return connection
    }

    override fun getConnection(): Connection = ensureOpenConnection()
    override fun getConnection(username: String?, password: String?): Connection = ensureOpenConnection()

    override fun <T : Any?> unwrap(iface: Class<T>?): T {
        val conn = ensureOpenConnection()
        if (iface != null && iface.isInstance(conn)) {
            @Suppress("UNCHECKED_CAST")
            return conn as T
        }
        throw SQLException("Không thể unwrap sang ${iface?.name}")
    }

    override fun isWrapperFor(iface: Class<*>?): Boolean = iface?.isInstance(connection) == true
    override fun getLogWriter(): PrintWriter? = null
    override fun setLogWriter(out: PrintWriter?) = Unit
    override fun setLoginTimeout(seconds: Int) = Unit
    override fun getLoginTimeout(): Int = 0
    override fun getParentLogger(): Logger = Logger.getLogger(Logger.GLOBAL_LOGGER_NAME)
}

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val port: Int,
    val sqliteVecVersion: String,
    val embeddingDimension: Int
)