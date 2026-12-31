package com.example.data.docs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasNotebook
import com.example.data.model.CanvasPage
import com.example.data.model.CanvasPoint
import com.example.data.model.CanvasStroke
import com.example.data.model.CanvasTextBox
import com.example.data.model.PaperTemplate
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Local-first storage for Goodnotes-style canvas notebooks in app-private storage.
 * Auto-saves full stroke/text/image/PDF-annotation state as JSON without requiring permissions.
 */
class CanvasStorageManager(private val context: Context) {

    private val rootDir: File
        get() = File(context.applicationContext.filesDir, "canvas_notebooks").apply { mkdirs() }

    private val mediaDir: File
        get() = File(rootDir, "media").apply { mkdirs() }

    private val pdfDir: File
        get() = File(rootDir, "pdfs").apply { mkdirs() }

    private fun notebookFile(id: String): File = File(rootDir, "$id.json")

    fun getPdfFile(fileName: String): File = File(pdfDir, fileName)

    fun getImageFile(fileName: String): File = File(mediaDir, fileName)

    fun loadImageBitmap(fileName: String, maxSide: Int = 1024): Bitmap? {
        val file = getImageFile(fileName)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    fun copyPhotoFromUri(uri: Uri): Result<Pair<String, Float>> = runCatching {
        val fileName = "img_${UUID.randomUUID().toString().replace("-", "").take(16)}.jpg"
        val dest = getImageFile(fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("تعذر قراءة الصورة المحددة")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(dest.absolutePath, bounds)
        val aspect = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            (bounds.outHeight.toFloat() / bounds.outWidth.toFloat()).coerceIn(0.25f, 4f)
        } else 1f
        fileName to aspect
    }

    fun copyPdfFromUri(uri: Uri): Result<Triple<String, String, Int>> = runCatching {
        var displayName = "ملف PDF"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
            }
        }
        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }.take(120)
        val fileName = "pdf_${UUID.randomUUID().toString().replace("-", "").take(16)}.pdf"
        val dest = getPdfFile(fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("تعذر فتح ملف PDF المحدد")
        val count = OfficeFormatParser.countPdfPages(dest).coerceAtLeast(1)
        Triple(cleanTitle, fileName, count)
    }

    fun copyExistingRawPdf(source: File, title: String): Result<Triple<String, String, Int>> = runCatching {
        val fileName = "pdf_${UUID.randomUUID().toString().replace("-", "").take(16)}.pdf"
        val dest = getPdfFile(fileName)
        source.copyTo(dest, overwrite = true)
        val count = OfficeFormatParser.countPdfPages(dest).coerceAtLeast(1)
        Triple(title.ifBlank { "ملف PDF" }.take(120), fileName, count)
    }

    fun renderPdfPage(pdfFileName: String, pageIndex: Int, maxWidth: Int = 1440): Bitmap? {
        val file = getPdfFile(pdfFileName)
        if (!file.exists()) return null
        return OfficeFormatParser.renderPdfPage(file, pageIndex, maxWidth = maxWidth)
    }

    fun listNotebooks(): List<CanvasNotebook> {
        val files = rootDir.listFiles { f -> f.isFile && f.extension == "json" } ?: return emptyList()
        return files.mapNotNull { file ->
            runCatching { decodeNotebook(file.readText(StandardCharsets.UTF_8)) }.getOrNull()
        }.sortedByDescending { it.updatedAtMillis }
    }

    fun saveNotebook(notebook: CanvasNotebook) {
        val updated = notebook.copy(updatedAtMillis = System.currentTimeMillis())
        val json = encodeNotebook(updated)
        val tmp = File(rootDir, "${updated.id}.json.tmp")
        tmp.writeText(json.toString(), StandardCharsets.UTF_8)
        tmp.renameTo(notebookFile(updated.id))
    }

    fun deleteNotebook(notebook: CanvasNotebook) {
        notebookFile(notebook.id).delete()
        notebook.pdfFileName?.let { pdf -> getPdfFile(pdf).delete() }
        notebook.pages.forEach { page ->
            page.images.forEach { img -> getImageFile(img.fileName).delete() }
        }
    }

    fun createBlankNotebook(
        title: String,
        coverColorKey: String,
        template: PaperTemplate,
        folderName: String = ""
    ): CanvasNotebook {
        val nb = CanvasNotebook(
            title = title.trim().ifBlank { "دفتر دراسة جديد" }.take(120),
            coverColorKey = coverColorKey,
            defaultTemplate = template,
            folderName = folderName.trim().take(60),
            pages = listOf(CanvasPage(template = template))
        )
        saveNotebook(nb)
        return nb
    }

    fun createFromPdf(
        title: String,
        pdfFileName: String,
        pageCount: Int,
        coverColorKey: String = "rose",
        folderName: String = ""
    ): CanvasNotebook {
        val pages = (0 until pageCount.coerceIn(1, 200)).map { idx ->
            CanvasPage(template = PaperTemplate.BLANK, pdfPageIndex = idx)
        }
        val nb = CanvasNotebook(
            title = title.trim().ifBlank { "تعليقات PDF" }.take(120),
            coverColorKey = coverColorKey,
            defaultTemplate = PaperTemplate.BLANK,
            folderName = folderName.trim().take(60),
            pdfFileName = pdfFileName,
            pages = pages
        )
        saveNotebook(nb)
        return nb
    }

    // --- Export Rendering (PNG & PDF) ---

    fun renderPageToBitmap(
        notebook: CanvasNotebook,
        page: CanvasPage,
        widthPx: Int = 1240,
        heightPx: Int = 1754
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPageOntoAndroidCanvas(canvas, notebook, page, widthPx.toFloat(), heightPx.toFloat())
        return bitmap
    }

    fun exportPagePng(
        uri: Uri,
        notebook: CanvasNotebook,
        page: CanvasPage
    ): Result<Unit> = runCatching {
        val bmp = renderPageToBitmap(notebook, page, 1240, 1754)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: throw IllegalStateException("تعذر حفظ صورة PNG")
        } finally {
            bmp.recycle()
        }
    }

    fun exportNotebookPdf(
        uri: Uri,
        notebook: CanvasNotebook
    ): Result<Unit> = runCatching {
        val pdf = PdfDocument()
        val pageW = 595
        val pageH = 842
        try {
            notebook.pages.forEachIndexed { idx, page ->
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val pdfPage = pdf.startPage(info)
                drawPageOntoAndroidCanvas(
                    pdfPage.canvas,
                    notebook,
                    page,
                    pageW.toFloat(),
                    pageH.toFloat()
                )
                pdf.finishPage(pdfPage)
            }
            context.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
                pdf.writeTo(out)
            } ?: throw IllegalStateException("تعذر حفظ ملف PDF")
        } finally {
            pdf.close()
        }
    }

    private fun drawPageOntoAndroidCanvas(
        canvas: Canvas,
        notebook: CanvasNotebook,
        page: CanvasPage,
        w: Float,
        h: Float
    ) {
        canvas.drawColor(Color.WHITE)

        // 1. PDF Background slide if present
        val pdfName = notebook.pdfFileName
        val pdfIdx = page.pdfPageIndex
        if (pdfName != null && pdfIdx != null) {
            val bg = renderPdfPage(pdfName, pdfIdx, maxWidth = w.toInt().coerceAtLeast(800))
            if (bg != null) {
                val scale = minOf(w / bg.width.toFloat(), h / bg.height.toFloat())
                val drawW = bg.width * scale
                val drawH = bg.height * scale
                val left = (w - drawW) / 2f
                val top = (h - drawH) / 2f
                canvas.drawBitmap(bg, null, RectF(left, top, left + drawW, top + drawH), null)
                bg.recycle()
            }
        } else {
            drawTemplateOnAndroidCanvas(canvas, page.template, w, h)
        }

        // 2. Inserted Images
        page.images.forEach { item ->
            val bmp = loadImageBitmap(item.fileName, maxSide = 1200) ?: return@forEach
            val left = item.xRatio * w
            val top = item.yRatio * h
            val drawW = item.widthRatio * w
            val drawH = drawW * item.aspectRatio
            canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), null)
            bmp.recycle()
        }

        // 3. Highlighter Layer (below pen ink)
        page.strokes.filter { it.isHighlighter }.forEach { stroke ->
            drawStrokeOnAndroidCanvas(canvas, stroke, w, h, alpha = 95)
        }

        // 4. Pen Ink Layer
        page.strokes.filter { !it.isHighlighter }.forEach { stroke ->
            drawStrokeOnAndroidCanvas(canvas, stroke, w, h, alpha = 255)
        }

        // 5. Text Boxes
        page.textBoxes.forEach { box ->
            if (box.text.isBlank()) return@forEach
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = box.colorArgb.toInt()
                textSize = (box.fontSizeSp / 380f) * w
            }
            val boxW = (box.widthRatio * w).toInt().coerceAtLeast(80)
            val layout = StaticLayout.Builder.obtain(box.text, 0, box.text.length, tp, boxW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.15f)
                .build()
            canvas.save()
            canvas.translate(box.xRatio * w, box.yRatio * h)
            layout.draw(canvas)
            canvas.restore()
        }
    }

    private fun drawTemplateOnAndroidCanvas(
        canvas: Canvas,
        template: PaperTemplate,
        w: Float,
        h: Float
    ) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(212, 222, 226)
            strokeWidth = (w * 0.0014f).coerceAtLeast(1f)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 130, 125)
            strokeWidth = (w * 0.0022f).coerceAtLeast(1.5f)
        }
        val step = (w / 18f).coerceAtLeast(24f)

        when (template) {
            PaperTemplate.BLANK -> Unit
            PaperTemplate.RULED -> {
                var y = step * 1.8f
                while (y < h - step * 0.6f) {
                    canvas.drawLine(0f, y, w, y, linePaint)
                    y += step
                }
            }
            PaperTemplate.GRID -> {
                var x = step
                while (x < w) {
                    canvas.drawLine(x, 0f, x, h, linePaint)
                    x += step
                }
                var y = step
                while (y < h) {
                    canvas.drawLine(0f, y, w, y, linePaint)
                    y += step
                }
            }
            PaperTemplate.DOTTED -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(176, 190, 196)
                }
                val r = (w * 0.0028f).coerceAtLeast(1.6f)
                var y = step
                while (y < h - step * 0.4f) {
                    var x = step
                    while (x < w - step * 0.4f) {
                        canvas.drawCircle(x, y, r, dotPaint)
                        x += step
                    }
                    y += step
                }
            }
            PaperTemplate.CORNELL -> {
                val headerY = h * 0.10f
                val summaryY = h * 0.82f
                val cueX = w * 0.28f
                var y = headerY + step
                while (y < summaryY) {
                    canvas.drawLine(0f, y, w, y, linePaint)
                    y += step
                }
                canvas.drawLine(0f, headerY, w, headerY, accentPaint)
                canvas.drawLine(0f, summaryY, w, summaryY, accentPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, accentPaint)
            }
        }
    }

    private fun drawStrokeOnAndroidCanvas(
        canvas: Canvas,
        stroke: CanvasStroke,
        w: Float,
        h: Float,
        alpha: Int
    ) {
        if (stroke.points.isEmpty()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb.toInt()
            this.alpha = alpha
            style = Paint.Style.STROKE
            strokeWidth = (stroke.widthRatio * w).coerceAtLeast(2f)
            strokeCap = if (stroke.isHighlighter) Paint.Cap.SQUARE else Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (stroke.points.size == 1) {
            val p = stroke.points.first()
            paint.style = Paint.Style.FILL
            canvas.drawCircle(p.x * w, p.y * h, paint.strokeWidth / 2f, paint)
            return
        }
        val path = Path()
        val first = stroke.points.first()
        path.moveTo(first.x * w, first.y * h)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val curr = stroke.points[i]
            val midX = ((prev.x + curr.x) / 2f) * w
            val midY = ((prev.y + curr.y) / 2f) * h
            path.quadTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = stroke.points.last()
        path.lineTo(last.x * w, last.y * h)
        canvas.drawPath(path, paint)
    }

    // --- JSON Serialization ---

    private fun encodeNotebook(nb: CanvasNotebook): JSONObject {
        val pagesArr = JSONArray()
        nb.pages.forEach { page ->
            val strokesArr = JSONArray()
            page.strokes.forEach { st ->
                val ptsArr = JSONArray()
                st.points.forEach { pt ->
                    ptsArr.put(JSONArray().put(pt.x.toDouble()).put(pt.y.toDouble()))
                }
                strokesArr.put(
                    JSONObject()
                        .put("id", st.id)
                        .put("color", st.colorArgb)
                        .put("width", st.widthRatio.toDouble())
                        .put("highlighter", st.isHighlighter)
                        .put("points", ptsArr)
                )
            }
            val textArr = JSONArray()
            page.textBoxes.forEach { tb ->
                textArr.put(
                    JSONObject()
                        .put("id", tb.id)
                        .put("text", tb.text)
                        .put("x", tb.xRatio.toDouble())
                        .put("y", tb.yRatio.toDouble())
                        .put("w", tb.widthRatio.toDouble())
                        .put("color", tb.colorArgb)
                        .put("size", tb.fontSizeSp.toDouble())
                )
            }
            val imgArr = JSONArray()
            page.images.forEach { im ->
                imgArr.put(
                    JSONObject()
                        .put("id", im.id)
                        .put("fileName", im.fileName)
                        .put("x", im.xRatio.toDouble())
                        .put("y", im.yRatio.toDouble())
                        .put("w", im.widthRatio.toDouble())
                        .put("aspect", im.aspectRatio.toDouble())
                )
            }
            pagesArr.put(
                JSONObject()
                    .put("id", page.id)
                    .put("template", page.template.key)
                    .put("pdfPageIndex", page.pdfPageIndex ?: JSONObject.NULL)
                    .put("strokes", strokesArr)
                    .put("textBoxes", textArr)
                    .put("images", imgArr)
            )
        }
        return JSONObject()
            .put("id", nb.id)
            .put("title", nb.title)
            .put("coverColorKey", nb.coverColorKey)
            .put("defaultTemplate", nb.defaultTemplate.key)
            .put("folderName", nb.folderName)
            .put("pdfFileName", nb.pdfFileName ?: JSONObject.NULL)
            .put("updatedAtMillis", nb.updatedAtMillis)
            .put("pages", pagesArr)
    }

    private fun decodeNotebook(raw: String): CanvasNotebook {
        val json = JSONObject(raw)
        val pagesArr = json.optJSONArray("pages") ?: JSONArray()
        val pages = (0 until pagesArr.length()).map { pi ->
            val pObj = pagesArr.getJSONObject(pi)
            val sArr = pObj.optJSONArray("strokes") ?: JSONArray()
            val strokes = (0 until sArr.length()).map { si ->
                val so = sArr.getJSONObject(si)
                val ptsArr = so.optJSONArray("points") ?: JSONArray()
                val pts = (0 until ptsArr.length()).map { pti ->
                    val pa = ptsArr.getJSONArray(pti)
                    CanvasPoint(pa.optDouble(0).toFloat(), pa.optDouble(1).toFloat())
                }
                CanvasStroke(
                    id = so.optString("id", UUID.randomUUID().toString()),
                    points = pts,
                    colorArgb = so.optLong("color", 0xFF1C2424L),
                    widthRatio = so.optDouble("width", 0.005).toFloat(),
                    isHighlighter = so.optBoolean("highlighter", false)
                )
            }
            val tArr = pObj.optJSONArray("textBoxes") ?: JSONArray()
            val textBoxes = (0 until tArr.length()).map { ti ->
                val to = tArr.getJSONObject(ti)
                CanvasTextBox(
                    id = to.optString("id", UUID.randomUUID().toString()),
                    text = to.optString("text"),
                    xRatio = to.optDouble("x", 0.1).toFloat(),
                    yRatio = to.optDouble("y", 0.15).toFloat(),
                    widthRatio = to.optDouble("w", 0.45).toFloat(),
                    colorArgb = to.optLong("color", 0xFF1C2424L),
                    fontSizeSp = to.optDouble("size", 16.0).toFloat()
                )
            }
            val iArr = pObj.optJSONArray("images") ?: JSONArray()
            val images = (0 until iArr.length()).map { ii ->
                val io = iArr.getJSONObject(ii)
                CanvasImageItem(
                    id = io.optString("id", UUID.randomUUID().toString()),
                    fileName = io.optString("fileName"),
                    xRatio = io.optDouble("x", 0.15).toFloat(),
                    yRatio = io.optDouble("y", 0.2).toFloat(),
                    widthRatio = io.optDouble("w", 0.4).toFloat(),
                    aspectRatio = io.optDouble("aspect", 1.0).toFloat()
                )
            }
            CanvasPage(
                id = pObj.optString("id", UUID.randomUUID().toString()),
                template = PaperTemplate.fromKey(pObj.optString("template", "ruled")),
                pdfPageIndex = if (pObj.isNull("pdfPageIndex")) null else pObj.optInt("pdfPageIndex"),
                strokes = strokes,
                textBoxes = textBoxes,
                images = images
            )
        }
        return CanvasNotebook(
            id = json.optString("id", UUID.randomUUID().toString()),
            title = json.optString("title", "دفتر دراسة"),
            coverColorKey = json.optString("coverColorKey", "teal"),
            defaultTemplate = PaperTemplate.fromKey(json.optString("defaultTemplate", "ruled")),
            folderName = json.optString("folderName", ""),
            pdfFileName = if (json.isNull("pdfFileName")) null else json.optString("pdfFileName"),
            updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
            pages = pages.ifEmpty { listOf(CanvasPage()) }
        )
    }
}
