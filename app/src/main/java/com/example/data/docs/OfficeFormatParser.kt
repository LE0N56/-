package com.example.data.docs

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Xml
import com.example.data.model.DocFormat
import com.example.data.model.EditableDocumentContent
import com.example.data.model.SheetData
import com.example.data.model.SlideData
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

object OfficeFormatParser {

    private fun readZipEntries(file: File): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            var totalBytes = 0L
            while (entry != null && totalBytes < 40L * 1024L * 1024L) {
                if (!entry.isDirectory) {
                    val bytes = zis.readBytes()
                    totalBytes += bytes.size
                    entries[entry.name] = bytes
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return entries
    }

    private fun localTag(rawName: String?): String {
        val name = rawName ?: return ""
        val idx = name.indexOf(':')
        return if (idx >= 0) name.substring(idx + 1) else name
    }

    private fun newParser(bytes: ByteArray): XmlPullParser {
        return Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(ByteArrayInputStream(bytes), "UTF-8")
        }
    }

    private fun naturalNumber(name: String): Int {
        val match = Regex("(\\d+)\\.xml$", RegexOption.IGNORE_CASE).find(name)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun parseFile(file: File, format: DocFormat): EditableDocumentContent {
        return when (format) {
            DocFormat.PDF -> {
                val pages = countPdfPages(file)
                EditableDocumentContent.PdfDocumentState(pageCount = pages, extractedText = "")
            }
            DocFormat.DOCX -> EditableDocumentContent.TextDocument(parseDocx(file))
            DocFormat.XLSX -> EditableDocumentContent.SpreadsheetDocument(parseXlsx(file))
            DocFormat.CSV -> EditableDocumentContent.SpreadsheetDocument(listOf(parseCsv(file)))
            DocFormat.PPTX -> EditableDocumentContent.SlideDeckDocument(parsePptx(file))
            DocFormat.RTF -> EditableDocumentContent.TextDocument(stripRtf(file.readText(StandardCharsets.UTF_8)))
            DocFormat.HTML -> EditableDocumentContent.TextDocument(stripHtml(file.readText(StandardCharsets.UTF_8)))
            DocFormat.TXT, DocFormat.MD, DocFormat.JSON, DocFormat.XML -> {
                val raw = file.readText(StandardCharsets.UTF_8).removePrefix("\uFEFF")
                EditableDocumentContent.TextDocument(raw)
            }
        }
    }

    // --- PDF ---

    fun countPdfPages(file: File): Int {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    fun renderPdfPage(file: File, pageIndex: Int, maxWidth: Int = 1440): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (maxWidth.toFloat() / page.width.coerceAtLeast(1).toFloat())
                            .coerceIn(1.0f, 3.0f)
                        val w = (page.width * scale).toInt().coerceIn(1, 2200)
                        val h = (page.height * scale).toInt().coerceIn(1, 3200)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    // --- Word (.docx) ---

    private fun parseDocx(file: File): String {
        val entries = readZipEntries(file)
        val docBytes = entries["word/document.xml"] ?: return ""
        val parser = newParser(docBytes)
        val output = StringBuilder()

        var inParagraph = false
        var inTable = false
        var inTableCell = false
        var inRun = false
        var inText = false
        var isBold = false
        var isItalic = false
        var isHeading1 = false
        var isHeading2 = false
        var isHeading3 = false
        var isListItem = false
        val paraText = StringBuilder()
        val cellText = StringBuilder()
        val tableRowCells = mutableListOf<String>()

        fun flushParagraph() {
            val cleaned = paraText.toString().trim()
            if (cleaned.isNotEmpty()) {
                if (inTableCell) {
                    if (cellText.isNotEmpty()) cellText.append(" ")
                    cellText.append(cleaned)
                } else {
                    when {
                        isHeading1 -> output.append("# ").append(cleaned)
                        isHeading2 -> output.append("## ").append(cleaned)
                        isHeading3 -> output.append("### ").append(cleaned)
                        isListItem -> output.append("- ").append(cleaned)
                        else -> output.append(cleaned)
                    }
                    output.append("\n\n")
                }
            }
            paraText.clear()
            isHeading1 = false
            isHeading2 = false
            isHeading3 = false
            isListItem = false
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = localTag(parser.name)
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "tbl" -> inTable = true
                    "tr" -> if (inTable) tableRowCells.clear()
                    "tc" -> if (inTable) {
                        inTableCell = true
                        cellText.clear()
                    }
                    "p" -> {
                        inParagraph = true
                        paraText.clear()
                        isHeading1 = false
                        isHeading2 = false
                        isHeading3 = false
                        isListItem = false
                    }
                    "pStyle" -> if (inParagraph) {
                        val styleVal = parser.getAttributeValue(null, "w:val")
                            ?: parser.getAttributeValue(null, "val")
                            ?: ""
                        val lower = styleVal.lowercase(Locale.ROOT)
                        when {
                            lower.contains("heading1") || lower == "title" || lower == "1" -> isHeading1 = true
                            lower.contains("heading2") || lower.contains("subtitle") || lower == "2" -> isHeading2 = true
                            lower.contains("heading3") || lower == "3" -> isHeading3 = true
                        }
                    }
                    "numPr" -> if (inParagraph) isListItem = true
                    "r" -> {
                        inRun = true
                        isBold = false
                        isItalic = false
                    }
                    "b" -> if (inRun) {
                        val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                        isBold = v == null || (v != "0" && !v.equals("false", true))
                    }
                    "i" -> if (inRun) {
                        val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                        isItalic = v == null || (v != "0" && !v.equals("false", true))
                    }
                    "t" -> if (inRun) inText = true
                    "tab" -> if (inParagraph) paraText.append('\t')
                    "br", "cr" -> if (inParagraph) paraText.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) {
                    val t = parser.text.orEmpty()
                    if (t.isNotEmpty()) {
                        val wrapped = when {
                            isBold && isItalic -> "**$t**"
                            isBold && !isHeading1 && !isHeading2 && !isHeading3 -> "**$t**"
                            isItalic && !isHeading1 && !isHeading2 && !isHeading3 -> "*$t*"
                            else -> t
                        }
                        paraText.append(wrapped)
                    }
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "r" -> {
                        inRun = false
                        isBold = false
                        isItalic = false
                    }
                    "p" -> {
                        if (inParagraph) flushParagraph()
                        inParagraph = false
                    }
                    "tc" -> if (inTableCell) {
                        tableRowCells.add(cellText.toString().trim())
                        inTableCell = false
                    }
                    "tr" -> if (inTable && tableRowCells.isNotEmpty()) {
                        output.append(tableRowCells.joinToString(" | ")).append('\n')
                        tableRowCells.clear()
                    }
                    "tbl" -> {
                        inTable = false
                        output.append('\n')
                    }
                }
            }
            event = parser.next()
        }

        // Normalize stray adjacent bold markers like **foo****bar**
        return output.toString()
            .replace("****", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    // --- Excel (.xlsx) ---

    private fun parseXlsx(file: File): List<SheetData> {
        val entries = readZipEntries(file)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

        // Read sheet names from workbook.xml
        val sheetNames = mutableListOf<String>()
        entries["xl/workbook.xml"]?.let { wbBytes ->
            val parser = newParser(wbBytes)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && localTag(parser.name) == "sheet") {
                    val name = parser.getAttributeValue(null, "name") ?: "ورقة ${sheetNames.size + 1}"
                    sheetNames.add(name)
                }
                event = parser.next()
            }
        }

        val worksheetKeys = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { naturalNumber(it) }

        if (worksheetKeys.isEmpty()) {
            return listOf(SheetData(name = "ورقة 1", rows = List(6) { List(4) { "" } }))
        }

        return worksheetKeys.mapIndexed { idx, key ->
            val sheetName = sheetNames.getOrNull(idx) ?: "ورقة ${idx + 1}"
            val rows = parseXlsxWorksheet(entries.getValue(key), sharedStrings)
            SheetData(name = sheetName, rows = rows)
        }
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = newParser(bytes)
        var inSi = false
        var inText = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = localTag(parser.name)
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) inText = true
                }
                XmlPullParser.TEXT -> if (inText) current.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "si" -> {
                        result.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseXlsxWorksheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val parser = newParser(bytes)
        val cellMap = mutableMapOf<Int, MutableMap<Int, String>>()
        var maxRow = -1
        var maxCol = -1

        var currentRow = 0
        var currentCol = 0
        var cellType = ""
        var inValue = false
        var inInlineText = false
        var inFormula = false
        val buffer = StringBuilder()
        var rowNextAutoCol = 0

        fun colIndexFromRef(ref: String): Int {
            val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
            if (letters.isEmpty()) return rowNextAutoCol
            var col = 0
            for (ch in letters) {
                col = col * 26 + (ch - 'A' + 1)
            }
            return (col - 1).coerceAtLeast(0)
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = localTag(parser.name)
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "row" -> {
                        val rAttr = parser.getAttributeValue(null, "r")?.toIntOrNull()
                        currentRow = (rAttr?.minus(1)) ?: (maxRow + 1)
                        rowNextAutoCol = 0
                    }
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        currentCol = colIndexFromRef(ref)
                        rowNextAutoCol = currentCol + 1
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        buffer.clear()
                    }
                    "v" -> {
                        inValue = true
                        buffer.clear()
                    }
                    "t" -> {
                        inInlineText = true
                        buffer.clear()
                    }
                    "f" -> {
                        inFormula = true
                        buffer.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inValue || inInlineText || inFormula) {
                    buffer.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> when (tag) {
                    "f" -> {
                        inFormula = false
                        val formula = buffer.toString().trim()
                        if (formula.isNotEmpty() && currentRow < 500 && currentCol < 40) {
                            cellMap.getOrPut(currentRow) { mutableMapOf() }[currentCol] = "=$formula"
                            maxRow = maxOf(maxRow, currentRow)
                            maxCol = maxOf(maxCol, currentCol)
                        }
                    }
                    "v" -> {
                        inValue = false
                        val raw = buffer.toString()
                        val existing = cellMap[currentRow]?.get(currentCol)
                        if (existing == null || !existing.startsWith("=")) {
                            val resolved = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                "b" -> if (raw == "1") "نعم" else "لا"
                                else -> raw
                            }
                            if (currentRow < 500 && currentCol < 40) {
                                cellMap.getOrPut(currentRow) { mutableMapOf() }[currentCol] = resolved
                                maxRow = maxOf(maxRow, currentRow)
                                maxCol = maxOf(maxCol, currentCol)
                            }
                        }
                    }
                    "t" -> {
                        inInlineText = false
                        if (cellType == "inlineStr" && currentRow < 500 && currentCol < 40) {
                            cellMap.getOrPut(currentRow) { mutableMapOf() }[currentCol] = buffer.toString()
                            maxRow = maxOf(maxRow, currentRow)
                            maxCol = maxOf(maxCol, currentCol)
                        }
                    }
                }
            }
            event = parser.next()
        }

        if (maxRow < 0 || maxCol < 0) {
            return List(6) { List(4) { "" } }
        }
        val finalRows = (maxRow + 1).coerceIn(1, 500)
        val finalCols = (maxCol + 1).coerceIn(1, 40)
        return List(finalRows) { r ->
            val rMap = cellMap[r]
            List(finalCols) { c -> rMap?.get(c).orEmpty() }
        }
    }

    // --- CSV / TSV ---

    private fun parseCsv(file: File): SheetData {
        val rawText = file.readText(StandardCharsets.UTF_8).removePrefix("\uFEFF")
        val delimiter = if (file.extension.equals("tsv", true) ||
            (rawText.lineSequence().firstOrNull()?.count { it == '\t' } ?: 0) >
            (rawText.lineSequence().firstOrNull()?.count { it == ',' } ?: 0)
        ) '\t' else ','

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < rawText.length && rows.size < 500) {
            val ch = rawText[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < rawText.length && rawText[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(cell.toString())
                    cell.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < rawText.length && rawText[i + 1] == '\n') i++
                    currentRow.add(cell.toString())
                    cell.clear()
                    if (currentRow.any { it.isNotEmpty() }) {
                        rows.add(currentRow.toList())
                    }
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow.toList())
        }
        if (rows.isEmpty()) return SheetData(name = "ورقة 1", rows = List(6) { List(4) { "" } })
        val maxCols = rows.maxOf { it.size }.coerceIn(1, 40)
        val normalized = rows.map { row ->
            List(maxCols) { idx -> row.getOrNull(idx).orEmpty() }
        }
        return SheetData(name = "ورقة 1", rows = normalized)
    }

    // --- PowerPoint (.pptx) ---

    private fun parsePptx(file: File): List<SlideData> {
        val entries = readZipEntries(file)
        val slideKeys = entries.keys
            .filter { it.startsWith("ppt/slides/slide") && it.endsWith(".xml") }
            .sortedBy { naturalNumber(it) }

        if (slideKeys.isEmpty()) {
            return listOf(SlideData(id = UUID.randomUUID().toString(), title = "شريحة 1", body = ""))
        }

        return slideKeys.mapIndexed { idx, slideKey ->
            val slideNum = naturalNumber(slideKey).takeIf { it > 0 } ?: (idx + 1)
            val paragraphs = extractPptxParagraphs(entries.getValue(slideKey))
            val notesKey = "ppt/notesSlides/notesSlide$slideNum.xml"
            val notesParagraphs = entries[notesKey]?.let { extractPptxParagraphs(it) }.orEmpty()
                .filterNot { it.matches(Regex("^\\d+$")) }
            val title = paragraphs.firstOrNull().orEmpty()
            val body = if (paragraphs.size > 1) paragraphs.drop(1).joinToString("\n") else ""
            SlideData(
                id = UUID.randomUUID().toString(),
                title = title,
                body = body,
                speakerNotes = notesParagraphs.joinToString("\n")
            )
        }
    }

    private fun extractPptxParagraphs(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = newParser(bytes)
        var inParagraph = false
        var inText = false
        val para = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            val tag = localTag(parser.name)
            when (event) {
                XmlPullParser.START_TAG -> when (tag) {
                    "p" -> {
                        inParagraph = true
                        para.clear()
                    }
                    "t" -> if (inParagraph) inText = true
                    "br" -> if (inParagraph) para.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) para.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> when (tag) {
                    "t" -> inText = false
                    "p" -> {
                        val cleaned = para.toString().trim()
                        if (cleaned.isNotEmpty()) result.add(cleaned)
                        inParagraph = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    // --- HTML / RTF helpers ---

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), "")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|h[1-6]|tr)>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripRtf(rtf: String): String {
        val sb = StringBuilder()
        var i = 0
        var groupDepth = 0
        while (i < rtf.length) {
            val ch = rtf[i]
            when (ch) {
                '{' -> {
                    groupDepth++
                    i++
                }
                '}' -> {
                    groupDepth = (groupDepth - 1).coerceAtLeast(0)
                    i++
                }
                '\\' -> {
                    i++
                    if (i >= rtf.length) break
                    val next = rtf[i]
                    if (next == '\'' && i + 2 < rtf.length) {
                        val hex = rtf.substring(i + 1, i + 3).toIntOrNull(16)
                        if (hex != null) sb.append(hex.toChar())
                        i += 3
                    } else if (next == '\\' || next == '{' || next == '}') {
                        sb.append(next)
                        i++
                    } else {
                        val start = i
                        while (i < rtf.length && rtf[i].isLetter()) i++
                        val word = rtf.substring(start, i)
                        if (i < rtf.length && (rtf[i] == '-' || rtf[i].isDigit())) {
                            while (i < rtf.length && (rtf[i] == '-' || rtf[i].isDigit())) i++
                        }
                        if (i < rtf.length && rtf[i] == ' ') i++
                        if (word == "par" || word == "line") sb.append('\n')
                        else if (word == "tab") sb.append('\t')
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (groupDepth <= 1) sb.append(ch)
                    i++
                }
            }
        }
        return sb.toString().replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun readStreamExcerpt(stream: InputStream): String {
        return stream.bufferedReader(StandardCharsets.UTF_8).use {
            it.readText().take(900)
        }
    }
}
