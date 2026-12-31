package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ALLOWED_NOTEBOOK_COLORS
import com.example.data.model.ALLOWED_NOTEBOOK_ICONS
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.data.model.formatRelativeArabicDate
import com.example.data.model.formatReminderArabic
import com.example.ui.theme.MidadTheme

fun notebookIconForKey(key: String): ImageVector = when (key) {
    "work" -> Icons.Outlined.WorkOutline
    "personal" -> Icons.Outlined.Person
    "ideas" -> Icons.Outlined.Lightbulb
    "study" -> Icons.Outlined.School
    "journal" -> Icons.Outlined.Book
    "travel" -> Icons.Outlined.Flight
    else -> Icons.Outlined.Folder
}

fun paperColorNameArabic(key: String): String = when (key) {
    "sand" -> "رملي"
    "sage" -> "مريمي"
    "mist" -> "ضبابي"
    "rose" -> "وردي"
    "lavender" -> "خزامي"
    else -> "عاجي"
}

@Composable
fun BrandSparkBadge(
    label: String,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = ext.aiContainer,
        contentColor = ext.onAiContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = ext.aiAccent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MidadNoteCard(
    note: NoteItem,
    notebook: NotebookItem?,
    compactGrid: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    val paperColor = ext.notePaperColor(note.colorKey)
    val totalTasks = note.checklist.size
    val doneTasks = note.checklist.count { it.checked }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = paperColor,
        border = BorderStroke(
            width = if (note.pinned) 1.2.dp else 1.dp,
            color = if (note.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else ext.cardBorder
        ),
        tonalElevation = if (ext.isDark) 1.dp else 0.dp
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = note.title.ifBlank { stringResource(R.string.untitled_note) },
                    style = if (compactGrid) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                    color = if (note.title.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 6.dp)
                )
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.testTag("pin_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(
                            if (note.pinned) R.string.editor_unpin else R.string.editor_pin
                        ),
                        tint = if (note.pinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (note.aiSummary.isNotBlank()) {
                    BrandSparkBadge(label = stringResource(R.string.ai_summary_badge))
                }

                if (note.content.isNotBlank()) {
                    val plainPreview = remember(note.content) {
                        note.content
                            .replace(Regex("(?m)^#{1,3}\\s+"), "")
                            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                            .replace(Regex("\\*(.*?)\\*"), "$1")
                            .replace(Regex("(?m)^>\\s*"), "")
                            .trim()
                    }
                    Text(
                        text = plainPreview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (compactGrid) 4 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (totalTasks > 0) {
                    val previewItems = note.checklist.take(if (compactGrid) 3 else 4)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        previewItems.forEach { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.checked) Icons.Outlined.CheckBox
                                    else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = if (item.checked) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = item.text.ifBlank { "مهمة" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (totalTasks > previewItems.size) {
                            Text(
                                text = "+${totalTasks - previewItems.size} أخرى",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { doneTasks.toFloat() / totalTasks.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                }

                if (note.reminderAtMillis > 0L) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = formatReminderArabic(note.reminderAtMillis),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (note.tags.isNotEmpty() || notebook != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (notebook != null) {
                            val accent = ext.notebookAccentColor(notebook.colorKey)
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.14f),
                                contentColor = accent
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = notebookIconForKey(notebook.iconKey),
                                        contentDescription = null,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = notebook.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        note.tags.take(if (compactGrid) 2 else 3).forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatRelativeArabicDate(note.updatedAt ?: note.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                    if (totalTasks > 0) {
                        Text(
                            text = "$doneTasks/$totalTasks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (note.wordCount > 0L && !compactGrid) {
                        Text(
                            text = stringResource(R.string.editor_words_count, note.wordCount.toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RichMarkdownPreview(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val quoteBg = MaterialTheme.colorScheme.surfaceContainerLow

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val lines = markdown.lines()
        if (markdown.isBlank()) {
            Text(
                text = "لا يوجد محتوى للمعاينة بعد.",
                style = MaterialTheme.typography.bodyMedium,
                color = muted
            )
        } else {
            lines.forEach { rawLine ->
                val line = rawLine.trimEnd()
                when {
                    line.isBlank() -> Spacer(Modifier.height(4.dp))
                    line.startsWith("### ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("### ")),
                        style = MaterialTheme.typography.titleMedium,
                        color = onSurface
                    )
                    line.startsWith("## ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("## ")),
                        style = MaterialTheme.typography.headlineSmall,
                        color = onSurface
                    )
                    line.startsWith("# ") -> Text(
                        text = parseInlineMarkdown(line.removePrefix("# ")),
                        style = MaterialTheme.typography.headlineMedium,
                        color = primary
                    )
                    line.startsWith("> ") -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(quoteBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(primary, RoundedCornerShape(2.dp))
                            )
                            Text(
                                text = parseInlineMarkdown(line.removePrefix("> ")),
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = muted
                            )
                        }
                    }
                    line.startsWith("- [x] ", ignoreCase = true) || line.startsWith("- [ ] ") -> {
                        val checked = line.startsWith("- [x] ", ignoreCase = true)
                        val body = line.drop(6)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Outlined.CheckBox
                                else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (checked) primary else muted,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = parseInlineMarkdown(body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (checked) muted else onSurface,
                                textDecoration = if (checked) TextDecoration.LineThrough else null
                            )
                        }
                    }
                    line.startsWith("- ") || line.startsWith("• ") || line.startsWith("* ") -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = primary
                            )
                            Text(
                                text = parseInlineMarkdown(line.drop(2)),
                                style = MaterialTheme.typography.bodyLarge,
                                color = onSurface
                            )
                        }
                    }
                    else -> Text(
                        text = parseInlineMarkdown(line),
                        style = MaterialTheme.typography.bodyLarge,
                        color = onSurface
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(input: String) = buildAnnotatedString {
    var i = 0
    while (i < input.length) {
        when {
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(input[i])
                    i++
                }
            }
            input[i] == '*' -> {
                val end = input.indexOf('*', i + 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, background = Color.Gray.copy(alpha = 0.16f))) {
                        append(" ${input.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append(input[i])
                    i++
                }
            }
            else -> {
                append(input[i])
                i++
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebookEditorDialog(
    existingNotebook: NotebookItem?,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorKey: String) -> Unit
) {
    var name by remember(existingNotebook) { mutableStateOf(existingNotebook?.name.orEmpty()) }
    var iconKey by remember(existingNotebook) { mutableStateOf(existingNotebook?.iconKey ?: "folder") }
    var colorKey by remember(existingNotebook) { mutableStateOf(existingNotebook?.colorKey ?: "teal") }
    val ext = MidadTheme.extendedColors
    val iconCd = stringResource(R.string.cd_notebook_icon)
    val colorCd = stringResource(R.string.cd_notebook_color)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (existingNotebook == null) R.string.notebook_new else R.string.notebook_edit
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 50) name = it },
                    label = { Text(stringResource(R.string.notebook_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notebook_name_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ALLOWED_NOTEBOOK_ICONS.forEach { key ->
                        val selected = key == iconKey
                        val accent = ext.notebookAccentColor(colorKey)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else ext.cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { iconKey = key }
                                .semantics { contentDescription = "$iconCd: $key" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = notebookIconForKey(key),
                                contentDescription = null,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ALLOWED_NOTEBOOK_COLORS.forEach { key ->
                        val selected = key == colorKey
                        val color = ext.notebookAccentColor(key)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { colorKey = key }
                                .semantics { contentDescription = "$colorCd: $key" },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 2.5.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface
                                        else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), iconKey, colorKey) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("notebook_save_button")
            ) {
                Text(
                    stringResource(
                        if (existingNotebook == null) R.string.action_create else R.string.action_save
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
