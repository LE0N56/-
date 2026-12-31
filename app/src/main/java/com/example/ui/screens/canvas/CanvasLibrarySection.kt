package com.example.ui.screens.canvas

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CANVAS_COVER_KEYS
import com.example.data.model.CanvasNotebook
import com.example.data.model.PaperTemplate
import com.example.ui.theme.MidadTheme

@Composable
fun CanvasLibrarySection(
    notebooks: List<CanvasNotebook>,
    searchQuery: String,
    onCreateNotebook: (title: String, coverKey: String, template: PaperTemplate, folder: String) -> Unit,
    onImportPdfForCanvas: (Uri) -> Unit,
    onOpenNotebook: (CanvasNotebook) -> Unit,
    onRenameNotebook: (CanvasNotebook, String, String) -> Unit,
    onDeleteNotebook: (CanvasNotebook) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportPdfForCanvas(uri)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CanvasNotebook?>(null) }
    var deleteTarget by remember { mutableStateOf<CanvasNotebook?>(null) }

    val filtered = remember(notebooks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) notebooks
        else notebooks.filter {
            it.title.lowercase().contains(q) || it.folderName.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Draw,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "دفاتر الكتابة والتعليق على PDF",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "${notebooks.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Create new Goodnotes-style canvas notebook card
            item {
                Surface(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .width(126.dp)
                        .height(148.dp)
                        .testTag("canvas_new_notebook_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "دفتر رسم جديد",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "مسطّر • مربعات • كورنيل",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            maxLines = 1
                        )
                    }
                }
            }

            // Annotate PDF quick card
            item {
                Surface(
                    onClick = { pdfLauncher.launch(arrayOf("application/pdf")) },
                    shape = RoundedCornerShape(18.dp),
                    color = ext.accentRose.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, ext.accentRose.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .width(126.dp)
                        .height(148.dp)
                        .testTag("canvas_import_pdf_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ext.accentRose),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "رسم على PDF",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "قلم • تظليل • نص",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Visual customizable notebook cover cards
            items(filtered, key = { it.id }) { nb ->
                val cover = ext.notebookAccentColor(nb.coverColorKey)
                Surface(
                    onClick = { onOpenNotebook(nb) },
                    shape = RoundedCornerShape(18.dp),
                    color = cover,
                    modifier = Modifier
                        .width(176.dp)
                        .height(152.dp)
                        .testTag("canvas_cover_${nb.id}")
                ) {
                    Row {
                        // Spine stripe
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(152.dp)
                                .background(Color.Black.copy(alpha = 0.18f))
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = if (nb.pdfFileName != null) "PDF" else nb.defaultTemplate.labelArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { renameTarget = nb },
                                        modifier = Modifier.semantics { contentDescription = "إعادة تسمية" }
                                    ) {
                                        Icon(
                                            Icons.Outlined.Edit,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = nb },
                                        modifier = Modifier.semantics { contentDescription = "حذف" }
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Column {
                                Text(
                                    text = nb.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("${nb.pages.size} صفحة")
                                        if (nb.folderName.isNotBlank()) append(" • ${nb.folderName}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCanvasNotebookDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, coverKey, template, folder ->
                showCreateDialog = false
                onCreateNotebook(title, coverKey, template, folder)
            }
        )
    }

    renameTarget?.let { target ->
        var nextTitle by remember(target) { mutableStateOf(target.title) }
        var nextFolder by remember(target) { mutableStateOf(target.folderName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("تعديل اسم الدفتر والمجلد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nextTitle,
                        onValueChange = { nextTitle = it },
                        label = { Text("اسم الدفتر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = nextFolder,
                        onValueChange = { nextFolder = it },
                        label = { Text("اسم المجلد (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameNotebook(target, nextTitle, nextFolder)
                        renameTarget = null
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("إلغاء") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("حذف دفتر الرسم؟") },
            text = { Text("سيتم حذف «${target.title}» وجميع صفحاته ورسوماته نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNotebook(target)
                        deleteTarget = null
                    }
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("إلغاء") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCanvasNotebookDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, coverKey: String, template: PaperTemplate, folder: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("") }
    var coverKey by remember { mutableStateOf("teal") }
    var template by remember { mutableStateOf(PaperTemplate.RULED) }
    val ext = MidadTheme.extendedColors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دفتر كتابة ورسم جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الدفتر (مثل: رياضيات، كيمياء)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("canvas_create_title_input")
                )
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text("المجلد / المادة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("لون الغلاف", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    CANVAS_COVER_KEYS.forEach { key ->
                        val selected = key == coverKey
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { coverKey = key }
                                .semantics { contentDescription = "لون الغلاف $key" },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(ext.notebookAccentColor(key))
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                Text("قالب الصفحات", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PaperTemplate.entries.forEach { t ->
                        FilterChip(
                            selected = template == t,
                            onClick = { template = t },
                            label = { Text(t.labelArabic) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, coverKey, template, folder) },
                modifier = Modifier.testTag("canvas_create_confirm")
            ) {
                Text("إنشاء")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
