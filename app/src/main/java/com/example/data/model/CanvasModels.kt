package com.example.data.model

import java.util.UUID

enum class PaperTemplate(val key: String, val labelArabic: String) {
    BLANK("blank", "فارغ"),
    RULED("ruled", "مسطّر"),
    GRID("grid", "مربعات"),
    DOTTED("dotted", "منقّط"),
    CORNELL("cornell", "كورنيل");

    companion object {
        fun fromKey(key: String): PaperTemplate =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RULED
    }
}

enum class CanvasTool(val labelArabic: String) {
    PEN("قلم"),
    HIGHLIGHTER("تظليل"),
    ERASER("ممحاة"),
    LASSO("تحديد"),
    TEXT("نص"),
    PAN("تحريك")
}

/**
 * Normalized point in [0f..1f] page coordinates so strokes scale identically
 * across phones, tablets, orientation changes, and PNG/PDF exports.
 */
data class CanvasPoint(
    val x: Float,
    val y: Float
)

data class CanvasStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<CanvasPoint> = emptyList(),
    val colorArgb: Long = 0xFF1C2424L,
    /** Normalized stroke width relative to page width (e.g. 0.005f). */
    val widthRatio: Float = 0.005f,
    val isHighlighter: Boolean = false
)

data class CanvasTextBox(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val xRatio: Float = 0.1f,
    val yRatio: Float = 0.15f,
    val widthRatio: Float = 0.45f,
    val colorArgb: Long = 0xFF1C2424L,
    val fontSizeSp: Float = 16f
)

data class CanvasImageItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String = "",
    val xRatio: Float = 0.15f,
    val yRatio: Float = 0.2f,
    val widthRatio: Float = 0.4f,
    val aspectRatio: Float = 1f
)

data class CanvasPage(
    val id: String = UUID.randomUUID().toString(),
    val template: PaperTemplate = PaperTemplate.RULED,
    val pdfPageIndex: Int? = null,
    val strokes: List<CanvasStroke> = emptyList(),
    val textBoxes: List<CanvasTextBox> = emptyList(),
    val images: List<CanvasImageItem> = emptyList()
)

data class CanvasNotebook(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "دفتر دراسة جديد",
    val coverColorKey: String = "teal",
    val defaultTemplate: PaperTemplate = PaperTemplate.RULED,
    val folderName: String = "",
    val pdfFileName: String? = null,
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val pages: List<CanvasPage> = listOf(CanvasPage())
)

/** Clean curated ink swatches (ARGB hex values used inside Canvas drawing data). */
val CANVAS_PEN_COLORS: List<Long> = listOf(
    0xFF1C2424L, // Ink Charcoal
    0xFF0F3D3EL, // Brand Teal
    0xFF1D4ED8L, // Royal Blue
    0xFFB3392BL, // Terracotta Red
    0xFF2E7D32L, // Forest Green
    0xFFC98836L, // Amber Gold
    0xFF6D28D9L, // Violet
    0xFFFFFFFFL  // White (for Dark Paper)
)

val CANVAS_HIGHLIGHTER_COLORS: List<Long> = listOf(
    0xFFFACC15L, // Classic Yellow
    0xFF86EFACL, // Mint Green
    0xFF93C5FDL, // Sky Blue
    0xFFF9A8D4L, // Soft Pink
    0xFFFDBA74L, // Peach Orange
    0xFFC4B5FDL  // Lavender
)

val CANVAS_COVER_KEYS: List<String> = listOf("teal", "amber", "sage", "slate", "rose", "indigo")
