package com.sis.backend.entity

enum class TransactionSubtype(val code: String, val displayName: String) {
    SALE("SALE", "Bán hàng"),
    DISPOSAL("DISPOSAL", "Hủy / Thanh lý hàng"),
    INTERNAL("INTERNAL", "Xuất chuyển nội bộ"),
    OTHER("OTHER", "Khác");

    companion object {
        fun fromCode(code: String?): TransactionSubtype? {
            if (code == null) return null
            return values().firstOrNull { it.code.equals(code, ignoreCase = true) }
        }

        fun isValidCode(code: String?): Boolean {
            return fromCode(code) != null
        }
    }
}
