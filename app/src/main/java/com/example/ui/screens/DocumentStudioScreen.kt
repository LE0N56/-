package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DocFormat
import com.example.data.model.EditableDocumentContent
import com.example.data.model.StudyDocumentRecord
import com.example.data.model.flattenDocumentForAi
import com.example.ui.StudyAiUiState
import com.example.ui.components.RichMarkdownPreview
import com.example.ui.screens.docs.PdfStudyViewer
import com.example.ui.screens.docs.SlideDeckEditor
import com.example.ui.screens.docs.SpreadsheetEditor
import com.example.ui.theme.MidadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DocumentStudioScreen(
    record: StudyDocumentRecord,
    loadedContent: EditableDocumentContent?,
    studyAiState: StudyAiUiState,
    renderPdfPage: suspend (Int) -> Bitmap?,
    onBack: () -> Unit,
    onSave: suspend (StudyDocumentRecord, EditableDocumentContent) -> Result<Unit>,
    onDelete: () -> Unit,
    onExport: (Uri, DocFormat, String, EditableDocumentContent, String) -> Unit,
    onSaveToNotes: (String, String, String) -> Unit,
    onRunSummary: (String, EditableDocumentContent, String) -> Unit,
    onRunKeyTerms: (String, EditableDocumentContent, String) -> Unit,
    onRunAnalyzeData: (String, EditableDocumentContent, String) -> Unit,
    onRunFlashcards: (String, EditableDocumentContent, String) -> Unit,
    onRunQuiz: (String, EditableDocumentContent, String) -> Unit,
    onRunCustomPrompt: (String, String, EditableDocumentContent, String) -> Unit,
    onRunOcrPdfPage: (Bitmap, Int, (String) -> Unit) -> Unit,
    onResetAiState: () -> Unit,
    onAnnotatePdf: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val ext = MidadTheme.extendedColors
    val docFormat = record.docFormat
    val accent = docFormatAccentColor(docFormat)

    var title by remember(record.id) { mutableStateOf(record.title) }
    var studyNotes by remember(record.id) { mutableStateOf(record.studyNotes) }
    var aiSummary by remember(record.id) { mutableStateOf(record.aiSummary) }
    var content by remember(record.id, loadedContent == null) { mutableStateOf(loadedContent) }
    var isSaving by remember { mutableStateOf(false) }
    var isDirty by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<DocFormat?>(null) }
    var textPreviewMode by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val fmt = pendingExportFormat
        val currentContent = content
        if (uri != null && fmt != null && currentContent != null) {
            onExport(uri, fmt, title, currentContent, studyNotes)
        }
        pendingExportFormat = null
    }

    LaunchedEffect(loadedContent) {
        if (content == null && loadedContent != null) {
            content = loadedContent
        }
    }

    suspend fun persistNow() {
        val current = content ?: return
        isSaving = true
        val nextRecord = record.copy(
            title = title.trim().ifBlank { record.title },
            studyNotes = studyNotes,
            aiSummary = aiSummary
        )
        onSave(nextRecord, current)
        isDirty = false
        isSaving = false
    }

    LaunchedEffect(title, studyNotes, aiSummary, content, isDirty) {
        if (!isDirty || content == null) return@LaunchedEffect
        delay(850L)
        persistNow()
    }

    val handleBack: () -> Unit = {
        scope.launch {
            if (isDirty && content != null) persistNow()
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                border = BorderStroke(0.5.dp, ext.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = handleBack,
                        modifier = Modifier.testTag("doc_studio_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        BasicTextField(
                            value = title,
                            onValueChange = {
                                title = it
                                isDirty = true
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doc_studio_title_input")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = docFormat.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Text(
                                text = if (isSaving) stringResource(R.string.editor_saving)
                                else stringResource(R.string.editor_saved),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (docFormat == DocFormat.PDF && onAnnotatePdf != null) {
                        IconButton(
                            onClick = onAnnotatePdf,
                            modifier = Modifier.testTag("doc_annotate_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Draw,
                                contentDescription = "رسم وتعليق على PDF",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val current = content ?: return@IconButton
                            val body = flattenDocumentForAi(title, current, studyNotes)
                            onSaveToNotes(title, body, aiSummary)
                        },
                        enabled = content != null,
                        modifier = Modifier.testTag("doc_save_to_notes_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdd,
                            contentDescription = stringResource(R.string.docs_save_to_notes)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showExportMenu = true },
                            enabled = content != null,
                            modifier = Modifier.testTag("doc_export_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.docs_export)
                            )
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            val exportOptions = when (docFormat) {
                                DocFormat.XLSX, DocFormat.CSV -> listOf(
                                    DocFormat.XLSX to R.string.docs_export_xlsx,
                                    DocFormat.CSV to R.string.docs_export_csv,
                                    DocFormat.PDF to R.string.docs_export_pdf,
                                    DocFormat.DOCX to R.string.docs_export_docx
                                )
                                DocFormat.PPTX -> listOf(
                                    DocFormat.PPTX to R.string.docs_export_pptx,
                                    DocFormat.PDF to R.string.docs_export_pdf,
                                    DocFormat.DOCX to R.string.docs_export_docx,
                                    DocFormat.MD to R.string.docs_export_md
                                )
                                else -> listOf(
                                    DocFormat.PDF to R.string.docs_export_pdf,
                                    DocFormat.DOCX to R.string.docs_export_docx,
                                    DocFormat.TXT to R.string.docs_export_txt,
                                    DocFormat.MD to R.string.docs_export_md
                                )
                            }
                            exportOptions.forEach { (fmt, resId) ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(resId)) },
                                    onClick = {
                                        showExportMenu = false
                                        pendingExportFormat = fmt
                                        val safeBase = title.trim().ifBlank { "document" }
                                        exportLauncher.launch("$safeBase.${fmt.extension}")
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("doc_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete)
                        )
                    }
                }
            }

            // Editor Body
            val currentContent = content
            if (currentContent == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                when (currentContent) {
                    is EditableDocumentContent.PdfDocumentState -> {
                        PdfStudyViewer(
                            pageCount = currentContent.pageCount,
                            extractedText = currentContent.extractedText,
                            studyNotes = studyNotes,
                            renderPage = renderPdfPage,
                            onExtractedTextChanged = { nextText ->
                                content = currentContent.copy(extractedText = nextText)
                                isDirty = true
                            },
                            onStudyNotesChanged = { nextNotes ->
                                studyNotes = nextNotes
                                isDirty = true
                            },
                            onOcrCurrentPage = { bitmap, pageNum ->
                                showAiSheet = true
                                onRunOcrPdfPage(bitmap, pageNum) { extracted ->
                                    val appended = buildString {
                                        if (currentContent.extractedText.isNotBlank()) {
                                            append(currentContent.extractedText.trim())
                                            append("\n\n")
                                        }
                                        append("--- صفحة $pageNum ---\n")
                                        append(extracted.trim())
                                    }
                                    content = currentContent.copy(extractedText = appended)
                                    isDirty = true
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is EditableDocumentContent.SpreadsheetDocument -> {
                        SpreadsheetEditor(
                            sheets = currentContent.sheets,
                            onSheetsChanged = { nextSheets ->
                                content = currentContent.copy(sheets = nextSheets)
                                isDirty = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is EditableDocumentContent.SlideDeckDocument -> {
                        SlideDeckEditor(
                            slides = currentContent.slides,
                            onSlidesChanged = { nextSlides ->
                                content = currentContent.copy(slides = nextSlides)
                                isDirty = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is EditableDocumentContent.TextDocument -> {
                        RichTextDocumentEditor(
                            text = currentContent.text,
                            studyNotes = studyNotes,
                            aiSummary = aiSummary,
                            previewMode = textPreviewMode,
                            onTogglePreview = { textPreviewMode = !textPreviewMode },
                            onTextChanged = { nextText ->
                                content = currentContent.copy(text = nextText)
                                isDirty = true
                            },
                            onStudyNotesChanged = { nextNotes ->
                                studyNotes = nextNotes
                                isDirty = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Docked AI Study Tools Button
        if (content != null) {
            Button(
                onClick = { showAiSheet = true },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.aiAccent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("doc_ai_study_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.docs_ai_study),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }

    if (showAiSheet && content != null) {
        val safeContent = content!!
        StudyAiSheet(
            docFormat = docFormat,
            aiState = studyAiState,
            onDismiss = { showAiSheet = false },
            onSummarize = { onRunSummary(title, safeContent, studyNotes) },
            onKeyTerms = { onRunKeyTerms(title, safeContent, studyNotes) },
            onAnalyzeData = { onRunAnalyzeData(title, safeContent, studyNotes) },
            onGenerateFlashcards = { onRunFlashcards(title, safeContent, studyNotes) },
            onGenerateQuiz = { onRunQuiz(title, safeContent, studyNotes) },
            onCustomPrompt = { prompt -> onRunCustomPrompt(prompt, title, safeContent, studyNotes) },
            onSaveSummaryToDoc = { summary ->
                aiSummary = summary.take(4000)
                isDirty = true
                scope.launch { persistNow() }
            },
            onSaveResultAsNote = { label, text ->
                onSaveToNotes("$title - $label", text, "")
            },
            onReset = onResetAiState
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.docs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.docs_delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun RichTextDocumentEditor(
    text: String,
    studyNotes: String,
    aiSummary: String,
    previewMode: Boolean,
    onTogglePreview: () -> Unit,
    onTextChanged: (String) -> Unit,
    onStudyNotesChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Formatting & Preview Toolbar
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Surface(
                    onClick = onTogglePreview,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("doc_toggle_preview")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (previewMode) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(if (previewMode) R.string.editor_edit else R.string.editor_preview),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (!previewMode) {
                item {
                    IconButton(onClick = { onTextChanged("$text\n# ") }) {
                        Icon(Icons.Outlined.Title, contentDescription = "عنوان")
                    }
                }
                item {
                    IconButton(onClick = { onTextChanged("$text**نص عريض**") }) {
                        Icon(Icons.Outlined.FormatBold, contentDescription = "عريض")
                    }
                }
                item {
                    IconButton(onClick = { onTextChanged("$text\n- ") }) {
                        Icon(Icons.Outlined.FormatListBulleted, contentDescription = "قائمة نقطية")
                    }
                }
                item {
                    IconButton(onClick = { onTextChanged("$text\n> ") }) {
                        Icon(Icons.Outlined.FormatQuote, contentDescription = "اقتباس")
                    }
                }
            }
        }

        if (aiSummary.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = ext.aiContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.aiAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.ai_summary_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.onAiContainer
                        )
                    }
                    RichMarkdownPreview(markdown = aiSummary)
                }
            }
        }

        if (previewMode) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                RichMarkdownPreview(
                    markdown = text,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChanged,
                placeholder = { Text("محتوى المستند… يمكنك التعديل بحرية واستخدام تنسيق العناوين والنقاط.") },
                minLines = 12,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("doc_text_editor_input")
            )
        }

        OutlinedTextField(
            value = studyNotes,
            onValueChange = onStudyNotesChanged,
            label = { Text(stringResource(R.string.docs_study_notes)) },
            minLines = 3,
            maxLines = 8,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("doc_companion_notes_input")
        )

        Spacer(Modifier.height(92.dp))
    }
}
