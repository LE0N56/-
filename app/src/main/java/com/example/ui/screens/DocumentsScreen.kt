package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CanvasNotebook
import com.example.data.model.DocFilter
import com.example.data.model.DocFormat
import com.example.data.model.PaperTemplate
import com.example.data.model.StudyDocumentRecord
import com.example.data.model.formatBytesArabic
import com.example.data.model.formatRelativeArabicDate
import com.example.ui.UiState
import com.example.ui.screens.canvas.CanvasLibrarySection
import com.example.ui.theme.MidadTheme

@Composable
fun docFormatAccentColor(format: DocFormat): Color {
    val ext = MidadTheme.extendedColors
    return when (format) {
        DocFormat.PDF -> ext.accentRose
        DocFormat.DOCX -> ext.accentSlate
        DocFormat.XLSX, DocFormat.CSV -> ext.accentSage
        DocFormat.PPTX -> ext.accentAmber
        DocFormat.JSON, DocFormat.XML, DocFormat.HTML -> ext.accentIndigo
        DocFormat.TXT, DocFormat.MD, DocFormat.RTF -> ext.accentTeal
    }
}

fun docFormatIcon(format: DocFormat): ImageVector = when (format) {
    DocFormat.PDF -> Icons.Outlined.PictureAsPdf
    DocFormat.DOCX -> Icons.Outlined.Description
    DocFormat.XLSX, DocFormat.CSV -> Icons.Outlined.TableChart
    DocFormat.PPTX -> Icons.Outlined.Slideshow
    else -> Icons.Outlined.Article
}

private fun unitCountLabelArabic(format: DocFormat, count: Long): String {
    val safe = count.coerceAtLeast(1L)
    return when (format) {
        DocFormat.PDF -> "$safe صفحة"
        DocFormat.XLSX, DocFormat.CSV -> "$safe ورقة"
        DocFormat.PPTX -> "$safe شريحة"
        else -> "$safe سطر"
    }
}

@Composable
fun DocumentsScreen(
    documentsState: UiState<List<StudyDocumentRecord>>,
    searchQuery: String,
    selectedFilter: DocFilter,
    isImporting: Boolean,
    isWideScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (DocFilter) -> Unit,
    onImportDocument: (Uri) -> Unit,
    onCreateBlankDocument: (DocFormat) -> Unit,
    onOpenDocument: (StudyDocumentRecord) -> Unit,
    onToggleFavorite: (StudyDocumentRecord) -> Unit,
    onDeleteDocument: (StudyDocumentRecord) -> Unit,
    canvasNotebooks: List<CanvasNotebook> = emptyList(),
    onCreateCanvasNotebook: (String, String, PaperTemplate, String) -> Unit = { _, _, _, _ -> },
    onImportPdfForCanvas: (Uri) -> Unit = {},
    onOpenCanvasNotebook: (CanvasNotebook) -> Unit = {},
    onRenameCanvasNotebook: (CanvasNotebook, String, String) -> Unit = { _, _, _ -> },
    onDeleteCanvasNotebook: (CanvasNotebook) -> Unit = {}
) {
    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDocument(uri)
        }
    }

    var pendingDelete by remember { mutableStateOf<StudyDocumentRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header + Import Action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.docs_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.docs_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = { openDocLauncher.launch(arrayOf("*/*")) },
                enabled = !isImporting,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.testTag("import_document_button")
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (isImporting) R.string.docs_importing else R.string.docs_import
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (isImporting) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(6.dp))
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
                Text(
                    text = "ابحث باسم الملف أو الصيغة أو الملاحظات…",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.cd_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.cd_clear)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedBorderColor = MidadTheme.extendedColors.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("docs_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Goodnotes-style Canvas & PDF Annotation Notebooks Section
        CanvasLibrarySection(
            notebooks = canvasNotebooks,
            searchQuery = searchQuery,
            onCreateNotebook = onCreateCanvasNotebook,
            onImportPdfForCanvas = onImportPdfForCanvas,
            onOpenNotebook = onOpenCanvasNotebook,
            onRenameNotebook = onRenameCanvasNotebook,
            onDeleteNotebook = onDeleteCanvasNotebook
        )

        Spacer(Modifier.height(10.dp))

        // Quick Create Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                QuickCreateDocPill(
                    label = stringResource(R.string.docs_new_word),
                    icon = Icons.Outlined.Description,
                    accent = MidadTheme.extendedColors.accentSlate,
                    testTag = "create_docx_button",
                    onClick = { onCreateBlankDocument(DocFormat.DOCX) }
                )
            }
            item {
                QuickCreateDocPill(
                    label = stringResource(R.string.docs_new_excel),
                    icon = Icons.Outlined.TableChart,
                    accent = MidadTheme.extendedColors.accentSage,
                    testTag = "create_xlsx_button",
                    onClick = { onCreateBlankDocument(DocFormat.XLSX) }
                )
            }
            item {
                QuickCreateDocPill(
                    label = stringResource(R.string.docs_new_pptx),
                    icon = Icons.Outlined.Slideshow,
                    accent = MidadTheme.extendedColors.accentAmber,
                    testTag = "create_pptx_button",
                    onClick = { onCreateBlankDocument(DocFormat.PPTX) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                DocFilter.ALL to R.string.docs_filter_all,
                DocFilter.PDF to null,
                DocFilter.WORD to null,
                DocFilter.EXCEL to null,
                DocFilter.POWERPOINT to null,
                DocFilter.TEXT to R.string.docs_filter_texts,
                DocFilter.FAVORITES to R.string.docs_filter_favorites
            )
            items(filters) { (filter, labelRes) ->
                val text = if (labelRes != null) stringResource(labelRes) else when (filter) {
                    DocFilter.PDF -> "PDF"
                    DocFilter.WORD -> "Word"
                    DocFilter.EXCEL -> "Excel / CSV"
                    DocFilter.POWERPOINT -> "PowerPoint"
                    else -> ""
                }
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(text, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("doc_filter_${filter.name.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (documentsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = documentsState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val filtered = remember(documentsState.data, searchQuery, selectedFilter) {
                    val q = searchQuery.trim().lowercase()
                    documentsState.data.filter { doc ->
                        val fmt = doc.docFormat
                        val matchesFilter = when (selectedFilter) {
                            DocFilter.ALL -> true
                            DocFilter.PDF -> fmt == DocFormat.PDF
                            DocFilter.WORD -> fmt == DocFormat.DOCX
                            DocFilter.EXCEL -> fmt == DocFormat.XLSX || fmt == DocFormat.CSV
                            DocFilter.POWERPOINT -> fmt == DocFormat.PPTX
                            DocFilter.TEXT -> fmt in listOf(
                                DocFormat.TXT, DocFormat.MD, DocFormat.HTML,
                                DocFormat.JSON, DocFormat.XML, DocFormat.RTF
                            )
                            DocFilter.FAVORITES -> doc.favorite
                        }
                        val matchesQuery = q.isEmpty() ||
                            doc.title.lowercase().contains(q) ||
                            doc.fileName.lowercase().contains(q) ||
                            doc.previewExcerpt.lowercase().contains(q) ||
                            doc.studyNotes.lowercase().contains(q) ||
                            fmt.label.lowercase().contains(q)
                        matchesFilter && matchesQuery
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyDocumentsState(
                        hasFilters = searchQuery.isNotBlank() || selectedFilter != DocFilter.ALL,
                        onClearFilters = {
                            onSearchChange("")
                            onSelectFilter(DocFilter.ALL)
                        },
                        onImportClick = { openDocLauncher.launch(arrayOf("*/*")) }
                    )
                } else if (isWideScreen) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 300.dp),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { doc ->
                            StudyDocumentCard(
                                record = doc,
                                onClick = { onOpenDocument(doc) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onDeleteClick = { pendingDelete = doc }
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { doc ->
                            StudyDocumentCard(
                                record = doc,
                                onClick = { onOpenDocument(doc) },
                                onToggleFavorite = { onToggleFavorite(doc) },
                                onDeleteClick = { pendingDelete = doc }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.docs_delete_confirm_title)) },
            text = { Text(stringResource(R.string.docs_delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDocument(target)
                        pendingDelete = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun QuickCreateDocPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StudyDocumentCard(
    record: StudyDocumentRecord,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val format = record.docFormat
    val accent = docFormatAccentColor(format)
    val ext = MidadTheme.extendedColors

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("doc_card_${record.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = docFormatIcon(format),
                        contentDescription = format.label,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.title.ifBlank { record.fileName },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = format.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = unitCountLabelArabic(format, record.unitCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "• ${formatBytesArabic(record.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("fav_doc_${record.id}")
                ) {
                    Icon(
                        imageVector = if (record.favorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.docs_favorite),
                        tint = if (record.favorite) ext.aiAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_doc_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }

            if (record.previewExcerpt.isNotBlank()) {
                Text(
                    text = record.previewExcerpt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatRelativeArabicDate(record.updatedAt ?: record.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                if (record.aiSummary.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.aiContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ext.aiAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_summary_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.onAiContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDocumentsState(
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
    onImportClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.UploadFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(
                if (hasFilters) R.string.empty_search_title else R.string.docs_empty_title
            ),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (hasFilters) R.string.empty_search_subtitle else R.string.docs_empty_subtitle
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        if (hasFilters) {
            TextButton(onClick = onClearFilters) {
                Text(stringResource(R.string.clear_filters))
            }
        } else {
            Button(
                onClick = onImportClick,
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.docs_import))
            }
        }
    }
}
