package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NoteAiAction
import com.example.data.model.SuggestedNoteMeta
import com.example.ui.NoteAiUiState
import com.example.ui.components.BrandSparkBadge
import com.example.ui.components.RichMarkdownPreview
import com.example.ui.theme.MidadTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteAiBottomSheet(
    aiState: NoteAiUiState,
    onDismiss: () -> Unit,
    onRunAction: (NoteAiAction, String) -> Unit,
    onExtractTasks: () -> Unit,
    onSuggestMeta: () -> Unit,
    onPickImageToScan: () -> Unit,
    onRunCustomPrompt: (String) -> Unit,
    onInsertText: (String) -> Unit,
    onReplaceText: (String) -> Unit,
    onSaveSummary: (String) -> Unit,
    onApplyTasks: (List<String>) -> Unit,
    onApplyMeta: (SuggestedNoteMeta) -> Unit,
    onCopyText: (String) -> Unit,
    onReset: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = MidadTheme.extendedColors
    var customPrompt by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = ext.aiAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_sheet_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.ai_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (aiState !is NoteAiUiState.Idle) {
                    TextButton(onClick = onReset) {
                        Text(stringResource(R.string.cd_clear))
                    }
                }
            }

            // Quick AI Action Chips
            val summarizeLabel = stringResource(R.string.ai_action_summarize)
            val polishLabel = stringResource(R.string.ai_action_polish)
            val expandLabel = stringResource(R.string.ai_action_expand)
            val formalLabel = stringResource(R.string.ai_action_tone_formal)
            val conciseLabel = stringResource(R.string.ai_action_tone_concise)
            val translateEnLabel = stringResource(R.string.ai_action_translate_en)
            val translateArLabel = stringResource(R.string.ai_action_translate_ar)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiActionChip(summarizeLabel, Icons.Outlined.Summarize, "ai_summarize") {
                    onRunAction(NoteAiAction.SUMMARIZE, summarizeLabel)
                }
                AiActionChip(polishLabel, Icons.Outlined.AutoFixHigh, "ai_polish") {
                    onRunAction(NoteAiAction.POLISH, polishLabel)
                }
                AiActionChip(stringResource(R.string.ai_action_tasks), Icons.Outlined.CheckBox, "ai_tasks") {
                    onExtractTasks()
                }
                AiActionChip(expandLabel, Icons.Outlined.Psychology, "ai_expand") {
                    onRunAction(NoteAiAction.EXPAND, expandLabel)
                }
                AiActionChip(stringResource(R.string.ai_action_auto_meta), Icons.Outlined.Label, "ai_meta") {
                    onSuggestMeta()
                }
                AiActionChip(stringResource(R.string.ai_action_scan), Icons.Outlined.DocumentScanner, "ai_scan") {
                    onPickImageToScan()
                }
                AiActionChip(formalLabel, Icons.Outlined.WorkOutline, "ai_formal") {
                    onRunAction(NoteAiAction.TONE_FORMAL, formalLabel)
                }
                AiActionChip(conciseLabel, Icons.Outlined.Compress, "ai_concise") {
                    onRunAction(NoteAiAction.TONE_CONCISE, conciseLabel)
                }
                AiActionChip(translateEnLabel, Icons.Outlined.Translate, "ai_translate_en") {
                    onRunAction(NoteAiAction.TRANSLATE_EN, translateEnLabel)
                }
                AiActionChip(translateArLabel, Icons.Outlined.Translate, "ai_translate_ar") {
                    onRunAction(NoteAiAction.TRANSLATE_AR, translateArLabel)
                }
            }

            // Custom Prompt Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customPrompt,
                    onValueChange = { customPrompt = it },
                    placeholder = { Text(stringResource(R.string.ai_custom_prompt_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_custom_prompt_input")
                )
                IconButton(
                    onClick = {
                        val p = customPrompt.trim()
                        if (p.isNotEmpty()) {
                            onRunCustomPrompt(p)
                            customPrompt = ""
                        }
                    },
                    enabled = customPrompt.isNotBlank() && aiState !is NoteAiUiState.Loading,
                    modifier = Modifier.testTag("ai_custom_prompt_send")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send),
                        tint = if (customPrompt.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                }
            }

            // Dynamic AI Output Card
            when (aiState) {
                is NoteAiUiState.Idle -> Unit

                is NoteAiUiState.Loading -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ext.aiAccent,
                                strokeWidth = 2.dp
                            )
                            Column {
                                Text(
                                    text = aiState.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.ai_thinking),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is NoteAiUiState.StreamingText -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandSparkBadge(label = aiState.label)
                            RichMarkdownPreview(markdown = aiState.text)
                        }
                    }
                }

                is NoteAiUiState.TextResult -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BrandSparkBadge(label = aiState.label)
                                IconButton(
                                    onClick = { onCopyText(aiState.text) },
                                    modifier = Modifier.testTag("ai_copy_result")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            RichMarkdownPreview(markdown = aiState.text)

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (aiState.action == NoteAiAction.SUMMARIZE) {
                                    Button(
                                        onClick = { onSaveSummary(aiState.text) },
                                        modifier = Modifier.testTag("ai_apply_summary")
                                    ) {
                                        Text(stringResource(R.string.ai_apply_summary))
                                    }
                                }
                                FilledTonalButton(
                                    onClick = { onInsertText(aiState.text) },
                                    modifier = Modifier.testTag("ai_apply_insert")
                                ) {
                                    Text(stringResource(R.string.ai_apply_insert))
                                }
                                OutlinedButton(
                                    onClick = { onReplaceText(aiState.text) },
                                    modifier = Modifier.testTag("ai_apply_replace")
                                ) {
                                    Text(stringResource(R.string.ai_apply_replace))
                                }
                            }
                        }
                    }
                }

                is NoteAiUiState.TasksResult -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandSparkBadge(label = stringResource(R.string.ai_action_tasks))
                            aiState.tasks.forEach { task ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckBox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Text(
                                        text = task,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Button(
                                onClick = { onApplyTasks(aiState.tasks) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_apply_tasks")
                            ) {
                                Text(stringResource(R.string.ai_apply_tasks))
                            }
                        }
                    }
                }

                is NoteAiUiState.MetaResult -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandSparkBadge(label = stringResource(R.string.ai_action_auto_meta))
                            if (aiState.meta.title.isNotBlank()) {
                                Text(
                                    text = aiState.meta.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                aiState.meta.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = { onApplyMeta(aiState.meta) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_apply_meta")
                            ) {
                                Text(stringResource(R.string.ai_apply_meta))
                            }
                        }
                    }
                }

                is NoteAiUiState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            TextButton(onClick = onReset) {
                                Text(stringResource(R.string.action_close))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AiActionChip(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    val ext = MidadTheme.extendedColors
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ext.aiAccent,
                modifier = Modifier.size(16.dp)
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.testTag(tag)
    )
}
