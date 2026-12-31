package com.sis.android.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sis.android.data.model.RagChatSession
import com.sis.android.data.model.RagSource
import com.sis.android.data.remote.ApiService
import com.sis.android.ui.theme.color.CrudColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    apiService: ApiService,
    accountKey: String,
    onMenuClick: () -> Unit,
    isAdmin: Boolean = false,
    onManageDocuments: () -> Unit = {},
    refreshKey: Int = 0
) {
    val assistantViewModel: AssistantViewModel = viewModel(
        key = "assistant_$accountKey",
        factory = remember(apiService, accountKey) {
            AssistantViewModel.Factory(apiService)
        }
    )
    val uiState by assistantViewModel.uiState.collectAsStateWithLifecycle()
    var question by rememberSaveable { mutableStateOf("") }
    var showHistoryDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var sessionToDelete by remember { mutableStateOf<RagChatSession?>(null) }
    var sessionToRename by remember { mutableStateOf<RagChatSession?>(null) }

    LaunchedEffect(accountKey) {
        assistantViewModel.resetForAccountChange()
    }
    var renameTitle by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        assistantViewModel.loadDocuments()
    }
    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) {
            assistantViewModel.loadDocuments()
            assistantViewModel.loadChatSessions()
        }
    }
    LaunchedEffect(uiState.messages.size, uiState.isLoading) {
        val lastIndex = uiState.messages.lastIndex
        if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
    }

    fun submit() {
        if (question.isNotBlank() && !uiState.isLoading) {
            assistantViewModel.submitQuestion(question)
            question = ""
        }
    }

    Scaffold(
        containerColor = CrudColors.LightGreenBg,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CrudColors.HeaderBrush)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            Icons.Default.Menu,
                            contentDescription = "Mở menu",
                            tint = Color.White
                        )
                    }
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Inventory,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 10.dp)
                    ) {
                        Text(
                            "Trợ lý kho",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            "Tra cứu quy trình từ tài liệu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                    IconButton(
                        onClick = assistantViewModel::startNewChat,
                        enabled = !uiState.isLoading && !uiState.isCreatingSession
                    ) {
                        Icon(Icons.Default.Add, "Bắt đầu phiên chat mới", tint = Color.White)
                    }
                    IconButton(
                        onClick = {
                            assistantViewModel.loadChatSessions()
                            showHistoryDialog = true
                        },
                        enabled = !uiState.isLoading
                    ) {
                        Icon(Icons.Default.History, "Lịch sử chat", tint = Color.White)
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isAdmin) {
                    Button(
                        onClick = onManageDocuments,
                        enabled = !uiState.isLoading
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Text("  Tải tài liệu", color = Color.White)
                    }
                } else {
                    Text(
                        "Tài liệu tra cứu",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrudColors.TextPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        tint = CrudColors.HeaderStart
                    )
                    Text(
                        " ${uiState.documents.size} tài liệu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrudColors.TextSecondary
                    )
                }
            }

            if (uiState.documents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.selectedDocumentId == null,
                        onClick = { assistantViewModel.selectDocument(null) },
                        label = { Text("Tất cả") },
                        leadingIcon = {
                            Icon(Icons.Default.Description, contentDescription = null)
                        }
                    )
                    uiState.documents.forEach { document ->
                        FilterChip(
                            selected = uiState.selectedDocumentId == document.id,
                            onClick = {
                                assistantViewModel.selectDocument(document.id)
                            },
                            label = { Text(document.title.ifBlank { document.fileName }) },
                            leadingIcon = {
                                Icon(Icons.Default.Description, contentDescription = null)
                            }
                        )
                    }
                }
            } else if (uiState.isDocumentsLoading) {
                Text(
                    "Đang tải danh sách tài liệu...",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = CrudColors.TextSecondary
                )
            }

            uiState.documentsError?.let {
                Text(
                    it,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                state = listState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 16.dp,
                    vertical = 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (uiState.messages.isEmpty()) {
                    item {
                        Text(
                            text = "Xin chào! Hãy hỏi về quy trình, mã hàng hoặc cách bảo quản kho.",
                            modifier = Modifier.padding(top = 18.dp, bottom = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = CrudColors.TextSecondary
                        )
                    }
                }
                itemsIndexed(uiState.messages) { _, message ->
                    AssistantMessageCard(message)
                }
                if (uiState.isLoading || uiState.isHistoryLoading || uiState.isCreatingSession) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(22.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                if (uiState.isCreatingSession) {
                                    "Đang tạo phiên chat..."
                                } else if (uiState.isLoading) {
                                    "Đang tìm tài liệu và tạo câu trả lời..."
                                } else {
                                    "Đang mở phiên chat..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = CrudColors.TextSecondary
                            )
                        }
                    }
                }
            }

            uiState.error?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
            uiState.historyError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Hỏi về quy trình, mã hàng, nhiệt độ...") },
                    enabled = !uiState.isLoading && !uiState.isCreatingSession,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
                Button(
                    onClick = { submit() },
                    enabled = question.isNotBlank() &&
                        !uiState.isLoading &&
                        !uiState.isCreatingSession,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Gửi câu hỏi",
                        tint = Color.White
                    )
                }
            }
            Text(
                "Câu trả lời được tạo dựa trên tài liệu đã nạp",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(start = 18.dp, end = 18.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = CrudColors.TextSecondary
            )
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Lịch sử chat") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (uiState.isHistoryLoading && uiState.chatSessions.isEmpty()) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else if (uiState.chatSessions.isEmpty()) {
                        Text(
                            "Chưa có phiên chat nào.",
                            color = CrudColors.TextSecondary
                        )
                    }
                    uiState.chatSessions.forEach { session ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    assistantViewModel.openChatSession(session.sessionId)
                                    showHistoryDialog = false
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !uiState.isHistoryActionBusy
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        session.title,
                                        maxLines = 1,
                                        color = CrudColors.TextPrimary
                                    )
                                    Text(
                                        "${session.turnCount} lượt · ${session.updatedAt.replace('T', ' ').take(16)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrudColors.TextSecondary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    sessionToRename = session
                                    renameTitle = session.title
                                },
                                enabled = !uiState.isHistoryActionBusy
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Đổi tên phiên ${session.title}"
                                )
                            }
                            IconButton(
                                onClick = { sessionToDelete = session },
                                enabled = !uiState.isHistoryActionBusy
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Xóa phiên ${session.title}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    uiState.historyError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showDeleteAllDialog = true },
                    enabled = uiState.chatSessions.isNotEmpty() && !uiState.isHistoryActionBusy
                ) { Text("Xóa tất cả") }
            },
            dismissButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Đóng") }
            }
        )
    }

    sessionToRename?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToRename = null },
            title = { Text("Đổi tên phiên chat") },
            text = {
                OutlinedTextField(
                    value = renameTitle,
                    onValueChange = { renameTitle = it },
                    label = { Text("Tên phiên") },
                    singleLine = true,
                    supportingText = { Text("${renameTitle.length}/80") }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        assistantViewModel.renameChatSession(session.sessionId, renameTitle)
                        sessionToRename = null
                    },
                    enabled = renameTitle.isNotBlank() &&
                        renameTitle.trim().length <= 80 &&
                        !uiState.isHistoryActionBusy
                ) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRename = null }) { Text("Hủy") }
            }
        )
    }

    sessionToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text("Xóa phiên chat?") },
            text = { Text("“${session.title}” sẽ bị xóa khỏi lịch sử.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        assistantViewModel.deleteChatSession(session.sessionId)
                        sessionToDelete = null
                    },
                    enabled = !uiState.isHistoryActionBusy
                ) { Text("Xóa") }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) { Text("Hủy") }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Xóa toàn bộ lịch sử?") },
            text = { Text("Tất cả phiên chat đã lưu sẽ bị xóa và không thể khôi phục.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        assistantViewModel.deleteAllChatSessions()
                        showDeleteAllDialog = false
                    },
                    enabled = !uiState.isHistoryActionBusy
                ) { Text("Xóa tất cả") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun AssistantMessageCard(message: AssistantMessage) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(0.92f),
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 6.dp
                ),
                colors = CardDefaults.cardColors(
                    containerColor = CrudColors.PrimaryContainer
                )
            ) {
                Text(
                    text = message.question,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = CrudColors.TextPrimary
                )
            }
        }

        message.answer?.let { answer ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = CrudColors.PrimaryContainer
                        ) {
                            Icon(
                                Icons.Default.Inventory,
                                contentDescription = null,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                                tint = CrudColors.HeaderStart
                            )
                        }
                        Text(
                            "  Trợ lý kho",
                            style = MaterialTheme.typography.titleSmall,
                            color = CrudColors.TextPrimary
                        )
                        Text(
                            "  AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrudColors.HeaderStart
                        )
                    }
                    AssistantMarkdown(answer)
                    if (message.sources.isNotEmpty()) {
                        androidx.compose.material3.HorizontalDivider(
                            color = CrudColors.BorderColor
                        )
                        SourceReferences(message.sources)
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceReferences(sources: List<RagSource>) {
    val groupedSources = remember(sources) { groupSourcesByDocument(sources) }
    var expanded by remember(sources) { mutableStateOf(false) }

    TextButton(onClick = { expanded = !expanded }) {
        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            "  Nguồn tham khảo: ${groupedSources.size} tài liệu · ${sources.size} đoạn" +
                if (expanded) " · Ẩn" else " · Xem"
        )
    }

    if (expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groupedSources.forEach { source ->
                SourceReference(source)
            }
        }
    }
}

internal data class GroupedRagSource(
    val fileName: String,
    val pageChunks: Map<Int, List<Long>>,
    val closestDistance: Float?
)

internal fun groupSourcesByDocument(sources: List<RagSource>): List<GroupedRagSource> =
    sources.groupBy { it.documentId }.values.map { documentSources ->
        GroupedRagSource(
            fileName = documentSources.first().fileName,
            pageChunks = documentSources
                .groupBy { it.pageNumber }
                .toSortedMap()
                .mapValues { (_, pageSources) ->
                    pageSources.map { it.chunkId }.distinct().sorted()
                },
            closestDistance = documentSources.mapNotNull { it.distance }.minOrNull()
        )
    }

@Composable
private fun SourceReference(source: GroupedRagSource) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CrudColors.LightGreenBg, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Default.Description,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 8.dp, top = 2.dp)
                .size(18.dp),
            tint = CrudColors.HeaderStart
        )
        Column {
            Text(source.fileName, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = source.pageChunks.entries.joinToString(" · ") { (page, chunks) ->
                    "Trang $page · đoạn ${chunks.joinToString(", ")}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = CrudColors.TextSecondary
            )
            source.closestDistance?.let { distance ->
                Text(
                    "Khoảng cách gần nhất ${
                        String.format(Locale.getDefault(), "%.4f", distance)
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrudColors.TextSecondary
                )
            }
        }
    }
}
