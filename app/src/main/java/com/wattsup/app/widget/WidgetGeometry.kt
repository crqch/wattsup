package com.wattsup.app.widget

/** Layout family chosen from the widget's current dp bounds. */
enum class WidgetLayoutMode {
    /** Wide, short widget (for example 4x2): hero count on the left, heatmap on the right. */
    WIDE,

    /** Wide, taller widget (for example 4x3): header on top, full-width heatmap below. */
    STACKED,

    /** Small widget (for example 2x2): compact hero on top, compact heatmap below. */
    COMPACT,
}

data class WidgetSize(
    val widthDp: Float,
    val heightDp: Float,
)

/** Pure sizing and breakpoint rules shared by the provider and renderer (and unit tests). */
object WidgetGeometry {
    const val DEFAULT_WIDTH_DP = 250f
    const val DEFAULT_HEIGHT_DP = 110f
    const val MIN_WIDTH_DP = 104f
    const val MIN_HEIGHT_DP = 88f
    const val MAX_WIDTH_DP = 720f
    const val MAX_HEIGHT_DP = 720f

    fun sanitize(widthDp: Float?, heightDp: Float?): WidgetSize {
        val width = (widthDp?.takeIf { it.isFinite() && it > 0f } ?: DEFAULT_WIDTH_DP)
            .coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP)
        val height = (heightDp?.takeIf { it.isFinite() && it > 0f } ?: DEFAULT_HEIGHT_DP)
            .coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
        return WidgetSize(width, height)
    }

    fun modeFor(size: WidgetSize): WidgetLayoutMode {
        val aspectRatio = size.widthDp / size.heightDp
        return when {
            aspectRatio >= 1.55f && size.widthDp >= 150f -> WidgetLayoutMode.WIDE
            size.widthDp >= 180f -> WidgetLayoutMode.STACKED
            else -> WidgetLayoutMode.COMPACT
        }
    }
}

data class GridMetrics(
    val cellSize: Float,
    val gap: Float,
    val gridWidth: Float,
    val gridHeight: Float,
    val originX: Float,
    val originY: Float,
)

/** Fits a square-cell grid inside a rectangle, centered with equal outer spacing. */
object GridGeometry {
    fun fit(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        columns: Int,
        rows: Int,
    ): GridMetrics {
        val availableWidth = (right - left).coerceAtLeast(0f)
        val availableHeight = (bottom - top).coerceAtLeast(0f)
        if (columns <= 0 || rows <= 0 || availableWidth <= 0f || availableHeight <= 0f) {
            return GridMetrics(0f, 0f, 0f, 0f, left, top)
        }
        val base = minOf(availableWidth / columns, availableHeight / rows)
        val maxGapByWidth = if (columns > 1) availableWidth / (columns - 1) * 0.35f else 3.6f
        val maxGapByHeight = if (rows > 1) availableHeight / (rows - 1) * 0.35f else 3.6f
        val gap = (base * 0.26f).coerceIn(1.1f, 3.6f)
            .coerceAtMost(minOf(maxGapByWidth, maxGapByHeight))
            .coerceAtLeast(0f)
        val widthCell = (availableWidth - gap * (columns - 1)) / columns
        val heightCell = (availableHeight - gap * (rows - 1)) / rows
        val cellSize = minOf(widthCell, heightCell).coerceAtLeast(0f)
        val gridWidth = cellSize * columns + gap * (columns - 1)
        val gridHeight = cellSize * rows + gap * (rows - 1)
        return GridMetrics(
            cellSize = cellSize,
            gap = gap,
            gridWidth = gridWidth,
            gridHeight = gridHeight,
            originX = left + (availableWidth - gridWidth) / 2f,
            originY = top + (availableHeight - gridHeight) / 2f,
        )
    }
}
