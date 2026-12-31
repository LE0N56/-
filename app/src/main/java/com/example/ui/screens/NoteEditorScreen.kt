package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NoteAiAction
import com.example.data.model.ALLOWED_PAPER_COLORS
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.data.model.countWords
import com.example.data.model.estimateReadingMinutes
import com.example.data.model.formatReminderArabic
import com.example.ui.NoteAiUiState
import com.example.ui.components.BrandSparkBadge
import com.example.ui.components.RichMarkdownPreview
import com.example.ui.components.notebookIconForKey
import com.example.ui.components.paperColorNameArabic
import com.example.ui.theme.MidadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteEditorScreen(
    initialNote: NoteItem,
    notebooks: List<NotebookItem>,
    aiState: NoteAiUiState,
    autoOpenScan: Boolean,
    onAutoScanConsumed: () -> Unit,
    onBack: () -> Unit,
    onSave: suspend (NoteItem) -> Result<Unit>,
    onDeleteForever: () -> Unit,
    onRunAiAction: (NoteAiAction, String, String, String) -> Unit,
    onExtractTasks: (String, String) -> Unit,
    onSuggestMeta: (String) -> Unit,
    onCustomPrompt: (String, String, String) -> Unit,
    onAnalyzeImage: (android.graphics.Bitmap) -> Unit,
    onResetAiState: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val ext = MidadTheme.extendedColors

    var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
    var content by remember(initialNote.id) { mutableStateOf(initialNote.content) }
    val checklist = remember(initialNote.id) {
        mutableStateListOf<ChecklistItem>().apply { addAll(initialNote.checklist) }
    }
    val tags = remember(initialNote.id) {
        mutableStateListOf<String>().apply { addAll(initialNote.tags) }
    }
    var colorKey by remember(initialNote.id) { mutableStateOf(initialNote.colorKey) }
    var notebookId by remember(initialNote.id) { mutableStateOf(initialNote.notebookId) }
    var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
    var archived by remember(initialNote.id) { mutableStateOf(initialNote.archived) }
    var trashed by remember(initialNote.id) { mutableStateOf(initialNote.trashed) }
    var aiSummary by remember(initialNote.id) { mutableStateOf(initialNote.aiSummary) }
    var reminderAtMillis by remember(initialNote.id) { mutableLongStateOf(initialNote.reminderAtMillis) }
    var noteType by remember(initialNote.id) { mutableStateOf(initialNote.noteType) }

    var previewMode by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showColorBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showNotebookMenu by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var hasDirtyChange by remember { mutableStateOf(false) }

    // Undo / Redo history for body text
    val undoStack = remember(initialNote.id) { mutableStateListOf<String>() }
    val redoStack = remember(initialNote.id) { mutableStateListOf<String>() }

    fun buildCurrentNote(): NoteItem = initialNote.copy(
        title = title,
        content = content,
        checklist = checklist.toList(),
        tags = tags.toList(),
        colorKey = colorKey,
        notebookId = notebookId,
        pinned = pinned,
        archived = archived,
        trashed = trashed,
        aiSummary = aiSummary,
        reminderAtMillis = reminderAtMillis,
        noteType = if (checklist.isNotEmpty() && content.isBlank()) "checklist" else noteType
    )

    fun pushUndo(previous: String) {
        if (undoStack.lastOrNull() != previous) {
            if (undoStack.size > 25) undoStack.removeAt(0)
            undoStack.add(previous)
            redoStack.clear()
        }
    }

    fun updateContent(newValue: String, recordUndo: Boolean = true) {
        if (recordUndo && newValue != content) pushUndo(content)
        content = newValue
        hasDirtyChange = true
    }

    // Save helper before leaving
    fun saveAndExit() {
        scope.launch {
            if (hasDirtyChange) {
                isSaving = true
                onSave(buildCurrentNote())
                isSaving = false
            }
            onBack()
        }
    }

    BackHandler { saveAndExit() }

    // Debounced auto-save
    LaunchedEffect(
        title, content, checklist.toList(), tags.toList(), colorKey,
        notebookId, pinned, archived, trashed, aiSummary, reminderAtMillis, noteType
    ) {
        if (!hasDirtyChange) return@LaunchedEffect
        isSaving = true
        delay(650L)
        onSave(buildCurrentNote())
        isSaving = false
        hasDirtyChange = false
    }

    // Text-to-Speech (Arabic)
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale.forLanguageTag("ar")
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    // Speech-to-Text Dictation launcher (no extra permission needed)
    val speechNotAvailableMsg = stringResource(R.string.speech_not_available)
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            val next = if (content.isBlank()) spoken else "$content\n$spoken"
            updateContent(next)
        }
    }

    fun launchVoiceDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث لتدوين ملاحظتك…")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            onShowMessage(speechNotAvailableMsg)
        }
    }

    // Zero-permission Photo Picker for AI Image OCR / Analysis
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                val bitmap = stream?.use { BitmapFactory.decodeStream(it) }
                if (bitmap != null) {
                    showAiSheet = true
                    onAnalyzeImage(bitmap)
                } else {
                    onShowMessage("تعذر قراءة الصورة المحددة")
                }
            } catch (_: Exception) {
                onShowMessage("تعذر فتح الصورة المحددة")
            }
        }
    }

    fun launchImageScan() {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(autoOpenScan) {
        if (autoOpenScan) {
            onAutoScanConsumed()
            launchImageScan()
        }
    }

    fun launchReminderPicker() {
        val cal = Calendar.getInstance()
        if (reminderAtMillis > System.currentTimeMillis()) {
            cal.timeInMillis = reminderAtMillis
        } else {
            cal.add(Calendar.HOUR_OF_DAY, 1)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                cal.set(Calendar.YEAR, year)
                cal.set(Calendar.MONTH, month)
                cal.set(Calendar.DAY_OF_MONTH, day)
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        cal.set(Calendar.HOUR_OF_DAY, hour)
                        cal.set(Calendar.MINUTE, minute)
                        cal.set(Calendar.SECOND, 0)
                        reminderAtMillis = cal.timeInMillis
                        hasDirtyChange = true
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val paperBg = ext.notePaperColor(colorKey)
    val wordCount = remember(title, content, checklist.toList()) {
        countWords(title, content, checklist)
    }
    val readMinutes = remember(wordCount) { estimateReadingMinutes(wordCount) }
    val activeNotebook = notebooks.firstOrNull { it.id == notebookId }
    val bodyForAi = remember(content, checklist.toList()) {
        buildString {
            if (content.isNotBlank()) append(content)
            if (checklist.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                checklist.forEach { item ->
                    if (item.text.isNotBlank()) {
                        append(if (item.checked) "- [x] " else "- [ ] ")
                        append(item.text).append('\n')
                    }
                }
            }
        }
    }

    val copiedMsg = stringResource(R.string.copied_snackbar)
    val ttsUnavailableMsg = stringResource(R.string.tts_not_available)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = paperBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { saveAndExit() },
                    modifier = Modifier.testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }

                // Undo / Redo
                IconButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            val prev = undoStack.removeAt(undoStack.lastIndex)
                            redoStack.add(content)
                            content = prev
                            hasDirtyChange = true
                        }
                    },
                    enabled = undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            val next = redoStack.removeAt(redoStack.lastIndex)
                            undoStack.add(content)
                            content = next
                            hasDirtyChange = true
                        }
                    },
                    enabled = redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                Text(
                    text = stringResource(if (isSaving) R.string.editor_saving else R.string.editor_saved),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(end = 4.dp)
                )

                IconButton(
                    onClick = {
                        pinned = !pinned
                        hasDirtyChange = true
                    },
                    modifier = Modifier.testTag("editor_pin_button")
                ) {
                    Icon(
                        imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(
                            if (pinned) R.string.editor_unpin else R.string.editor_pin
                        ),
                        tint = if (pinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { previewMode = !previewMode },
                    modifier = Modifier.testTag("editor_preview_toggle")
                ) {
                    Icon(
                        imageVector = if (previewMode) Icons.Outlined.Edit else Icons.Outlined.Visibility,
                        contentDescription = stringResource(
                            if (previewMode) R.string.editor_edit else R.string.editor_preview
                        ),
                        tint = if (previewMode) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("editor_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_share)) },
                            leadingIcon = { Icon(Icons.Outlined.Share, null) },
                            onClick = {
                                showMoreMenu = false
                                val shareText = buildString {
                                    if (title.isNotBlank()) append(title).append("\n\n")
                                    append(bodyForAi)
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, title.ifBlank { "مشاركة الملاحظة" }))
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (isSpeaking) R.string.editor_stop_listen else R.string.editor_listen
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                    null
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                if (isSpeaking) {
                                    tts.stop()
                                    isSpeaking = false
                                } else {
                                    val spokenText = listOf(title, bodyForAi)
                                        .filter { it.isNotBlank() }.joinToString(". ")
                                    if (spokenText.isBlank()) {
                                        onShowMessage("لا يوجد نص لقراءته")
                                    } else {
                                        val code = tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "midad_tts")
                                        if (code == TextToSpeech.ERROR) {
                                            onShowMessage(ttsUnavailableMsg)
                                        } else {
                                            isSpeaking = true
                                        }
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.editor_reminder)) },
                            leadingIcon = { Icon(Icons.Outlined.NotificationsActive, null) },
                            onClick = {
                                showMoreMenu = false
                                launchReminderPicker()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (archived) R.string.editor_unarchive else R.string.editor_archive
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                    null
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                archived = !archived
                                if (archived) pinned = false
                                trashed = false
                                hasDirtyChange = true
                            }
                        )
                        if (!trashed) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_move_trash)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null) },
                                onClick = {
                                    showMoreMenu = false
                                    trashed = true
                                    pinned = false
                                    archived = false
                                    hasDirtyChange = true
                                    saveAndExit()
                                }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_restore)) },
                                leadingIcon = { Icon(Icons.Outlined.Restore, null) },
                                onClick = {
                                    showMoreMenu = false
                                    trashed = false
                                    hasDirtyChange = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_delete_forever)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteConfirm = true
                                }
                            )
                        }
                    }
                }
            }

            // Trash banner
            if (trashed) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "هذه الملاحظة في سلة المهملات",
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = {
                            trashed = false
                            hasDirtyChange = true
                        }) {
                            Text(stringResource(R.string.editor_restore))
                        }
                    }
                }
            }

            // Scrollable Editor Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Spacer(Modifier.height(4.dp))

                // Title field
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (title.isEmpty()) {
                        Text(
                            text = stringResource(R.string.editor_title_hint),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    }
                    BasicTextField(
                        value = title,
                        onValueChange = {
                            if (it.length <= 200) {
                                title = it
                                hasDirtyChange = true
                            }
                        },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_title_input")
                    )
                }

                // Meta Row: Notebook + Reminder + Tags
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (activeNotebook != null) {
                                ext.notebookAccentColor(activeNotebook.colorKey).copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showNotebookMenu = true }
                                .testTag("editor_notebook_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = notebookIconForKey(activeNotebook?.iconKey ?: "folder"),
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (activeNotebook != null) {
                                        ext.notebookAccentColor(activeNotebook.colorKey)
                                    } else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = activeNotebook?.name ?: stringResource(R.string.editor_no_notebook),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (activeNotebook != null) {
                                        ext.notebookAccentColor(activeNotebook.colorKey)
                                    } else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showNotebookMenu,
                            onDismissRequest = { showNotebookMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.editor_no_notebook)) },
                                onClick = {
                                    notebookId = ""
                                    hasDirtyChange = true
                                    showNotebookMenu = false
                                }
                            )
                            notebooks.forEach { nb ->
                                DropdownMenuItem(
                                    text = { Text(nb.name) },
                                    leadingIcon = {
                                        Icon(
                                            notebookIconForKey(nb.iconKey),
                                            null,
                                            tint = ext.notebookAccentColor(nb.colorKey)
                                        )
                                    },
                                    onClick = {
                                        notebookId = nb.id
                                        hasDirtyChange = true
                                        showNotebookMenu = false
                                    }
                                )
                            }
                        }
                    }

                    if (reminderAtMillis > 0L) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { launchReminderPicker() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(14.dp))
                                Text(
                                    text = formatReminderArabic(reminderAtMillis),
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.editor_clear_reminder),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            reminderAtMillis = 0L
                                            hasDirtyChange = true
                                        }
                                )
                            }
                        }
                    }

                    tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_remove_tag),
                                    modifier = Modifier
                                        .size(13.dp)
                                        .clickable {
                                            tags.remove(tag)
                                            hasDirtyChange = true
                                        }
                                )
                            }
                        }
                    }

                    if (tags.size < 15) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            color = Color.Transparent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showTagDialog = true }
                                .testTag("editor_add_tag_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(14.dp))
                                Text(
                                    text = stringResource(R.string.editor_tags_label),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }

                // Saved AI Summary Card
                if (aiSummary.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = ext.aiContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrandSparkBadge(label = stringResource(R.string.ai_summary_badge))
                                IconButton(
                                    onClick = {
                                        aiSummary = ""
                                        hasDirtyChange = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_clear),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            RichMarkdownPreview(markdown = aiSummary)
                        }
                    }
                }

                // Body Content or Live Preview
                if (previewMode) {
                    RichMarkdownPreview(markdown = content)
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (content.isEmpty() && checklist.isEmpty()) {
                            Text(
                                text = stringResource(R.string.editor_body_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        }
                        BasicTextField(
                            value = content,
                            onValueChange = { if (it.length <= 50_000) updateContent(it) },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_body_input")
                        )
                    }
                }

                // Interactive Checklist Section
                if (checklist.isNotEmpty() || noteType == "checklist") {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = ext.cardBorder)
                    val doneCount = checklist.count { it.checked }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "قائمة المهام ($doneCount/${checklist.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (checklist.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { doneCount.toFloat() / checklist.size.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                    checklist.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.checked,
                                onCheckedChange = { checked ->
                                    checklist[index] = item.copy(checked = checked)
                                    hasDirtyChange = true
                                }
                            )
                            BasicTextField(
                                value = item.text,
                                onValueChange = { updated ->
                                    if (updated.length <= 400) {
                                        checklist[index] = item.copy(text = updated)
                                        hasDirtyChange = true
                                    }
                                },
                                textStyle = TextStyle(
                                    fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                    fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                                    color = if (item.checked) {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    } else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (item.checked) TextDecoration.LineThrough else null
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (item.text.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.editor_checklist_hint),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                    inner()
                                }
                            )
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        val prev = checklist[index - 1]
                                        checklist[index - 1] = checklist[index]
                                        checklist[index] = prev
                                        hasDirtyChange = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = stringResource(R.string.cd_move_up),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (index < checklist.lastIndex) {
                                IconButton(
                                    onClick = {
                                        val next = checklist[index + 1]
                                        checklist[index + 1] = checklist[index]
                                        checklist[index] = next
                                        hasDirtyChange = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = stringResource(R.string.cd_move_down),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    checklist.removeAt(index)
                                    hasDirtyChange = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            if (checklist.size < 100) {
                                checklist.add(ChecklistItem(id = UUID.randomUUID().toString(), text = "", checked = false))
                                noteType = "checklist"
                                hasDirtyChange = true
                            }
                        },
                        modifier = Modifier.testTag("editor_add_checklist_item")
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_add_task))
                    }
                }

                Spacer(Modifier.height(96.dp))
            }

            // Expandable Paper Color Swatches Bar
            AnimatedVisibility(visible = showColorBar) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ALLOWED_PAPER_COLORS.forEach { key ->
                            val selected = key == colorKey
                            val swatchColor = ext.notePaperColor(key)
                            val label = paperColorNameArabic(key)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        colorKey = key
                                        hasDirtyChange = true
                                    }
                                    .padding(4.dp)
                                    .semantics { contentDescription = "${label}" }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else ext.cardBorder,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Markdown Formatting Bar (when editing)
            if (!previewMode) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = paperBg.copy(alpha = 0.96f),
                    border = BorderStroke(0.5.dp, ext.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FormatButton(Icons.Outlined.Title, "عنوان") {
                            updateContent(if (content.isBlank()) "# " else "$content\n# ")
                        }
                        FormatButton(Icons.Outlined.FormatBold, "غامق") {
                            updateContent("$content **نص عريض**")
                        }
                        FormatButton(Icons.Outlined.FormatItalic, "مائل") {
                            updateContent("$content *نص مائل*")
                        }
                        FormatButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "قائمة نقطية") {
                            updateContent(if (content.isBlank()) "- " else "$content\n- ")
                        }
                        FormatButton(Icons.Outlined.FormatQuote, "اقتباس") {
                            updateContent(if (content.isBlank()) "> " else "$content\n> ")
                        }
                        FormatButton(Icons.Outlined.Code, "كود") {
                            updateContent("$content `كود`")
                        }
                        FormatButton(Icons.Outlined.CheckBox, "إضافة مهمة") {
                            if (checklist.size < 100) {
                                checklist.add(ChecklistItem(id = UUID.randomUUID().toString(), text = "", checked = false))
                                noteType = "checklist"
                                hasDirtyChange = true
                            }
                        }
                    }
                }
            }

            // Bottom Docked Intelligent Toolbar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showColorBar = !showColorBar },
                            modifier = Modifier.testTag("editor_color_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = stringResource(R.string.editor_paper_color),
                                tint = if (showColorBar) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { launchVoiceDictation() },
                            modifier = Modifier.testTag("editor_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = stringResource(R.string.editor_dictate),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { launchImageScan() },
                            modifier = Modifier.testTag("editor_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DocumentScanner,
                                contentDescription = stringResource(R.string.editor_scan_image),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "${stringResource(R.string.editor_words_count, wordCount.toInt())} • ${
                            stringResource(R.string.editor_read_time, readMinutes)
                        }",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ext.aiContainer,
                        contentColor = ext.onAiContainer,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showAiSheet = true }
                            .testTag("editor_ai_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ext.aiAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.editor_ai_button),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAiSheet) {
        NoteAiBottomSheet(
            aiState = aiState,
            onDismiss = { showAiSheet = false },
            onRunAction = { action, label ->
                onRunAiAction(action, label, title, bodyForAi)
            },
            onExtractTasks = { onExtractTasks(title, bodyForAi) },
            onSuggestMeta = { onSuggestMeta(bodyForAi) },
            onPickImageToScan = { launchImageScan() },
            onRunCustomPrompt = { prompt -> onCustomPrompt(prompt, title, bodyForAi) },
            onInsertText = { generated ->
                val updated = if (content.isBlank()) generated else "$content\n\n$generated"
                updateContent(updated)
                showAiSheet = false
                onResetAiState()
                onShowMessage("تم إدراج النص في الملاحظة")
            },
            onReplaceText = { generated ->
                updateContent(generated)
                showAiSheet = false
                onResetAiState()
                onShowMessage("تم استبدال محتوى الملاحظة")
            },
            onSaveSummary = { summary ->
                aiSummary = summary.take(4000)
                hasDirtyChange = true
                showAiSheet = false
                onResetAiState()
                onShowMessage("تم حفظ الملخص الذكي أعلى الملاحظة")
            },
            onApplyTasks = { extracted ->
                val available = (100 - checklist.size).coerceAtLeast(0)
                extracted.take(available).forEach { taskText ->
                    checklist.add(ChecklistItem(id = UUID.randomUUID().toString(), text = taskText, checked = false))
                }
                noteType = "checklist"
                hasDirtyChange = true
                showAiSheet = false
                onResetAiState()
                onShowMessage("تمت إضافة المهام المستخرجة")
            },
            onApplyMeta = { meta ->
                if (meta.title.isNotBlank()) title = meta.title
                meta.tags.forEach { t ->
                    if (tags.size < 15 && t !in tags) tags.add(t)
                }
                hasDirtyChange = true
                showAiSheet = false
                onResetAiState()
                onShowMessage("تم تطبيق العنوان والوسوم")
            },
            onCopyText = { text ->
                clipboard.setText(AnnotatedString(text))
                onShowMessage(copiedMsg)
            },
            onReset = onResetAiState
        )
    }

    if (showTagDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(stringResource(R.string.editor_add_tag)) },
            text = {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { if (it.length <= 32) newTag = it },
                    singleLine = true,
                    placeholder = { Text("مثال: عمل، أفكار، قراءة") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newTag.trim().removePrefix("#")
                        if (cleaned.isNotEmpty() && cleaned !in tags && tags.size < 15) {
                            tags.add(cleaned)
                            hasDirtyChange = true
                        }
                        showTagDialog = false
                    },
                    enabled = newTag.trim().isNotEmpty()
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.editor_delete_confirm_title)) },
            text = { Text(stringResource(R.string.editor_delete_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteForever()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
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
private fun FormatButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}
