package com.example.ui.draw

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

enum class DrawTool(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlight"),
    SHAPE("Shapes"),
    ERASER("Eraser"),
    PAN("Pan/Zoom")
}

enum class ShapeType(val label: String) {
    LINE("Line"),
    ARROW("Arrow"),
    DASHED_LINE("Dashed"),
    RECTANGLE("Rect"),
    OVAL("Circle"),
    TRIANGLE("Triangle"),
    RIGHT_TRIANGLE("Right Δ"),
    AXES("X-Y Axes"),
    PARABOLA("Parabola")
}

sealed interface DrawElement {
    val id: Long
    val color: Color
    val strokeWidth: Float
    val alpha: Float

    data class FreehandStroke(
        override val id: Long,
        val points: List<Offset>,
        override val color: Color,
        override val strokeWidth: Float,
        override val alpha: Float = 1f,
        val isHighlighter: Boolean = false
    ) : DrawElement

    data class ShapeElement(
        override val id: Long,
        val type: ShapeType,
        val start: Offset,
        val end: Offset,
        override val color: Color,
        override val strokeWidth: Float,
        override val alpha: Float = 1f
    ) : DrawElement
}

object SketchPalette {
    val presetColors: List<Pair<String, Color>> = listOf(
        "Ink Black" to Color(0xFF0F172A),
        "Slate" to Color(0xFF475569),
        "Cobalt" to Color(0xFF2563EB),
        "Royal Indigo" to Color(0xFF4F46E5),
        "Sky Blue" to Color(0xFF0EA5E9),
        "Physics Teal" to Color(0xFF0891B2),
        "Emerald" to Color(0xFF059669),
        "Neon Lime" to Color(0xFF65A30D),
        "Sun Yellow" to Color(0xFFEAB308),
        "Amber Gold" to Color(0xFFD97706),
        "Coral Orange" to Color(0xFFEA580C),
        "Crimson" to Color(0xFFDC2626),
        "Rose Pink" to Color(0xFFE11D48),
        "Magenta" to Color(0xFFC026D3),
        "Violet" to Color(0xFF7C3AED),
        "Sepia Brown" to Color(0xFF78350F),
        "Silver" to Color(0xFF94A3B8),
        "Chalk White" to Color(0xFFFFFFFF)
    )
}
