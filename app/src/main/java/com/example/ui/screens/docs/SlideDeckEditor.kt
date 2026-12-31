package com.example.ui.screens.docs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.SlideData
import com.example.ui.theme.MidadTheme
import java.util.UUID

@Composable
fun SlideDeckEditor(
    slides: List<SlideData>,
    onSlidesChanged: (List<SlideData>) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeSlides = slides.ifEmpty {
        listOf(SlideData(id = UUID.randomUUID().toString(), title = "شريحة 1"))
    }
    var activeIndex by remember { mutableIntStateOf(0) }
    if (activeIndex >= safeSlides.size) activeIndex = safeSlides.lastIndex
    val currentSlide = safeSlides[activeIndex]

    val ext = MidadTheme.extendedColors
    val accent = ext.accentAmber

    fun updateCurrent(transform: (SlideData) -> SlideData) {
        onSlidesChanged(
            safeSlides.mapIndexed { idx, s -> if (idx == activeIndex) transform(s) else s }
        )
    }

    fun addSlide() {
        val nextSlide = SlideData(
            id = UUID.randomUUID().toString(),
            title = "شريحة ${safeSlides.size + 1}",
            body = "- نقطة رئيسية\n- تفصيل داعم"
        )
        val next = safeSlides.toMutableList().apply {
            add(activeIndex + 1, nextSlide)
        }
        onSlidesChanged(next)
        activeIndex += 1
    }

    fun duplicateSlide() {
        val copy = currentSlide.copy(id = UUID.randomUUID().toString())
        val next = safeSlides.toMutableList().apply {
            add(activeIndex + 1, copy)
        }
        onSlidesChanged(next)
        activeIndex += 1
    }

    fun deleteSlide() {
        if (safeSlides.size <= 1) return
        val next = safeSlides.toMutableList().apply { removeAt(activeIndex) }
        onSlidesChanged(next)
        activeIndex = (activeIndex - 1).coerceAtLeast(0)
    }

    fun moveSlide(delta: Int) {
        val target = activeIndex + delta
        if (target !in safeSlides.indices) return
        val next = safeSlides.toMutableList()
        val item = next.removeAt(activeIndex)
        next.add(target, item)
        onSlidesChanged(next)
        activeIndex = target
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Slide Canvas 16:9
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .aspectRatio(16f / 10f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Slideshow,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "شريحة ${activeIndex + 1} من ${safeSlides.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent.copy(alpha = 0.6f))
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = currentSlide.title.ifBlank { "عنوان الشريحة" },
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = currentSlide.body.ifBlank { "محتوى الشريحة سيظهر هنا…" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Slide Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = ::addSlide,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("add_slide_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.docs_slide_add), style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = ::duplicateSlide,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("duplicate_slide_button")
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.docs_slide_duplicate), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { moveSlide(-1) },
                enabled = activeIndex > 0
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "تقديم الشريحة"
                )
            }
            IconButton(
                onClick = { moveSlide(1) },
                enabled = activeIndex < safeSlides.lastIndex
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = "تأخير الشريحة"
                )
            }
            IconButton(
                onClick = ::deleteSlide,
                enabled = safeSlides.size > 1,
                modifier = Modifier.testTag("delete_slide_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = if (safeSlides.size > 1) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }

        // Slide Thumbnails Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(safeSlides) { idx, slide ->
                val selected = idx == activeIndex
                Surface(
                    modifier = Modifier
                        .width(124.dp)
                        .height(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accent else ext.cardBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { activeIndex = idx }
                        .testTag("slide_thumb_$idx"),
                    color = if (selected) accent.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${idx + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = slide.title.ifBlank { "بلا عنوان" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Edit Fields
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = currentSlide.title,
                onValueChange = { val next = it; updateCurrent { s -> s.copy(title = next) } },
                label = { Text("عنوان الشريحة") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slide_title_input")
            )
            OutlinedTextField(
                value = currentSlide.body,
                onValueChange = { val next = it; updateCurrent { s -> s.copy(body = next) } },
                label = { Text("محتوى ونقاط الشريحة") },
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slide_body_input")
            )
            OutlinedTextField(
                value = currentSlide.speakerNotes,
                onValueChange = { val next = it; updateCurrent { s -> s.copy(speakerNotes = next) } },
                label = { Text(stringResource(R.string.docs_speaker_notes)) },
                minLines = 2,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slide_notes_input")
            )
        }
    }
}
