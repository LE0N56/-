package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DocFormat
import com.example.data.model.StudyFlashcard
import com.example.data.model.StudyQuizQuestion
import com.example.ui.StudyAiUiState
import com.example.ui.components.RichMarkdownPreview
import com.example.ui.theme.MidadTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudyAiSheet(
    docFormat: DocFormat,
    aiState: StudyAiUiState,
    onDismiss: () -> Unit,
    onSummarize: () -> Unit,
    onKeyTerms: () -> Unit,
    onAnalyzeData: () -> Unit,
    onGenerateFlashcards: () -> Unit,
    onGenerateQuiz: () -> Unit,
    onCustomPrompt: (String) -> Unit,
    onSaveSummaryToDoc: (String) -> Unit,
    onSaveResultAsNote: (String, String) -> Unit,
    onReset: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ext = MidadTheme.extendedColors
    val clipboard = LocalClipboardManager.current
    var customPrompt by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.aiContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = ext.aiAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.docs_ai_study),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "لخّص، استخرج المصطلحات، أو اختبر نفسك بالذكاء الاصطناعي",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (aiState !is StudyAiUiState.Idle) {
                    IconButton(onClick = onReset) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "إعادة ضبط")
                    }
                }
            }

            // Quick Study Action Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudyActionChip(
                    label = stringResource(R.string.docs_summarize_doc),
                    icon = Icons.Outlined.Summarize,
                    testTag = "study_ai_summarize",
                    onClick = onSummarize
                )
                StudyActionChip(
                    label = stringResource(R.string.docs_key_terms),
                    icon = Icons.Outlined.Book,
                    testTag = "study_ai_terms",
                    onClick = onKeyTerms
                )
                StudyActionChip(
                    label = stringResource(R.string.docs_flashcards_title),
                    icon = Icons.Outlined.Style,
                    testTag = "study_ai_flashcards",
                    onClick = onGenerateFlashcards
                )
                StudyActionChip(
                    label = stringResource(R.string.docs_quiz_title),
                    icon = Icons.Outlined.Quiz,
                    testTag = "study_ai_quiz",
                    onClick = onGenerateQuiz
                )
                if (docFormat == DocFormat.XLSX || docFormat == DocFormat.CSV) {
                    StudyActionChip(
                        label = stringResource(R.string.docs_explain_data),
                        icon = Icons.Outlined.Analytics,
                        testTag = "study_ai_analyze_data",
                        onClick = onAnalyzeData
                    )
                }
            }

            // Custom Prompt Input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customPrompt,
                    onValueChange = { customPrompt = it },
                    placeholder = { Text("اسأل أي سؤال حول هذا المستند…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("study_ai_custom_input")
                )
                IconButton(
                    onClick = {
                        val q = customPrompt.trim()
                        if (q.isNotEmpty()) {
                            onCustomPrompt(q)
                            customPrompt = ""
                        }
                    },
                    enabled = customPrompt.isNotBlank() && aiState !is StudyAiUiState.Loading,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .testTag("study_ai_custom_send")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            // State Output Area
            when (aiState) {
                is StudyAiUiState.Idle -> Unit
                is StudyAiUiState.Loading -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "${aiState.label}…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                is StudyAiUiState.StreamingText -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = aiState.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.aiAccent
                            )
                            RichMarkdownPreview(markdown = aiState.text)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                is StudyAiUiState.TextResult -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = aiState.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.aiAccent
                            )
                            RichMarkdownPreview(markdown = aiState.text)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveSummaryToDoc(aiState.text) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text("حفظ كملخص للمستند")
                                }
                                OutlinedButton(
                                    onClick = { onSaveResultAsNote(aiState.label, aiState.text) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.docs_save_to_notes))
                                }
                                OutlinedButton(
                                    onClick = { clipboard.setText(AnnotatedString(aiState.text)) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.action_copy))
                                }
                            }
                        }
                    }
                }
                is StudyAiUiState.FlashcardsResult -> {
                    FlashcardsDeckView(
                        cards = aiState.cards,
                        onSaveAsNote = {
                            val formatted = aiState.cards.mapIndexed { idx, c ->
                                "### بطاقة ${idx + 1}\n**س:** ${c.front}\n**ج:** ${c.back}"
                            }.joinToString("\n\n")
                            onSaveResultAsNote("بطاقات حفظ ومراجعة", formatted)
                        }
                    )
                }
                is StudyAiUiState.QuizResult -> {
                    InteractiveQuizView(
                        questions = aiState.questions,
                        onSaveAsNote = {
                            val formatted = aiState.questions.mapIndexed { idx, q ->
                                val opts = q.options.mapIndexed { oi, o ->
                                    val mark = if (oi == q.correctIndex) "✅" else "○"
                                    "$mark $o"
                                }.joinToString("\n")
                                "### س${idx + 1}: ${q.question}\n$opts\n\n*الشرح:* ${q.explanation}"
                            }.joinToString("\n\n")
                            onSaveResultAsNote("أسئلة مراجعة واختبار", formatted)
                        }
                    )
                }
                is StudyAiUiState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = aiState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyActionChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = MidadTheme.extendedColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = ext.aiContainer.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.25f)),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ext.aiAccent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = ext.onAiContainer
            )
        }
    }
}

@Composable
private fun FlashcardsDeckView(
    cards: List<StudyFlashcard>,
    onSaveAsNote: () -> Unit
) {
    var index by remember(cards) { mutableIntStateOf(0) }
    var showBack by remember(cards, index) { mutableStateOf(false) }
    val card = cards[index.coerceIn(0, cards.lastIndex)]
    val ext = MidadTheme.extendedColors

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "بطاقة ${index + 1} من ${cards.size}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(onClick = onSaveAsNote) {
                Text(stringResource(R.string.docs_save_to_notes))
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable { showBack = !showBack }
                .testTag("flashcard_surface"),
            shape = RoundedCornerShape(20.dp),
            color = if (showBack) MaterialTheme.colorScheme.primaryContainer
            else ext.aiContainer,
            border = BorderStroke(
                1.5.dp,
                if (showBack) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else ext.aiAccent.copy(alpha = 0.45f)
            )
        ) {
            AnimatedContent(
                targetState = showBack,
                label = "flashcard_flip"
            ) { isBack ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (isBack) "الإجابة" else "السؤال / المصطلح",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBack) MaterialTheme.colorScheme.primary else ext.aiAccent
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (isBack) card.back else card.front,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isBack) "اضغط للعودة للسؤال" else "اضغط لإظهار الإجابة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = { if (index > 0) index-- },
                enabled = index > 0,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("السابقة")
            }
            Button(
                onClick = { if (index < cards.lastIndex) index++ },
                enabled = index < cards.lastIndex,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("التالية")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun InteractiveQuizView(
    questions: List<StudyQuizQuestion>,
    onSaveAsNote: () -> Unit
) {
    val selectedAnswers = remember(questions) { mutableStateMapOf<Int, Int>() }
    val ext = MidadTheme.extendedColors
    val answeredCount = selectedAnswers.size
    val correctCount = questions.indices.count { i -> selectedAnswers[i] == questions[i].correctIndex }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "النتيجة: $correctCount / ${questions.size} (أجبت $answeredCount)",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            TextButton(onClick = onSaveAsNote) {
                Text(stringResource(R.string.docs_save_to_notes))
            }
        }

        questions.forEachIndexed { qIdx, q ->
            val picked = selectedAnswers[qIdx]
            val isAnswered = picked != null
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${qIdx + 1}. ${q.question}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    q.options.forEachIndexed { oIdx, option ->
                        val isSelected = picked == oIdx
                        val isCorrect = oIdx == q.correctIndex
                        val bg = when {
                            isAnswered && isCorrect -> ext.accentSage.copy(alpha = 0.20f)
                            isAnswered && isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                        val borderCol = when {
                            isAnswered && isCorrect -> ext.accentSage
                            isAnswered && isSelected && !isCorrect -> MaterialTheme.colorScheme.error
                            else -> ext.cardBorder
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !isAnswered) {
                                    selectedAnswers[qIdx] = oIdx
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = BorderStroke(1.dp, borderCol)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isAnswered && isCorrect) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "إجابة صحيحة",
                                        tint = ext.accentSage,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (isAnswered && isSelected && !isCorrect) {
                                    Icon(
                                        Icons.Rounded.Cancel,
                                        contentDescription = "إجابة خاطئة",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (isAnswered && q.explanation.isNotBlank()) {
                        Text(
                            text = "💡 ${q.explanation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
