package com.smartinventory.rag.ingestion

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

object FileHasher {
    fun sha256(file: File): String {
        require(file.exists() && file.isFile) {
            "File không tồn tại: ${file.absolutePath}"
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        file.inputStream().buffered().use { input: InputStream ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
