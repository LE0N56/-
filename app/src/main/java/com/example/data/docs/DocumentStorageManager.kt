package com.example.data.docs

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.DocFormat
import com.example.data.model.EditableDocumentContent
import com.example.data.model.SheetData
import com.example.data.model.SlideData
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID

data class ImportedDocBundle(
    val storageKey: String,
    val title: String,
    val fileName: String,
    val format: DocFormat,
    val fileSizeBytes: Long,
    val unitCount: Long,
    val previewExcerpt: String,
    val content: EditableDocumentContent
)

class DocumentStorageManager(private val context: Context) {
    private val docsDir: File
        get() = File(context.applicationContext.filesDir, "study_docs").apply { mkdirs() }

    fun getRawFile(storageKey: String, format: DocFormat): File =
        File(docsDir, "$storageKey.${format.extension}")

    private fun getStructuredJsonFile(storageKey: String): File =
        File(docsDir, "$storageKey.edit.json")

    fun queryFileNameAndSize(uri: Uri): Pair<String, Long> {
        var name = "document"
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    fun importFromUri(uri: Uri): Result<ImportedDocBundle> = runCatching {
        val (fileName, _) = queryFileNameAndSize(uri)
        val mime = context.contentResolver.getType(uri)
        val format = DocFormat.detectFromNameAndMime(fileName, mime)
            ?: throw IllegalArgumentException("LEGACY_OFFICE_UNSUPPORTED")

        val storageKey = "doc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val rawFile = getRawFile(storageKey, format)

        context.contentResolver.openInputStream(uri)?.use { input ->
            rawFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("تعذر فتح الملف المحدد")

        val content = OfficeFormatParser.parseFile(rawFile, format)
        saveStructuredContent(storageKey, content)

        val unitCount = when (content) {
            is EditableDocumentContent.PdfDocumentState -> content.pageCount.toLong()
            is EditableDocumentContent.SpreadsheetDocument -> content.sheets.size.toLong()
            is EditableDocumentContent.SlideDeckDocument -> content.slides.size.toLong()
            is EditableDocumentContent.TextDocument -> content.text.lines().size.toLong().coerceAtLeast(1L)
        }
        val excerpt = buildExcerpt(content)
        val cleanTitle = fileName.substringBeforeLast('.').ifBlank { fileName }.take(200)

        ImportedDocBundle(
            storageKey = storageKey,
            title = cleanTitle,
            fileName = fileName.take(255),
            format = format,
            fileSizeBytes = rawFile.length(),
            unitCount = unitCount,
            previewExcerpt = excerpt,
            content = content
        )
    }

    fun createBlankDocument(format: DocFormat, title: String): ImportedDocBundle {
        val storageKey = "doc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val cleanTitle = title.ifBlank {
            when (format) {
                DocFormat.XLSX, DocFormat.CSV -> "جدول دراسي جديد"
                DocFormat.PPTX -> "عرض دراسي جديد"
                else -> "مستند دراسي جديد"
            }
        }.take(200)

        val content = when (format) {
            DocFormat.XLSX, DocFormat.CSV -> EditableDocumentContent.SpreadsheetDocument(
                listOf(
                    SheetData(
                        name = "ورقة 1",
                        rows = listOf(
                            listOf("الموضوع", "الملاحظات", "الدرجة", "الحالة"),
                            listOf("", "", "", ""),
                            listOf("", "", "", ""),
                            listOf("", "", "", ""),
                            listOf("", "", "", ""),
                            listOf("المجموع", "", "=SUM(C2:C5)", "")
                        )
                    )
                )
            )
            DocFormat.PPTX -> EditableDocumentContent.SlideDeckDocument(
                listOf(
                    SlideData(
                        id = UUID.randomUUID().toString(),
                        title = cleanTitle,
                        body = "أضف نقاط الشريحة الأولى هنا",
                        speakerNotes = ""
                    ),
                    SlideData(
                        id = UUID.randomUUID().toString(),
                        title = "المحاور الرئيسية",
                        body = "- المحور الأول\n- المحور الثاني\n- المحور الثالث",
                        speakerNotes = ""
                    )
                )
            )
            else -> EditableDocumentContent.TextDocument("# $cleanTitle\n\n")
        }

        saveStructuredContent(storageKey, content)
        val unitCount = when (content) {
            is EditableDocumentContent.SpreadsheetDocument -> content.sheets.size.toLong()
            is EditableDocumentContent.SlideDeckDocument -> content.slides.size.toLong()
            is EditableDocumentContent.TextDocument -> 1L
            is EditableDocumentContent.PdfDocumentState -> content.pageCount.toLong()
        }

        return ImportedDocBundle(
            storageKey = storageKey,
            title = cleanTitle,
            fileName = "$cleanTitle.${format.extension}",
            format = format,
            fileSizeBytes = getStructuredJsonFile(storageKey).length(),
            unitCount = unitCount,
            previewExcerpt = buildExcerpt(content),
            content = content
        )
    }

    fun loadStructuredContent(storageKey: String, format: DocFormat): EditableDocumentContent {
        val jsonFile = getStructuredJsonFile(storageKey)
        if (jsonFile.exists()) {
            runCatching {
                val json = JSONObject(jsonFile.readText(StandardCharsets.UTF_8))
                return when (json.optString("type")) {
                    "text" -> EditableDocumentContent.TextDocument(json.optString("text"))
                    "spreadsheet" -> {
                        val sheetsArr = json.optJSONArray("sheets") ?: JSONArray()
                        val sheets = (0 until sheetsArr.length()).map { si ->
                            val sObj = sheetsArr.getJSONObject(si)
                            val rowsArr = sObj.optJSONArray("rows") ?: JSONArray()
                            val rows = (0 until rowsArr.length()).map { ri ->
                                val rArr = rowsArr.getJSONArray(ri)
                                (0 until rArr.length()).map { ci -> rArr.optString(ci) }
                            }
                            SheetData(
                                name = sObj.optString("name", "ورقة ${si + 1}"),
                                rows = if (rows.isEmpty()) List(6) { List(4) { "" } } else rows
                            )
                        }
                        EditableDocumentContent.SpreadsheetDocument(
                            sheets.ifEmpty { listOf(SheetData()) }
                        )
                    }
                    "slides" -> {
                        val arr = json.optJSONArray("slides") ?: JSONArray()
                        val slides = (0 until arr.length()).map { idx ->
                            val obj = arr.getJSONObject(idx)
                            SlideData(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                title = obj.optString("title"),
                                body = obj.optString("body"),
                                speakerNotes = obj.optString("speakerNotes")
                            )
                        }
                        EditableDocumentContent.SlideDeckDocument(
                            slides.ifEmpty { listOf(SlideData(id = UUID.randomUUID().toString())) }
                        )
                    }
                    "pdf" -> {
                        val raw = getRawFile(storageKey, DocFormat.PDF)
                        val count = if (raw.exists()) OfficeFormatParser.countPdfPages(raw)
                        else json.optInt("pageCount", 0)
                        EditableDocumentContent.PdfDocumentState(
                            pageCount = count,
                            extractedText = json.optString("extractedText")
                        )
                    }
                    else -> EditableDocumentContent.TextDocument("")
                }
            }
        }

        // Fallback to raw file if present
        val rawFile = getRawFile(storageKey, format)
        if (rawFile.exists()) {
            return OfficeFormatParser.parseFile(rawFile, format)
        }
        return when (format) {
            DocFormat.PDF -> EditableDocumentContent.PdfDocumentState(0, "")
            DocFormat.XLSX, DocFormat.CSV -> EditableDocumentContent.SpreadsheetDocument(listOf(SheetData()))
            DocFormat.PPTX -> EditableDocumentContent.SlideDeckDocument(
                listOf(SlideData(id = UUID.randomUUID().toString(), title = "شريحة 1"))
            )
            else -> EditableDocumentContent.TextDocument("")
        }
    }

    fun saveStructuredContent(storageKey: String, content: EditableDocumentContent): Long {
        val json = JSONObject()
        when (content) {
            is EditableDocumentContent.TextDocument -> {
                json.put("type", "text")
                json.put("text", content.text)
            }
            is EditableDocumentContent.SpreadsheetDocument -> {
                json.put("type", "spreadsheet")
                val sheetsArr = JSONArray()
                content.sheets.forEach { sheet ->
                    val sObj = JSONObject()
                    sObj.put("name", sheet.name)
                    val rowsArr = JSONArray()
                    sheet.rows.forEach { row ->
                        val rArr = JSONArray()
                        row.forEach { rArr.put(it) }
                        rowsArr.put(rArr)
                    }
                    sObj.put("rows", rowsArr)
                    sheetsArr.put(sObj)
                }
                json.put("sheets", sheetsArr)
            }
            is EditableDocumentContent.SlideDeckDocument -> {
                json.put("type", "slides")
                val arr = JSONArray()
                content.slides.forEach { slide ->
                    arr.put(
                        JSONObject()
                            .put("id", slide.id)
                            .put("title", slide.title)
                            .put("body", slide.body)
                            .put("speakerNotes", slide.speakerNotes)
                    )
                }
                json.put("slides", arr)
            }
            is EditableDocumentContent.PdfDocumentState -> {
                json.put("type", "pdf")
                json.put("pageCount", content.pageCount)
                json.put("extractedText", content.extractedText)
            }
        }
        val file = getStructuredJsonFile(storageKey)
        file.writeText(json.toString(), StandardCharsets.UTF_8)
        return file.length()
    }

    fun deleteDocumentFiles(storageKey: String, format: DocFormat) {
        getRawFile(storageKey, format).delete()
        getStructuredJsonFile(storageKey).delete()
    }

    fun exportToUri(
        uri: Uri,
        targetFormat: DocFormat,
        title: String,
        content: EditableDocumentContent,
        studyNotes: String
    ): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            when (targetFormat) {
                DocFormat.PDF -> OfficeFormatExporter.exportToPdf(title, content, studyNotes, out)
                DocFormat.DOCX -> {
                    val text = when (content) {
                        is EditableDocumentContent.TextDocument -> content.text
                        is EditableDocumentContent.PdfDocumentState -> listOf(content.extractedText, studyNotes)
                            .filter { it.isNotBlank() }.joinToString("\n\n")
                        is EditableDocumentContent.SlideDeckDocument -> content.slides.joinToString("\n\n") {
                            "# ${it.title}\n${it.body}"
                        }
                        is EditableDocumentContent.SpreadsheetDocument -> content.sheets.joinToString("\n\n") { s ->
                            "# ${s.name}\n" + s.rows.joinToString("\n") { r -> r.joinToString(" | ") }
                        }
                    }
                    OfficeFormatExporter.exportDocx(title, text, out)
                }
                DocFormat.XLSX -> {
                    val sheets = (content as? EditableDocumentContent.SpreadsheetDocument)?.sheets
                        ?: listOf(SheetData())
                    OfficeFormatExporter.exportXlsx(sheets, out)
                }
                DocFormat.CSV -> {
                    val sheet = (content as? EditableDocumentContent.SpreadsheetDocument)?.sheets?.firstOrNull()
                        ?: SheetData()
                    OfficeFormatExporter.exportCsv(sheet, out)
                }
                DocFormat.PPTX -> {
                    val slides = (content as? EditableDocumentContent.SlideDeckDocument)?.slides
                        ?: listOf(SlideData(title = title, body = ""))
                    OfficeFormatExporter.exportPptx(title, slides, out)
                }
                else -> {
                    val text = when (content) {
                        is EditableDocumentContent.TextDocument -> content.text
                        is EditableDocumentContent.PdfDocumentState -> listOf(content.extractedText, studyNotes)
                            .filter { it.isNotBlank() }.joinToString("\n\n")
                        is EditableDocumentContent.SlideDeckDocument -> content.slides.joinToString("\n\n") {
                            "## ${it.title}\n${it.body}"
                        }
                        is EditableDocumentContent.SpreadsheetDocument -> content.sheets.joinToString("\n\n") { s ->
                            "## ${s.name}\n" + s.rows.joinToString("\n") { r -> r.joinToString("\t") }
                        }
                    }
                    out.write(text.toByteArray(StandardCharsets.UTF_8))
                }
            }
        } ?: throw IllegalStateException("تعذر الكتابة إلى الملف المحدد")
    }

    fun buildExcerpt(content: EditableDocumentContent): String = when (content) {
        is EditableDocumentContent.TextDocument -> content.text
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(900)
        is EditableDocumentContent.SpreadsheetDocument -> {
            val first = content.sheets.firstOrNull()
            first?.rows?.take(4)?.joinToString(" • ") { row ->
                row.filter { it.isNotBlank() }.joinToString(" | ")
            }?.take(900).orEmpty()
        }
        is EditableDocumentContent.SlideDeckDocument -> content.slides.take(3)
            .joinToString(" • ") { it.title.ifBlank { it.body.take(80) } }
            .take(900)
        is EditableDocumentContent.PdfDocumentState -> content.extractedText
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(900)
            .ifBlank { "مستند PDF • ${content.pageCount} صفحة" }
    }
}
