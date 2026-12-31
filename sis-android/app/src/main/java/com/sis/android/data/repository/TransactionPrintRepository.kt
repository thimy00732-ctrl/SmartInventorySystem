package com.sis.android.data.repository

import com.sis.android.data.model.TransactionPrintData
import com.sis.android.data.remote.ApiService

class TransactionPrintRepository(
    private val apiService: ApiService
) {
    suspend fun getPrintData(transactionId: Long): TransactionPrintData =
        apiService.getTransactionPrintData(transactionId)
}
