package com.sis.android.ui.transactions

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sis.android.data.model.TransactionDetailItem
import com.sis.android.data.model.TransactionPrintData
import com.sis.android.data.remote.ApiService
import com.sis.android.data.repository.TransactionPrintRepository
import com.sis.android.ui.components.layout.AppHeader
import com.sis.android.ui.theme.color.CrudColors
import com.sis.android.ui.viewmodel.TransactionPrintUiState
import com.sis.android.ui.viewmodel.TransactionPrintViewModel

@Composable
fun TransactionPrintScreen(
    transactionId: Long,
    apiService: ApiService,
    onMenuClick: () -> Unit
) {
    val context = LocalContext.current
    val printViewModel: TransactionPrintViewModel = viewModel(
        key = "transaction-print-$transactionId",
        factory = TransactionPrintViewModelFactory(TransactionPrintRepository(apiService))
    )
    val state by printViewModel.state.collectAsStateWithLifecycle()
    var pageLoaded by remember(transactionId) { mutableStateOf(false) }
    var printError by remember(transactionId) { mutableStateOf<String?>(null) }
    var previewWebView by remember(transactionId) { mutableStateOf<WebView?>(null) }

    LaunchedEffect(transactionId) {
        printViewModel.load(transactionId)
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppHeader(
                title = "In phiếu kho",
                subtitle = "Xem trước và in hoặc lưu thành PDF",
                onMenu = onMenuClick
            )

            when (val current = state) {
                TransactionPrintUiState.Loading -> LoadingPrintData()
                is TransactionPrintUiState.Error -> PrintError(
                    message = current.message,
                    onRetry = { printViewModel.load(transactionId) }
                )
                is TransactionPrintUiState.Success -> {
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                        factory = { view ->
                            WebView(view).apply {
                                previewWebView = this
                                settings.javaScriptEnabled = false
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        pageLoaded = true
                                    }
                                }
                                loadDataWithBaseURL(
                                    null,
                                    transactionPrintHtml(current.data),
                                    "text/html",
                                    "UTF-8",
                                    null
                                )
                            }
                        }
                    )

                    printError?.let {
                        Text(
                            it,
                            color = CrudColors.DangerAction,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        enabled = pageLoaded,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrudColors.Primary,
                            contentColor = Color.White,
                            disabledContentColor = Color.White,
                            disabledContainerColor = CrudColors.Primary.copy(alpha = 0.55f)
                        ),
                        onClick = {
                            printError = requestSystemPrint(context, transactionId, previewWebView)
                        }
                    ) {
                        Text(
                            if (pageLoaded) "In / Lưu PDF" else "Đang chuẩn bị bản in...",
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingPrintData() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = CrudColors.Primary)
        Text("Đang tải dữ liệu in...", modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun PrintError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, color = CrudColors.DangerAction)
        TextButton(onClick = onRetry) { Text("Thử lại", color = CrudColors.Primary) }
    }
}

private fun requestSystemPrint(
    context: Context,
    transactionId: Long,
    webView: WebView?
): String? {
    return try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return "Thiết bị không hỗ trợ dịch vụ in."
        val adapter = webView?.createPrintDocumentAdapter("Phieu-kho")
            ?: return "Không tìm thấy bản xem trước để in."
        printManager.print(
            "Phieu-kho",
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build()
        )
        null
    } catch (error: Exception) {
        error.localizedMessage ?: "Không thể mở hộp thoại in."
    }
}

internal fun transactionPrintHtml(data: TransactionPrintData): String = buildString {
    append(
        """
        <!doctype html>
        <html lang="vi">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1">
          <style>
            * { box-sizing: border-box; }
            body { font-family: Arial, sans-serif; color: #172018; margin: 0; padding: 16px; font-size: 12px; background: #f3f5f0; }
            .paper { max-width: 860px; margin: 0 auto; padding: 20px; background: white; border: 1px solid #dfe5dc; border-radius: 16px; box-shadow: 0 4px 18px rgba(35, 55, 25, .08); }
            h1 { color: #2d5a00; font-size: 20px; margin: 0 0 5px; }
            .sub { color: #667064; margin-bottom: 16px; }
            .meta { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px 16px; border: 1px solid #dfe5dc; border-radius: 12px; padding: 12px; margin-bottom: 16px; }
            .meta div { overflow-wrap: anywhere; }
            table { border-collapse: collapse; width: 100%; table-layout: fixed; font-size: 10px; }
            th { background: #edf3e8; color: #2d5a00; text-align: left; }
            th, td { border: 1px solid #dfe5dc; padding: 7px 5px; vertical-align: top; overflow-wrap: anywhere; }
            .number { text-align: right; white-space: nowrap; }
            .note { margin-top: 14px; white-space: pre-wrap; }
            .signatures { display: grid; grid-template-columns: repeat(3, 1fr); gap: 24px; margin-top: 34px; text-align: center; }
            .signature { min-height: 92px; }
            .signature strong { display: block; margin-bottom: 58px; }
            .signature span { display: block; border-top: 1px solid #667064; padding-top: 5px; }
            @media screen and (max-width: 640px) {
              body { padding: 10px; }
              .paper { padding: 16px 12px; border-radius: 12px; }
              h1 { font-size: 18px; }
              .meta { grid-template-columns: 1fr; gap: 8px; }
              table { display: block; }
              thead { display: none; }
              tbody, tbody tr, tbody td { display: block; width: 100%; }
              tbody tr { margin: 10px 0; padding: 8px 12px; border: 1px solid #dfe5dc; border-radius: 12px; background: white; }
              tbody td { display: flex; justify-content: space-between; gap: 12px; padding: 8px 0; border: 0; border-bottom: 1px solid #edf0ea; text-align: right; }
              tbody td::before { content: attr(data-label); color: #667064; font-weight: 600; text-align: left; }
              tbody td:first-child { display: block; text-align: left; color: #2d5a00; font-weight: 600; }
              tbody td:first-child::before { display: block; margin-bottom: 4px; }
              tbody td:last-child { border-bottom: 0; }
              .number { white-space: normal; }
            }
            @media print {
              body { padding: 0; background: white; }
              .paper { max-width: none; padding: 0; border: 0; border-radius: 0; box-shadow: none; }
              .meta { display: block; }
              .meta div { margin: 4px 0; }
              table { display: table; table-layout: auto; font-size: 9px; }
              thead { display: table-header-group; }
              tbody { display: table-row-group; }
              tbody tr { display: table-row; margin: 0; padding: 0; border: 0; border-radius: 0; }
              tbody td { display: table-cell; padding: 5px 4px; border: 1px solid #dfe5dc; text-align: left; }
              tbody td::before { display: none; content: none; }
              .number { text-align: right; white-space: nowrap; }
            }
          </style>
        </head>
        <body>
        <main class="paper">
        """.trimIndent()
    )
    append("<h1>${data.transactionType.toVietnamesePrintType()} ${data.transactionSubtype?.let { "· ${it.toVietnamesePrintSubtype()}" }.orEmpty()}</h1>")
    append("<div class=\"sub\">Phiếu kho · ${data.status.toVietnamesePrintStatus()}</div>")
    append("<section class=\"meta\">")
    appendMeta("Kho", data.warehouseName)
    data.supplierName?.let { appendMeta("Nhà cung cấp", it) }
    data.createdByName?.let { appendMeta("Người lập", it) }
    data.approvedByName?.let { appendMeta("Người duyệt", it) }
    appendMeta("Tạo lúc", data.createdAt)
    data.submittedAt?.let { appendMeta("Gửi duyệt", it) }
    data.approvedAt?.let { appendMeta("Duyệt lúc", it) }
    data.completedAt?.let { appendMeta("Hoàn tất", it) }
    append("</section>")
    append(
        """
        <table>
          <thead><tr>
            <th>SKU / Sản phẩm</th><th>Lô</th><th class="number">SL</th>
            <th class="number">Tồn HT</th><th class="number">Thực tế</th>
            <th class="number">Chênh lệch</th><th class="number">Đơn giá</th>
            <th class="number">Thành tiền</th>
          </tr></thead><tbody>
        """.trimIndent()
    )
    data.details.forEach { detail -> appendPrintDetail(detail) }
    append("</tbody></table>")
    data.note?.takeIf(String::isNotBlank)?.let {
        append("<div class=\"note\"><strong>Ghi chú:</strong> ${it.htmlEscape()}</div>")
    }
    appendPrintSignatures(data.transactionType)
    append("</main>")
    append("</body></html>")
}

private fun StringBuilder.appendPrintSignatures(transactionType: String) {
    val thirdLabel = when (transactionType) {
        "IMPORT" -> "Người nhận hàng"
        "EXPORT" -> "Người giao hàng"
        "STOCKTAKE" -> "Người kiểm kê"
        else -> "Người liên quan"
    }
    append("<section class=\"signatures\">")
    append("<div class=\"signature\"><strong>Người lập phiếu</strong><span>Ký, ghi rõ họ tên</span></div>")
    append("<div class=\"signature\"><strong>Người duyệt</strong><span>Ký, ghi rõ họ tên</span></div>")
    append("<div class=\"signature\"><strong>$thirdLabel</strong><span>Ký, ghi rõ họ tên</span></div>")
    append("</section>")
}

private fun StringBuilder.appendMeta(label: String, value: String) {
    append("<div><strong>${label.htmlEscape()}:</strong> ${value.htmlEscape()}</div>")
}

private fun StringBuilder.appendPrintDetail(item: TransactionDetailItem) {
    append("<tr>")
    append("<td data-label=\"SKU / Sản phẩm\">${item.sku.htmlEscape()}<br>${item.productName.htmlEscape()}</td>")
    append("<td data-label=\"Lô\">${item.batchCode?.htmlEscape().orEmpty()}</td>")
    val quantity = item.quantity
        ?.stripTrailingZeros()
        ?.toPlainString()
        ?.let { "$it ${item.unit.htmlEscape()}" }
        .orEmpty()
    append("<td class=\"number\" data-label=\"SL\">$quantity</td>")
    append("<td class=\"number\" data-label=\"Tồn HT\">${item.systemQuantity?.stripTrailingZeros()?.toPlainString().orEmpty()}</td>")
    append("<td class=\"number\" data-label=\"Thực tế\">${item.actualQuantity?.stripTrailingZeros()?.toPlainString().orEmpty()}</td>")
    append("<td class=\"number\" data-label=\"Chênh lệch\">${item.differenceQuantity?.stripTrailingZeros()?.toPlainString().orEmpty()}</td>")
    append("<td class=\"number\" data-label=\"Đơn giá\">${item.unitPrice?.stripTrailingZeros()?.toPlainString().orEmpty()}</td>")
    append("<td class=\"number\" data-label=\"Thành tiền\">${item.lineValue?.stripTrailingZeros()?.toPlainString().orEmpty()}</td>")
    append("</tr>")
}

private fun String.htmlEscape(): String = replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#39;")

private fun String.toVietnamesePrintType(): String = when (this) {
    "IMPORT" -> "Phiếu nhập kho"
    "EXPORT" -> "Phiếu xuất kho"
    "TRANSFER" -> "Phiếu chuyển kho"
    "STOCKTAKE" -> "Phiếu kiểm kê"
    "ADJUSTMENT" -> "Phiếu điều chỉnh"
    else -> this.htmlEscape()
}

private fun String.toVietnamesePrintSubtype(): String = when (this) {
    "PURCHASE" -> "Mua hàng"
    "SALE" -> "Bán hàng"
    "DISPOSAL" -> "Thanh lý"
    "INTERNAL" -> "Nội bộ"
    "COUNT" -> "Kiểm đếm"
    "SURPLUS" -> "Thừa"
    "SHORTAGE" -> "Thiếu"
    "DAMAGE" -> "Hư hỏng"
    "OTHER" -> "Khác"
    else -> this.htmlEscape()
}

private fun String.toVietnamesePrintStatus(): String = when (this) {
    "DRAFT" -> "Nháp"
    "PENDING" -> "Chờ duyệt"
    "APPROVED" -> "Đã duyệt"
    "COMPLETED" -> "Hoàn tất"
    "REJECTED" -> "Từ chối"
    "CANCELLED" -> "Đã hủy"
    else -> this.htmlEscape()
}

private class TransactionPrintViewModelFactory(
    private val repository: TransactionPrintRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TransactionPrintViewModel::class.java)) {
            return TransactionPrintViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
