package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    val id: String = "",
    val text: String = "",
    val checked: Boolean = false
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.take(64),
        "text" to text.take(400),
        "checked" to checked
    )
}

@Keep
@IgnoreExtraProperties
data class NoteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val tags: List<String> = emptyList(),
    val colorKey: String = "ivory",
    val notebookId: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val aiSummary: String = "",
    val wordCount: Long = 0L,
    val reminderAtMillis: Long = 0L,
    val noteType: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotebookItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = "folder",
    val colorKey: String = "teal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class NotesViewMode { GRID, LIST }
enum class NoteFilter { ALL, PINNED, CHECKLISTS, REMINDERS, ARCHIVE, TRASH }

val ALLOWED_PAPER_COLORS = listOf("ivory", "sand", "sage", "mist", "rose", "lavender")
val ALLOWED_NOTEBOOK_COLORS = listOf("teal", "amber", "sage", "slate", "rose", "indigo")
val ALLOWED_NOTEBOOK_ICONS = listOf("folder", "work", "personal", "ideas", "study", "journal", "travel")

fun safePaperColorKey(raw: String): String =
    if (raw in ALLOWED_PAPER_COLORS) raw else "ivory"

fun safeNotebookColorKey(raw: String): String =
    if (raw in ALLOWED_NOTEBOOK_COLORS) raw else "teal"

fun safeNotebookIconKey(raw: String): String =
    if (raw in ALLOWED_NOTEBOOK_ICONS) raw else "folder"

fun safeNoteType(raw: String): String =
    if (raw == "checklist") "checklist" else "text"

fun countWords(title: String, content: String, checklist: List<ChecklistItem>): Long {
    val combined = buildString {
        if (title.isNotBlank()) append(title).append(' ')
        if (content.isNotBlank()) append(content).append(' ')
        checklist.forEach { item ->
            if (item.text.isNotBlank()) append(item.text).append(' ')
        }
    }.trim()
    if (combined.isEmpty()) return 0L
    return combined.split(Regex("\\s+")).count { it.isNotBlank() }.toLong().coerceAtMost(500_000L)
}

fun estimateReadingMinutes(wordCount: Long): Int {
    if (wordCount <= 0L) return 0
    return ((wordCount + 179L) / 180L).toInt().coerceAtLeast(1)
}

fun formatRelativeArabicDate(timestamp: Timestamp?): String {
    val date = timestamp?.toDate() ?: return "الآن"
    val now = System.currentTimeMillis()
    val diffMs = (now - date.time).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        minutes < 1 -> "الآن"
        minutes < 60 -> "منذ $minutes د"
        hours < 24 -> "منذ $hours س"
        days == 1L -> "أمس"
        days < 7 -> "منذ $days أيام"
        else -> {
            val fmt = SimpleDateFormat("d MMM", Locale.forLanguageTag("ar"))
            fmt.format(date)
        }
    }
}

fun formatReminderArabic(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("d MMM • hh:mm a", Locale.forLanguageTag("ar"))
    return fmt.format(Date(millis))
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false
)

data class SuggestedNoteMeta(
    val title: String,
    val tags: List<String>
)
