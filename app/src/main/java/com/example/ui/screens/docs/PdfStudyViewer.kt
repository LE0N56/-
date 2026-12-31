package com.example.ui.screens.docs

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MidadTheme

@Composable
fun PdfStudyViewer(
    pageCount: Int,
    extractedText: String,
    studyNotes: String,
    renderPage: suspend (Int) -> Bitmap?,
    onExtractedTextChanged: (String) -> Unit,
    onStudyNotesChanged: (String) -> Unit,
    onOcrCurrentPage: (Bitmap, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val ext = MidadTheme.extendedColors

    LaunchedEffect(currentPageIndex, pageCount) {
        isRendering = true
        pageBitmap = if (pageCount > 0) renderPage(currentPageIndex) else null
        isRendering = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Page Navigation & Zoom Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                        enabled = currentPageIndex > 0,
                        modifier = Modifier.testTag("pdf_prev_page")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "الصفحة السابقة"
                        )
                    }
                    Text(
                        text = "صفحة ${currentPageIndex + 1} / $safePageCount",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = { if (currentPageIndex < safePageCount - 1) currentPageIndex++ },
                        enabled = currentPageIndex < safePageCount - 1,
                        modifier = Modifier.testTag("pdf_next_page")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "الصفحة التالية"
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { zoom = (zoom - 0.25f).coerceAtLeast(1f) },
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
                }
            }
        }

        // Rendered PDF Page Surface
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 300.dp, max = 520.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isRendering -> CircularProgressIndicator()
                    pageBitmap != null -> {
                        Image(
                            bitmap = pageBitmap!!.asImageBitmap(),
                            contentDescription = "صفحة PDF رقم ${currentPageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                }
                                .padding(4.dp)
                        )
                    }
                    else -> {
                        Text(
                            text = stringResource(R.string.docs_pdf_missing),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
        }

        // OCR Action Button
        Button(
            onClick = {
                pageBitmap?.let { bmp -> onOcrCurrentPage(bmp, currentPageIndex + 1) }
            },
            enabled = pageBitmap != null && !isRendering,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_ocr_page_button")
        ) {
            Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.docs_ocr_page))
        }

        // Companion Study Notes
        OutlinedTextField(
            value = studyNotes,
            onValueChange = onStudyNotesChanged,
            label = { Text(stringResource(R.string.docs_study_notes)) },
            placeholder = { Text("دوّن ملاحظاتك وأهم أفكار هذا الملف هنا…") },
            minLines = 3,
            maxLines = 10,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_study_notes_input")
        )

        // Extracted Text Editor (for AI summary/flashcards/quiz & editing)
        OutlinedTextField(
            value = extractedText,
            onValueChange = onExtractedTextChanged,
            label = { Text("النص المستخرج القابل للتحرير والنسخ") },
            placeholder = { Text("اضغط «استخراج نص هذه الصفحة» لتحويل صفحة PDF إلى نص قابل للتعديل…") },
            minLines = 3,
            maxLines = 12,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pdf_extracted_text_input")
        )

        Spacer(Modifier.height(90.dp))
    }
}
