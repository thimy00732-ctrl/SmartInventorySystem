package com.smartinventory.rag.config

import io.ktor.server.application.*

data class AppConfig(
    val dbPath: String,
    val uploadDir: String,
    val sqliteVecDllPath: String,
    val geminiApiKey: String,
    val embeddingModel: String,
    val embeddingDimension: Int,
    val llmModel: String
) {
    companion object {
        fun from(environment: ApplicationEnvironment): AppConfig {
            val cfg = environment.config
            return AppConfig(
                dbPath = cfg.property("rag.dbPath").getString(),
                uploadDir = cfg.property("rag.uploadDir").getString(),
                sqliteVecDllPath = cfg.property("rag.sqliteVecDllPath").getString(),
                geminiApiKey = cfg.property("rag.geminiApiKey").getString(),
                embeddingModel = cfg.property("rag.embeddingModel").getString(),
                embeddingDimension = cfg.property("rag.embeddingDimension").getString().toInt(),
                llmModel = cfg.property("rag.llmModel").getString()
            )
        }
    }
}
