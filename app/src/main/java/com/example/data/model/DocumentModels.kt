package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs

enum class DocFormat(
    val key: String,
    val label: String,
    val extension: String,
    val mimeType: String
) {
    PDF("pdf", "PDF", "pdf", "application/pdf"),
    DOCX(
        "docx",
        "Word",
        "docx",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    ),
    XLSX(
        "xlsx",
        "Excel",
        "xlsx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    ),
    CSV("csv", "CSV", "csv", "text/csv"),
    PPTX(
        "pptx",
        "PowerPoint",
        "pptx",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    ),
    TXT("txt", "نص", "txt", "text/plain"),
    MD("md", "Markdown", "md", "text/markdown"),
    HTML("html", "HTML", "html", "text/html"),
    JSON("json", "JSON", "json", "application/json"),
    XML("xml", "XML", "xml", "application/xml"),
    RTF("rtf", "RTF", "rtf", "application/rtf");

    companion object {
        fun fromKey(raw: String): DocFormat =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: TXT

        fun detectFromNameAndMime(fileName: String, mimeType: String?): DocFormat? {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            when (ext) {
                "pdf" -> return PDF
                "docx" -> return DOCX
                "xlsx", "xlsm" -> return XLSX
                "csv", "tsv" -> return CSV
                "pptx", "ppsx" -> return PPTX
                "txt", "log", "ini" -> return TXT
                "md", "markdown" -> return MD
                "html", "htm" -> return HTML
                "json" -> return JSON
                "xml" -> return XML
                "rtf" -> return RTF
                "doc", "xls", "ppt" -> return null // legacy binary Office
            }
            val mime = mimeType.orEmpty().lowercase(Locale.ROOT)
            return when {
                mime == "application/pdf" -> PDF
                mime.contains("wordprocessingml") -> DOCX
                mime.contains("spreadsheetml") -> XLSX
                mime == "text/csv" || mime == "text/comma-separated-values" -> CSV
                mime.contains("presentationml") -> PPTX
                mime == "text/markdown" -> MD
                mime == "text/html" -> HTML
                mime == "application/json" -> JSON
                mime == "text/xml" || mime == "application/xml" -> XML
                mime == "application/rtf" || mime == "text/rtf" -> RTF
                mime.startsWith("text/") -> TXT
                mime == "application/msword" ||
                    mime == "application/vnd.ms-excel" ||
                    mime == "application/vnd.ms-powerpoint" -> null
                else -> TXT
            }
        }
    }
}

val ALLOWED_DOC_FORMAT_KEYS = DocFormat.entries.map { it.key }

@Keep
@IgnoreExtraProperties
data class StudyDocumentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val format: String = "txt",
    val fileName: String = "",
    val localStorageKey: String = "",
    val fileSizeBytes: Long = 0L,
    val unitCount: Long = 0L,
    val previewExcerpt: String = "",
    val studyNotes: String = "",
    val aiSummary: String = "",
    val notebookId: String = "",
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val docFormat: DocFormat
        get() = DocFormat.fromKey(format)
}

data class SheetData(
    val name: String = "ورقة 1",
    val rows: List<List<String>> = List(6) { List(4) { "" } }
) {
    val rowCount: Int get() = rows.size
    val colCount: Int get() = rows.maxOfOrNull { it.size } ?: 0
}

data class SlideData(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val speakerNotes: String = ""
)

sealed interface EditableDocumentContent {
    data class TextDocument(val text: String) : EditableDocumentContent
    data class SpreadsheetDocument(val sheets: List<SheetData>) : EditableDocumentContent
    data class SlideDeckDocument(val slides: List<SlideData>) : EditableDocumentContent
    data class PdfDocumentState(val pageCount: Int, val extractedText: String) : EditableDocumentContent
}

data class StudyFlashcard(
    val front: String,
    val back: String
)

data class StudyQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

enum class DocFilter { ALL, PDF, WORD, EXCEL, POWERPOINT, TEXT, FAVORITES }

fun formatBytesArabic(bytes: Long): String {
    if (bytes <= 0L) return "جديد"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun excelColumnLetter(indexZeroBased: Int): String {
    var n = indexZeroBased
    val sb = StringBuilder()
    while (n >= 0) {
        sb.append(('A' + (n % 26)))
        n = (n / 26) - 1
    }
    return sb.reverse().toString()
}

private fun parseExcelCellRef(ref: String): Pair<Int, Int>? {
    val match = Regex("^([A-Za-z]+)([0-9]+)$").matchEntire(ref.trim()) ?: return null
    val letters = match.groupValues[1].uppercase(Locale.ROOT)
    val row = match.groupValues[2].toIntOrNull()?.minus(1) ?: return null
    var col = 0
    for (ch in letters) {
        col = col * 26 + (ch - 'A' + 1)
    }
    return row to (col - 1)
}

/**
 * Evaluates simple spreadsheet formulas (=SUM, =AVG, =AVERAGE, =COUNT, =MIN, =MAX)
 * over cell ranges (e.g. A1:A5) or comma-separated refs/numbers. Returns raw text if not a formula.
 */
fun evaluateSimpleFormula(raw: String, sheet: SheetData): String {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("=")) return raw
    val expr = trimmed.drop(1).trim()
    val match = Regex("^(SUM|AVG|AVERAGE|COUNT|MIN|MAX)\\((.+)\\)$", RegexOption.IGNORE_CASE)
        .matchEntire(expr) ?: return raw
    val fn = match.groupValues[1].uppercase(Locale.ROOT)
    val argStr = match.groupValues[2]
    val values = mutableListOf<Double>()

    argStr.split(',').forEach { token ->
        val t = token.trim()
        if (':' in t) {
            val parts = t.split(':')
            val start = parseExcelCellRef(parts.getOrNull(0).orEmpty())
            val end = parseExcelCellRef(parts.getOrNull(1).orEmpty())
            if (start != null && end != null) {
                val rMin = minOf(start.first, end.first)
                val rMax = maxOf(start.first, end.first)
                val cMin = minOf(start.second, end.second)
                val cMax = maxOf(start.second, end.second)
                for (r in rMin..rMax) {
                    val row = sheet.rows.getOrNull(r) ?: continue
                    for (c in cMin..cMax) {
                        val cellText = row.getOrNull(c)?.trim().orEmpty()
                        if (!cellText.startsWith("=")) {
                            cellText.toDoubleOrNull()?.let { values.add(it) }
                        }
                    }
                }
            }
        } else {
            val ref = parseExcelCellRef(t)
            if (ref != null) {
                val cellText = sheet.rows.getOrNull(ref.first)?.getOrNull(ref.second)?.trim().orEmpty()
                if (!cellText.startsWith("=")) {
                    cellText.toDoubleOrNull()?.let { values.add(it) }
                }
            } else {
                t.toDoubleOrNull()?.let { values.add(it) }
            }
        }
    }

    if (fn == "COUNT") return values.size.toString()
    if (values.isEmpty()) return "0"
    val result = when (fn) {
        "SUM" -> values.sum()
        "AVG", "AVERAGE" -> values.average()
        "MIN" -> values.minOrNull() ?: 0.0
        "MAX" -> values.maxOrNull() ?: 0.0
        else -> 0.0
    }
    return if (abs(result - result.toLong()) < 1e-9) {
        result.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", result)
    }
}

fun flattenDocumentForAi(title: String, content: EditableDocumentContent, studyNotes: String): String {
    return buildString {
        if (title.isNotBlank()) append("العنوان: $title\n\n")
        when (content) {
            is EditableDocumentContent.TextDocument -> append(content.text.take(18_000))
            is EditableDocumentContent.SpreadsheetDocument -> {
                content.sheets.take(6).forEach { sheet ->
                    append("### ورقة: ${sheet.name}\n")
                    sheet.rows.take(80).forEach { row ->
                        if (row.any { it.isNotBlank() }) {
                            append(row.joinToString(" | ") { evaluateSimpleFormula(it, sheet) })
                            append('\n')
                        }
                    }
                    append('\n')
                }
            }
            is EditableDocumentContent.SlideDeckDocument -> {
                content.slides.take(40).forEachIndexed { idx, slide ->
                    append("### شريحة ${idx + 1}: ${slide.title.ifBlank { "بلا عنوان" }}\n")
                    if (slide.body.isNotBlank()) append(slide.body).append('\n')
                    if (slide.speakerNotes.isNotBlank()) append("ملاحظات المحاضر: ${slide.speakerNotes}\n")
                    append('\n')
                }
            }
            is EditableDocumentContent.PdfDocumentState -> {
                if (content.extractedText.isNotBlank()) {
                    append(content.extractedText.take(16_000))
                } else {
                    append("(ملف PDF مكوّن من ${content.pageCount} صفحة)")
                }
            }
        }
        if (studyNotes.isNotBlank()) {
            append("\n\n### ملاحظات الطالب:\n")
            append(studyNotes.take(6_000))
        }
    }
}
