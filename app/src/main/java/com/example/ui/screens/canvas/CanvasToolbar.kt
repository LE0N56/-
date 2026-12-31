package com.example.ui.screens.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.CANVAS_HIGHLIGHTER_COLORS
import com.example.data.model.CANVAS_PEN_COLORS
import com.example.data.model.CanvasTool
import com.example.ui.theme.MidadTheme

@Composable
fun CanvasFloatingToolbar(
    activeTool: CanvasTool,
    penColorArgb: Long,
    highlighterColorArgb: Long,
    penWidthRatio: Float,
    highlighterWidthRatio: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    hasSelection: Boolean,
    showStyleBar: Boolean,
    onSelectTool: (CanvasTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onWidthChanged: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onInsertImage: () -> Unit,
    onDeleteSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    val isDrawingStyle = activeTool == CanvasTool.PEN || activeTool == CanvasTool.HIGHLIGHTER

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Expandable color & stroke thickness bar for Pen / Highlighter
        AnimatedVisibility(visible = showStyleBar && isDrawingStyle) {
            val palette = if (activeTool == CanvasTool.HIGHLIGHTER) CANVAS_HIGHLIGHTER_COLORS else CANVAS_PEN_COLORS
            val activeColor = if (activeTool == CanvasTool.HIGHLIGHTER) highlighterColorArgb else penColorArgb
            val activeWidth = if (activeTool == CanvasTool.HIGHLIGHTER) highlighterWidthRatio else penWidthRatio
            val minW = if (activeTool == CanvasTool.HIGHLIGHTER) 0.018f else 0.002f
            val maxW = if (activeTool == CanvasTool.HIGHLIGHTER) 0.065f else 0.022f

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, ext.cardBorder),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        palette.forEach { argb ->
                            val selected = argb == activeColor
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectColor(argb) }
                                    .semantics { contentDescription = "اختيار لون القلم" },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (activeTool == CanvasTool.HIGHLIGHTER) "عرض التظليل" else "سمك الخط",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = activeWidth.coerceIn(minW, maxW),
                            onValueChange = onWidthChanged,
                            valueRange = minW..maxW,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_stroke_slider")
                        )
                    }
                }
            }
        }

        // Main floating tool capsule
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, ext.cardBorder),
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ToolButton(
                    icon = Icons.Outlined.Draw,
                    label = CanvasTool.PEN.labelArabic,
                    selected = activeTool == CanvasTool.PEN,
                    tintOverride = Color(penColorArgb).takeIf { activeTool == CanvasTool.PEN },
                    testTag = "tool_pen",
                    onClick = { onSelectTool(CanvasTool.PEN) }
                )
                ToolButton(
                    icon = Icons.Outlined.BorderColor,
                    label = CanvasTool.HIGHLIGHTER.labelArabic,
                    selected = activeTool == CanvasTool.HIGHLIGHTER,
                    tintOverride = Color(highlighterColorArgb).takeIf { activeTool == CanvasTool.HIGHLIGHTER },
                    testTag = "tool_highlighter",
                    onClick = { onSelectTool(CanvasTool.HIGHLIGHTER) }
                )
                ToolButton(
                    icon = Icons.Outlined.AutoFixOff,
                    label = CanvasTool.ERASER.labelArabic,
                    selected = activeTool == CanvasTool.ERASER,
                    testTag = "tool_eraser",
                    onClick = { onSelectTool(CanvasTool.ERASER) }
                )
                ToolButton(
                    icon = Icons.Outlined.Gesture,
                    label = CanvasTool.LASSO.labelArabic,
                    selected = activeTool == CanvasTool.LASSO,
                    testTag = "tool_lasso",
                    onClick = { onSelectTool(CanvasTool.LASSO) }
                )
                ToolButton(
                    icon = Icons.Outlined.TextFields,
                    label = CanvasTool.TEXT.labelArabic,
                    selected = activeTool == CanvasTool.TEXT,
                    testTag = "tool_text",
                    onClick = { onSelectTool(CanvasTool.TEXT) }
                )
                IconButton(
                    onClick = onInsertImage,
                    modifier = Modifier.testTag("tool_image")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "إدراج صورة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ToolButton(
                    icon = Icons.Outlined.PanTool,
                    label = CanvasTool.PAN.labelArabic,
                    selected = activeTool == CanvasTool.PAN,
                    testTag = "tool_pan",
                    onClick = { onSelectTool(CanvasTool.PAN) }
                )

                if (hasSelection) {
                    IconButton(
                        onClick = onDeleteSelection,
                        modifier = Modifier.testTag("canvas_delete_selection")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف العناصر المحددة",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(width = 1.dp, height = 24.dp)
                        .background(ext.cardBorder)
                )
                Spacer(Modifier.width(2.dp))

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("canvas_undo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "تراجع"
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("canvas_redo")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Redo,
                        contentDescription = "إعادة"
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    tintOverride: Color? = null,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val iconTint = when {
        tintOverride != null && tintOverride != Color.White -> tintOverride
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}
