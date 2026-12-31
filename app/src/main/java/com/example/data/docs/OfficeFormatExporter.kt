package com.example.data.docs

import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.EditableDocumentContent
import com.example.data.model.SheetData
import com.example.data.model.SlideData
import com.example.data.model.evaluateSimpleFormula
import com.example.data.model.excelColumnLetter
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object OfficeFormatExporter {

    private fun xmlEscape(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                in '\u0000'..'\u0008', '\u000B', '\u000C', in '\u000E'..'\u001F' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun ZipOutputStream.writeEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(StandardCharsets.UTF_8))
        closeEntry()
    }

    // --- Export Word (.docx) ---

    fun exportDocx(title: String, bodyText: String, out: OutputStream) {
        val paragraphs = buildList {
            if (title.isNotBlank()) add("# $title")
            addAll(bodyText.lines())
        }
        val bodyXml = buildString {
            paragraphs.forEach { raw ->
                val line = raw.trimEnd()
                val headingLevel = when {
                    line.startsWith("### ") -> 3
                    line.startsWith("## ") -> 2
                    line.startsWith("# ") -> 1
                    else -> 0
                }
                val clean = when (headingLevel) {
                    3 -> line.removePrefix("### ")
                    2 -> line.removePrefix("## ")
                    1 -> line.removePrefix("# ")
                    else -> line
                }.replace("**", "").replace("*", "")

                append("<w:p><w:pPr><w:bidi/>")
                if (headingLevel > 0) {
                    append("<w:pStyle w:val=\"Heading$headingLevel\"/>")
                }
                append("</w:pPr><w:r><w:rPr><w:rtl/>")
                if (headingLevel > 0) {
                    val sz = when (headingLevel) {
                        1 -> 38
                        2 -> 32
                        else -> 28
                    }
                    append("<w:b/><w:sz w:val=\"$sz\"/><w:szCs w:val=\"$sz\"/>")
                } else {
                    append("<w:sz w:val=\"24\"/><w:szCs w:val=\"24\"/>")
                }
                append("</w:rPr><w:t xml:space=\"preserve\">")
                append(xmlEscape(clean))
                append("</w:t></w:r></w:p>")
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>$bodyXml<w:sectPr><w:bidi/></w:sectPr></w:body>
</w:document>"""

        ZipOutputStream(out.buffered()).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rels)
            zos.writeEntry("word/_rels/document.xml.rels", docRels)
            zos.writeEntry("word/document.xml", documentXml)
        }
    }

    // --- Export Excel (.xlsx) ---

    fun exportXlsx(sheets: List<SheetData>, out: OutputStream) {
        val safeSheets = sheets.ifEmpty { listOf(SheetData()) }

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            safeSheets.indices.forEach { i ->
                append("""<Override PartName="/xl/worksheets/sheet${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            append("""</Types>""")
        }

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            safeSheets.indices.forEach { i ->
                append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
            }
            append("""</Relationships>""")
        }

        val workbookXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("""<sheets>""")
            safeSheets.forEachIndexed { i, sheet ->
                val cleanName = xmlEscape(sheet.name.take(31).ifBlank { "ورقة ${i + 1}" })
                append("""<sheet name="$cleanName" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
            }
            append("""</sheets></workbook>""")
        }

        ZipOutputStream(out.buffered()).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rels)
            zos.writeEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zos.writeEntry("xl/workbook.xml", workbookXml)

            safeSheets.forEachIndexed { sIdx, sheet ->
                val sheetXml = buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                    sheet.rows.forEachIndexed { rIdx, row ->
                        if (row.any { it.isNotEmpty() }) {
                            append("""<row r="${rIdx + 1}">""")
                            row.forEachIndexed { cIdx, rawVal ->
                                if (rawVal.isNotEmpty()) {
                                    val ref = "${excelColumnLetter(cIdx)}${rIdx + 1}"
                                    val numeric = rawVal.toDoubleOrNull()
                                    when {
                                        rawVal.startsWith("=") -> {
                                            val computed = evaluateSimpleFormula(rawVal, sheet)
                                            append("""<c r="$ref"><f>${xmlEscape(rawVal.drop(1))}</f><v>${xmlEscape(computed)}</v></c>""")
                                        }
                                        numeric != null -> {
                                            append("""<c r="$ref"><v>$rawVal</v></c>""")
                                        }
                                        else -> {
                                            append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xmlEscape(rawVal)}</t></is></c>""")
                                        }
                                    }
                                }
                            }
                            append("""</row>""")
                        }
                    }
                    append("""</sheetData></worksheet>""")
                }
                zos.writeEntry("xl/worksheets/sheet${sIdx + 1}.xml", sheetXml)
            }
        }
    }

    // --- Export CSV ---

    fun exportCsv(sheet: SheetData, out: OutputStream) {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for proper Arabic display in Excel
        sheet.rows.forEach { row ->
            val line = row.joinToString(",") { raw ->
                val cell = evaluateSimpleFormula(raw, sheet)
                if (',' in cell || '"' in cell || '\n' in cell) {
                    "\"${cell.replace("\"", "\"\"")}\""
                } else {
                    cell
                }
            }
            sb.append(line).append("\r\n")
        }
        out.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
    }

    // --- Export PowerPoint (.pptx) ---

    fun exportPptx(title: String, slides: List<SlideData>, out: OutputStream) {
        val safeSlides = slides.ifEmpty {
            listOf(SlideData(title = title.ifBlank { "شريحة 1" }, body = ""))
        }

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>""")
            safeSlides.indices.forEach { i ->
                append("""<Override PartName="/ppt/slides/slide${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>""")
            }
            append("""</Types>""")
        }

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""

        val presRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            safeSlides.indices.forEach { i ->
                append("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>""")
            }
            append("""</Relationships>""")
        }

        val presXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">""")
            append("""<p:sldIdLst>""")
            safeSlides.indices.forEach { i ->
                append("""<p:sldId id="${256 + i}" r:id="rId${i + 1}"/>""")
            }
            append("""</p:sldIdLst><p:sldSz cx="9144000" cy="5143500" type="screen16x9"/></p:presentation>""")
        }

        ZipOutputStream(out.buffered()).use { zos ->
            zos.writeEntry("[Content_Types].xml", contentTypes)
            zos.writeEntry("_rels/.rels", rels)
            zos.writeEntry("ppt/_rels/presentation.xml.rels", presRels)
            zos.writeEntry("ppt/presentation.xml", presXml)

            safeSlides.forEachIndexed { idx, slide ->
                val paragraphsXml = buildString {
                    slide.body.lines().forEach { line ->
                        append("""<a:p><a:pPr rtl="1"/><a:r><a:rPr lang="ar-SA" sz="2000"/><a:t>${xmlEscape(line)}</a:t></a:r></a:p>""")
                    }
                }
                val slideXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
  <p:cSld>
    <p:spTree>
      <p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
      <p:grpSpPr/>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="2" name="Title"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="457200" y="365760"/><a:ext cx="8229600" cy="1100000"/></a:xfrm></p:spPr>
        <p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:pPr rtl="1"/><a:r><a:rPr lang="ar-SA" sz="3200" b="1"/><a:t>${xmlEscape(slide.title)}</a:t></a:r></a:p></p:txBody>
      </p:sp>
      <p:sp>
        <p:nvSpPr><p:cNvPr id="3" name="Content"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>
        <p:spPr><a:xfrm><a:off x="457200" y="1580000"/><a:ext cx="8229600" cy="3100000"/></a:xfrm></p:spPr>
        <p:txBody><a:bodyPr/>$paragraphsXml</p:txBody>
      </p:sp>
    </p:spTree>
  </p:cSld>
</p:sld>"""
                zos.writeEntry("ppt/slides/slide${idx + 1}.xml", slideXml)
            }
        }
    }

    // --- Export PDF (with RTL Arabic StaticLayout support) ---

    fun exportToPdf(title: String, content: EditableDocumentContent, studyNotes: String, out: OutputStream) {
        val fullText = buildString {
            when (content) {
                is EditableDocumentContent.TextDocument -> append(content.text)
                is EditableDocumentContent.SpreadsheetDocument -> {
                    content.sheets.forEach { sheet ->
                        append("ورقة: ${sheet.name}\n")
                        append("──────────────────────────\n")
                        sheet.rows.forEach { row ->
                            if (row.any { it.isNotBlank() }) {
                                append(row.joinToString("  |  ") { evaluateSimpleFormula(it, sheet) })
                                append('\n')
                            }
                        }
                        append('\n')
                    }
                }
                is EditableDocumentContent.SlideDeckDocument -> {
                    content.slides.forEachIndexed { idx, slide ->
                        append("شريحة ${idx + 1}: ${slide.title}\n")
                        if (slide.body.isNotBlank()) append(slide.body).append('\n')
                        if (slide.speakerNotes.isNotBlank()) append("ملاحظات: ${slide.speakerNotes}\n")
                        append("\n──────────────────────────\n\n")
                    }
                }
                is EditableDocumentContent.PdfDocumentState -> {
                    if (content.extractedText.isNotBlank()) append(content.extractedText)
                }
            }
            if (studyNotes.isNotBlank()) {
                if (isNotEmpty()) append("\n\n")
                append("ملاحظات الطالب:\n")
                append(studyNotes)
            }
        }.ifBlank { "مستند فارغ" }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 44
        val contentWidth = pageWidth - (margin * 2)

        val titlePaint = TextPaint().apply {
            color = Color.parseColor("#0F3D3E")
            textSize = 20f
            isAntiAlias = true
            isFakeBoldText = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.parseColor("#1C2424")
            textSize = 12.5f
            isAntiAlias = true
        }

        val pdf = PdfDocument()
        val lines = fullText.lines()
        var lineIndex = 0
        var pageNumber = 1

        while (lineIndex < lines.size || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = margin.toFloat()

            if (pageNumber == 1 && title.isNotBlank()) {
                val titleLayout = StaticLayout.Builder.obtain(
                    title, 0, title.length, titlePaint, contentWidth
                ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                canvas.save()
                canvas.translate(margin.toFloat(), y)
                titleLayout.draw(canvas)
                canvas.restore()
                y += titleLayout.height + 14f
            }

            while (lineIndex < lines.size) {
                val currentLine = lines[lineIndex].ifEmpty { " " }
                val layout = StaticLayout.Builder.obtain(
                    currentLine, 0, currentLine.length, bodyPaint, contentWidth
                ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(4f, 1.18f)
                    .build()
                if (y + layout.height > pageHeight - margin && lineIndex > 0) {
                    break
                }
                canvas.save()
                canvas.translate(margin.toFloat(), y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 4f
                lineIndex++
            }

            pdf.finishPage(page)
            pageNumber++
            if (lineIndex >= lines.size) break
        }

        pdf.writeTo(out)
        pdf.close()
    }
}
