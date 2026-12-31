package com.example.ui.screens.canvas

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CANVAS_HIGHLIGHTER_COLORS
import com.example.data.model.CANVAS_PEN_COLORS
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasNotebook
import com.example.data.model.CanvasPage
import com.example.data.model.CanvasPoint
import com.example.data.model.CanvasStroke
import com.example.data.model.CanvasTextBox
import com.example.data.model.CanvasTool
import com.example.data.model.PaperTemplate
import com.example.ui.theme.MidadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun CanvasNotebookScreen(
    initialNotebook: CanvasNotebook,
    renderPdfPage: suspend (String, Int) -> Bitmap?,
    copyPhotoFromUri: suspend (Uri) -> Result<Pair<String, Float>>,
    loadImageBitmap: suspend (String) -> Bitmap?,
    onSaveNotebook: (CanvasNotebook) -> Unit,
    onExportPng: (Uri, CanvasNotebook, CanvasPage) -> Unit,
    onExportPdf: (Uri, CanvasNotebook) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ext = MidadTheme.extendedColors
    val density = LocalDensity.current

    var notebook by remember(initialNotebook.id) { mutableStateOf(initialNotebook) }
    var pageIndex by remember(initialNotebook.id) { mutableIntStateOf(0) }
    if (pageIndex >= notebook.pages.size) pageIndex = notebook.pages.lastIndex.coerceAtLeast(0)
    val currentPage = notebook.pages[pageIndex]

    var activeTool by remember { mutableStateOf(CanvasTool.PEN) }
    var showStyleBar by remember { mutableStateOf(false) }
    var penColorArgb by remember { mutableStateOf(CANVAS_PEN_COLORS.first()) }
    var highlighterColorArgb by remember { mutableStateOf(CANVAS_HIGHLIGHTER_COLORS.first()) }
    var penWidthRatio by remember { mutableFloatStateOf(0.006f) }
    var highlighterWidthRatio by remember { mutableFloatStateOf(0.036f) }

    // Per-page undo / redo stacks
    val undoStacks = remember(initialNotebook.id) { mutableStateMapOf<String, List<CanvasPage>>() }
    val redoStacks = remember(initialNotebook.id) { mutableStateMapOf<String, List<CanvasPage>>() }
    val canUndo = undoStacks[currentPage.id]?.isNotEmpty() == true
    val canRedo = redoStacks[currentPage.id]?.isNotEmpty() == true

    // Live drawing & selection state
    val activeStrokePoints = remember { mutableStateListOf<CanvasPoint>() }
    val lassoPolygon = remember { mutableStateListOf<CanvasPoint>() }
    var selectedStrokeIds by remember(currentPage.id) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTextBox by remember(currentPage.id) { mutableStateOf<CanvasTextBox?>(null) }
    var selectedImageId by remember(currentPage.id) { mutableStateOf<String?>(null) }
    var editingTextBox by remember { mutableStateOf<CanvasTextBox?>(null) }

    // Zoom & pan
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Menus & dialogs
    var showTemplateMenu by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf(false) }
    var saveLabel by remember { mutableStateOf("تم الحفظ تلقائياً") }

    // Background PDF bitmap & inserted image cache
    var pdfBitmap by remember(notebook.pdfFileName, currentPage.pdfPageIndex) { mutableStateOf<Bitmap?>(null) }
    var isLoadingPdf by remember(notebook.pdfFileName, currentPage.pdfPageIndex) { mutableStateOf(false) }
    val imageCache = remember(initialNotebook.id) { mutableStateMapOf<String, Bitmap>() }

    LaunchedEffect(notebook.pdfFileName, currentPage.pdfPageIndex) {
        val pdfName = notebook.pdfFileName
        val idx = currentPage.pdfPageIndex
        if (pdfName != null && idx != null) {
            isLoadingPdf = true
            pdfBitmap = renderPdfPage(pdfName, idx)
            isLoadingPdf = false
        } else {
            pdfBitmap = null
        }
    }

    LaunchedEffect(currentPage.images) {
        currentPage.images.forEach { item ->
            if (!imageCache.containsKey(item.fileName)) {
                loadImageBitmap(item.fileName)?.let { bmp -> imageCache[item.fileName] = bmp }
            }
        }
    }

    // Auto-save debounce
    LaunchedEffect(notebook, pendingSave) {
        if (!pendingSave) return@LaunchedEffect
        saveLabel = "جارٍ الحفظ…"
        delay(450L)
        onSaveNotebook(notebook)
        pendingSave = false
        saveLabel = "تم الحفظ تلقائياً"
    }

    fun commitPageUpdate(nextPage: CanvasPage, pushUndo: Boolean = true) {
        if (pushUndo) {
            val prevStack = undoStacks[currentPage.id].orEmpty()
            undoStacks[currentPage.id] = (prevStack + currentPage).takeLast(30)
            redoStacks[currentPage.id] = emptyList()
        }
        val nextPages = notebook.pages.mapIndexed { idx, p ->
            if (idx == pageIndex) nextPage else p
        }
        notebook = notebook.copy(pages = nextPages, updatedAtMillis = System.currentTimeMillis())
        pendingSave = true
    }

    fun undo() {
        val stack = undoStacks[currentPage.id].orEmpty()
        if (stack.isEmpty()) return
        val restored = stack.last()
        undoStacks[currentPage.id] = stack.dropLast(1)
        redoStacks[currentPage.id] = (redoStacks[currentPage.id].orEmpty() + currentPage).takeLast(30)
        selectedStrokeIds = emptySet()
        commitPageUpdate(restored, pushUndo = false)
    }

    fun redo() {
        val stack = redoStacks[currentPage.id].orEmpty()
        if (stack.isEmpty()) return
        val restored = stack.last()
        redoStacks[currentPage.id] = stack.dropLast(1)
        undoStacks[currentPage.id] = (undoStacks[currentPage.id].orEmpty() + currentPage).takeLast(30)
        selectedStrokeIds = emptySet()
        commitPageUpdate(restored, pushUndo = false)
    }

    // Zero-permission Photo Picker for image insertion
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                copyPhotoFromUri(uri).onSuccess { (fileName, aspect) ->
                    val newImg = CanvasImageItem(
                        fileName = fileName,
                        xRatio = 0.22f,
                        yRatio = 0.22f,
                        widthRatio = 0.42f,
                        aspectRatio = aspect
                    )
                    commitPageUpdate(currentPage.copy(images = currentPage.images + newImg))
                    selectedImageId = newImg.id
                }
            }
        }
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) onExportPng(uri, notebook, currentPage)
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportPdf(uri, notebook)
    }

    val handleBack = {
        onSaveNotebook(notebook)
        onBack()
    }
    BackHandler(onBack = handleBack)

    val paperBg = if (ext.isDark && currentPage.pdfPageIndex == null) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else Color.White

    val lineColor = if (ext.isDark && currentPage.pdfPageIndex == null) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    } else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .statusBarsPadding()
    ) {
        // Top Header Bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(0.5.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = handleBack, modifier = Modifier.testTag("canvas_back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                }

                Column(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = notebook.title,
                        onValueChange = {
                            notebook = notebook.copy(title = it)
                            pendingSave = true
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "$saveLabel • ${currentPage.template.labelArabic}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Template Picker
                if (currentPage.pdfPageIndex == null) {
                    Box {
                        IconButton(
                            onClick = { showTemplateMenu = true },
                            modifier = Modifier.testTag("canvas_template_menu")
                        ) {
                            Icon(Icons.Outlined.GridOn, contentDescription = "قالب الصفحة")
                        }
                        DropdownMenu(
                            expanded = showTemplateMenu,
                            onDismissRequest = { showTemplateMenu = false }
                        ) {
                            PaperTemplate.entries.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.labelArabic) },
                                    onClick = {
                                        showTemplateMenu = false
                                        commitPageUpdate(currentPage.copy(template = t))
                                    }
                                )
                            }
                        }
                    }
                }

                // Export Menu (PNG / PDF)
                Box {
                    IconButton(
                        onClick = { showExportMenu = true },
                        modifier = Modifier.testTag("canvas_export_menu")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = "تصدير")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("تصدير هذه الصفحة كصورة PNG") },
                            onClick = {
                                showExportMenu = false
                                val safeName = notebook.title.trim().ifBlank { "page" }
                                exportPngLauncher.launch("${safeName}_p${pageIndex + 1}.png")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("تصدير الدفتر بالكامل كـ PDF") },
                            onClick = {
                                showExportMenu = false
                                val safeName = notebook.title.trim().ifBlank { "notebook" }
                                exportPdfLauncher.launch("$safeName.pdf")
                            }
                        )
                    }
                }
            }
        }

        // Page Switcher & Zoom Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (pageIndex > 0) {
                            pageIndex--
                            panOffset = Offset.Zero
                        }
                    },
                    enabled = pageIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "الصفحة السابقة")
                }
                Text(
                    text = "صفحة ${pageIndex + 1} / ${notebook.pages.size}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                IconButton(
                    onClick = {
                        if (pageIndex < notebook.pages.lastIndex) {
                            pageIndex++
                            panOffset = Offset.Zero
                        }
                    },
                    enabled = pageIndex < notebook.pages.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "الصفحة التالية")
                }
                OutlinedButton(
                    onClick = {
                        val newPage = CanvasPage(template = notebook.defaultTemplate)
                        val nextPages = notebook.pages.toMutableList().apply {
                            add(pageIndex + 1, newPage)
                        }
                        notebook = notebook.copy(pages = nextPages)
                        pageIndex += 1
                        pendingSave = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("canvas_add_page")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("صفحة", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        zoom = (zoom - 0.25f).coerceAtLeast(1f)
                        if (zoom == 1f) panOffset = Offset.Zero
                    },
                    enabled = zoom > 1f
                ) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "تصغير")
                }
                Text(
                    text = "${(zoom * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = { zoom = (zoom + 0.25f).coerceAtMost(2.5f) },
                    enabled = zoom < 2.5f
                ) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "تكبير")
                }
                if (notebook.pages.size > 1 && currentPage.pdfPageIndex == null) {
                    IconButton(
                        onClick = {
                            val nextPages = notebook.pages.toMutableList().apply { removeAt(pageIndex) }
                            notebook = notebook.copy(pages = nextPages)
                            pageIndex = (pageIndex - 1).coerceAtLeast(0)
                            pendingSave = true
                        }
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف الصفحة",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Main Interactive Canvas Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                val maxW = maxWidth
                val maxH = maxHeight
                val ratio = 1f / 1.414f
                val pageModifier = if (maxW / maxH > ratio) {
                    Modifier.height(maxH).aspectRatio(ratio)
                } else {
                    Modifier.widthIn(max = 720.dp).fillMaxWidth().aspectRatio(ratio)
                }

                BoxWithConstraints(
                    modifier = pageModifier
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(paperBg)
                        .border(1.dp, ext.cardBorder, RoundedCornerShape(14.dp))
                        .pointerInput(activeTool, currentPage.id, penColorArgb, highlighterColorArgb, penWidthRatio, highlighterWidthRatio) {
                            detectTapGestures { offset ->
                                selectedImageId = null
                                selectedTextBox = null
                                if (activeTool == CanvasTool.TEXT) {
                                    val xR = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.72f)
                                    val yR = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 0.85f)
                                    val created = CanvasTextBox(
                                        text = "",
                                        xRatio = xR,
                                        yRatio = yR,
                                        colorArgb = penColorArgb
                                    )
                                    editingTextBox = created
                                }
                            }
                        }
                        .pointerInput(activeTool, currentPage.id, penColorArgb, highlighterColorArgb, penWidthRatio, highlighterWidthRatio, selectedStrokeIds) {
                            var eraserPushedUndo = false
                            var lastLassoDrag: Offset? = null
                            detectDragGestures(
                                onDragStart = { start ->
                                    val norm = CanvasPoint(
                                        (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    )
                                    when (activeTool) {
                                        CanvasTool.PEN, CanvasTool.HIGHLIGHTER -> {
                                            showStyleBar = false
                                            activeStrokePoints.clear()
                                            activeStrokePoints.add(norm)
                                        }
                                        CanvasTool.ERASER -> eraserPushedUndo = false
                                        CanvasTool.LASSO -> {
                                            if (selectedStrokeIds.isNotEmpty()) {
                                                lastLassoDrag = start
                                            } else {
                                                lassoPolygon.clear()
                                                lassoPolygon.add(norm)
                                            }
                                        }
                                        else -> Unit
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val wF = size.width.coerceAtLeast(1).toFloat()
                                    val hF = size.height.coerceAtLeast(1).toFloat()
                                    val norm = CanvasPoint(
                                        (change.position.x / wF).coerceIn(0f, 1f),
                                        (change.position.y / hF).coerceIn(0f, 1f)
                                    )
                                    when (activeTool) {
                                        CanvasTool.PEN, CanvasTool.HIGHLIGHTER -> {
                                            activeStrokePoints.add(norm)
                                        }
                                        CanvasTool.ERASER -> {
                                            val kept = currentPage.strokes.filterNot { isStrokeHitByEraser(it, norm) }
                                            if (kept.size != currentPage.strokes.size) {
                                                commitPageUpdate(currentPage.copy(strokes = kept), pushUndo = !eraserPushedUndo)
                                                eraserPushedUndo = true
                                            }
                                        }
                                        CanvasTool.LASSO -> {
                                            if (selectedStrokeIds.isNotEmpty() && lastLassoDrag != null) {
                                                val dx = dragAmount.x / wF
                                                val dy = dragAmount.y / hF
                                                val moved = currentPage.strokes.map { st ->
                                                    if (st.id in selectedStrokeIds) {
                                                        st.copy(points = st.points.map { p -> CanvasPoint(p.x + dx, p.y + dy) })
                                                    } else st
                                                }
                                                commitPageUpdate(currentPage.copy(strokes = moved), pushUndo = false)
                                            } else {
                                                lassoPolygon.add(norm)
                                            }
                                        }
                                        CanvasTool.PAN -> {
                                            panOffset += dragAmount
                                        }
                                        CanvasTool.TEXT -> Unit
                                    }
                                },
                                onDragEnd = {
                                    when (activeTool) {
                                        CanvasTool.PEN -> {
                                            if (activeStrokePoints.isNotEmpty()) {
                                                val st = CanvasStroke(
                                                    points = activeStrokePoints.toList(),
                                                    colorArgb = penColorArgb,
                                                    widthRatio = penWidthRatio,
                                                    isHighlighter = false
                                                )
                                                commitPageUpdate(currentPage.copy(strokes = currentPage.strokes + st))
                                                activeStrokePoints.clear()
                                            }
                                        }
                                        CanvasTool.HIGHLIGHTER -> {
                                            if (activeStrokePoints.isNotEmpty()) {
                                                val st = CanvasStroke(
                                                    points = activeStrokePoints.toList(),
                                                    colorArgb = highlighterColorArgb,
                                                    widthRatio = highlighterWidthRatio,
                                                    isHighlighter = true
                                                )
                                                commitPageUpdate(currentPage.copy(strokes = currentPage.strokes + st))
                                                activeStrokePoints.clear()
                                            }
                                        }
                                        CanvasTool.LASSO -> {
                                            if (lastLassoDrag == null && lassoPolygon.size >= 3) {
                                                val poly = lassoPolygon.toList()
                                                selectedStrokeIds = currentPage.strokes.filter { st ->
                                                    st.points.any { pt -> isPointInPolygon(pt, poly) }
                                                }.map { it.id }.toSet()
                                            }
                                            lassoPolygon.clear()
                                            lastLassoDrag = null
                                        }
                                        else -> Unit
                                    }
                                }
                            )
                        }
                ) {
                    val pageWidthPx = with(density) { maxWidth.toPx() }
                    val pageHeightPx = with(density) { maxHeight.toPx() }

                    // Layer 1: PDF background slide
                    if (isLoadingPdf) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else pdfBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "صفحة PDF",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Layer 2: Paper template + Highlighter + Pen strokes + Active path
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (currentPage.pdfPageIndex == null) {
                            drawPaperTemplate(
                                template = currentPage.template,
                                lineColor = lineColor,
                                accentColor = ext.accentRose.copy(alpha = 0.65f),
                                dotColor = lineColor
                            )
                        }
                        currentPage.strokes.filter { it.isHighlighter }.forEach { st ->
                            drawSmoothStroke(st, isSelected = st.id in selectedStrokeIds)
                        }
                        currentPage.strokes.filter { !it.isHighlighter }.forEach { st ->
                            drawSmoothStroke(st, isSelected = st.id in selectedStrokeIds)
                        }
                        if (activeStrokePoints.isNotEmpty()) {
                            val isHi = activeTool == CanvasTool.HIGHLIGHTER
                            drawSmoothStroke(
                                CanvasStroke(
                                    points = activeStrokePoints.toList(),
                                    colorArgb = if (isHi) highlighterColorArgb else penColorArgb,
                                    widthRatio = if (isHi) highlighterWidthRatio else penWidthRatio,
                                    isHighlighter = isHi
                                )
                            )
                        }
                        if (lassoPolygon.size >= 2) {
                            drawLassoPolygon(lassoPolygon.toList(), color = ext.accentTeal)
                        }
                    }

                    // Layer 3: Inserted Images (draggable & selectable to resize/delete)
                    currentPage.images.forEach { item ->
                        val bmp = imageCache[item.fileName] ?: return@forEach
                        val isSel = selectedImageId == item.id
                        val imgW = maxWidth * item.widthRatio
                        val imgH = imgW * item.aspectRatio
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (item.xRatio * pageWidthPx).roundToInt(),
                                        (item.yRatio * pageHeightPx).roundToInt()
                                    )
                                }
                                .size(imgW, imgH)
                                .border(
                                    width = if (isSel) 2.dp else 0.dp,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { selectedImageId = item.id }
                                .pointerInput(item.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val next = currentPage.images.map { im ->
                                            if (im.id == item.id) {
                                                im.copy(
                                                    xRatio = (im.xRatio + dragAmount.x / pageWidthPx).coerceIn(0f, 0.85f),
                                                    yRatio = (im.yRatio + dragAmount.y / pageHeightPx).coerceIn(0f, 0.85f)
                                                )
                                            } else im
                                        }
                                        commitPageUpdate(currentPage.copy(images = next), pushUndo = false)
                                    }
                                }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "صورة مضافة",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Layer 4: Draggable Editable Text Boxes
                    currentPage.textBoxes.forEach { tb ->
                        val isSel = selectedTextBox?.id == tb.id
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (tb.xRatio * pageWidthPx).roundToInt(),
                                        (tb.yRatio * pageHeightPx).roundToInt()
                                    )
                                }
                                .widthIn(min = 64.dp, max = maxWidth * tb.widthRatio)
                                .border(
                                    width = if (isSel) 1.5.dp else 0.dp,
                                    color = if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { editingTextBox = tb }
                                .pointerInput(tb.id) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val next = currentPage.textBoxes.map { b ->
                                            if (b.id == tb.id) {
                                                b.copy(
                                                    xRatio = (b.xRatio + dragAmount.x / pageWidthPx).coerceIn(0f, 0.85f),
                                                    yRatio = (b.yRatio + dragAmount.y / pageHeightPx).coerceIn(0f, 0.85f)
                                                )
                                            } else b
                                        }
                                        commitPageUpdate(currentPage.copy(textBoxes = next), pushUndo = false)
                                    }
                                }
                                .padding(4.dp)
                        ) {
                            Text(
                                text = tb.text,
                                color = Color(tb.colorArgb),
                                fontSize = tb.fontSizeSp.sp
                            )
                        }
                    }
                }
            }

            // Resize slider overlay when an image is selected
            selectedImageId?.let { selId ->
                val img = currentPage.images.firstOrNull { it.id == selId }
                if (img != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .widthIn(max = 280.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("حجم الصورة", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = img.widthRatio.coerceIn(0.15f, 0.9f),
                                onValueChange = { nextW ->
                                    val next = currentPage.images.map {
                                        if (it.id == selId) it.copy(widthRatio = nextW) else it
                                    }
                                    commitPageUpdate(currentPage.copy(images = next), pushUndo = false)
                                },
                                valueRange = 0.15f..0.9f,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    commitPageUpdate(currentPage.copy(images = currentPage.images.filterNot { it.id == selId }))
                                    selectedImageId = null
                                }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الصورة", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Floating Toolbar
        CanvasFloatingToolbar(
            activeTool = activeTool,
            penColorArgb = penColorArgb,
            highlighterColorArgb = highlighterColorArgb,
            penWidthRatio = penWidthRatio,
            highlighterWidthRatio = highlighterWidthRatio,
            canUndo = canUndo,
            canRedo = canRedo,
            hasSelection = selectedStrokeIds.isNotEmpty() || selectedImageId != null,
            showStyleBar = showStyleBar,
            onSelectTool = { tool ->
                if (tool == activeTool && (tool == CanvasTool.PEN || tool == CanvasTool.HIGHLIGHTER)) {
                    showStyleBar = !showStyleBar
                } else {
                    activeTool = tool
                    showStyleBar = (tool == CanvasTool.PEN || tool == CanvasTool.HIGHLIGHTER)
                    if (tool != CanvasTool.LASSO) selectedStrokeIds = emptySet()
                }
            },
            onSelectColor = { argb ->
                if (activeTool == CanvasTool.HIGHLIGHTER) highlighterColorArgb = argb
                else penColorArgb = argb
            },
            onWidthChanged = { w ->
                if (activeTool == CanvasTool.HIGHLIGHTER) highlighterWidthRatio = w
                else penWidthRatio = w
            },
            onUndo = ::undo,
            onRedo = ::redo,
            onInsertImage = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDeleteSelection = {
                when {
                    selectedStrokeIds.isNotEmpty() -> {
                        commitPageUpdate(currentPage.copy(strokes = currentPage.strokes.filterNot { it.id in selectedStrokeIds }))
                        selectedStrokeIds = emptySet()
                    }
                    selectedImageId != null -> {
                        commitPageUpdate(currentPage.copy(images = currentPage.images.filterNot { it.id == selectedImageId }))
                        selectedImageId = null
                    }
                }
            },
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 10.dp)
        )
    }

    // Text Box Add / Edit Dialog
    editingTextBox?.let { draft ->
        var textVal by remember(draft.id) { mutableStateOf(draft.text) }
        val exists = currentPage.textBoxes.any { it.id == draft.id }
        AlertDialog(
            onDismissRequest = { editingTextBox = null },
            title = { Text(if (exists) "تعديل مربع النص" else "إضافة نص على الصفحة") },
            text = {
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { textVal = it },
                    label = { Text("اكتب ملاحظتك هنا…") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = textVal.trim()
                        if (cleaned.isNotEmpty()) {
                            val nextBoxes = if (exists) {
                                currentPage.textBoxes.map { if (it.id == draft.id) it.copy(text = cleaned) else it }
                            } else {
                                currentPage.textBoxes + draft.copy(id = UUID.randomUUID().toString(), text = cleaned)
                            }
                            commitPageUpdate(currentPage.copy(textBoxes = nextBoxes))
                        }
                        editingTextBox = null
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (exists) {
                        TextButton(
                            onClick = {
                                commitPageUpdate(currentPage.copy(textBoxes = currentPage.textBoxes.filterNot { it.id == draft.id }))
                                editingTextBox = null
                            }
                        ) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                    }
                    OutlinedButton(onClick = { editingTextBox = null }) { Text("إلغاء") }
                }
            }
        )
    }
}
