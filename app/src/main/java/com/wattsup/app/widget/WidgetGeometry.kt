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
    const val MIN_HEIGHT_DP = 48f
    const val MAX_WIDTH_DP = 720f
    const val MAX_HEIGHT_DP = 720f

    private const val ROWS = 7
    private const val COMPACT_MIN_CELL_DP = 5f
    private const val LARGE_MIN_CELL_DP = 9f
    private const val COMPACT_MIN_FILL = 0.55f
    private const val LARGE_MIN_FILL = 0.80f

    /** Recent windows offered to small/square widgets: fewer weeks means calmer, larger squares. */
    val COMPACT_WEEK_CANDIDATES = listOf(8, 6, 5)

    /** Recent windows offered to wide/stacked widgets, from the full app heatmap down to 8 weeks. */
    val LARGE_WEEK_CANDIDATES = listOf(15, 12, 10, 8)

    fun sanitize(widthDp: Float?, heightDp: Float?): WidgetSize {
        val width = (widthDp?.takeIf { it.isFinite() && it > 0f } ?: DEFAULT_WIDTH_DP)
            .coerceIn(MIN_WIDTH_DP, MAX_WIDTH_DP)
        val height = (heightDp?.takeIf { it.isFinite() && it > 0f } ?: DEFAULT_HEIGHT_DP)
            .coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)
        return WidgetSize(width, height)
    }

    /**
     * Resolves the launcher's option bounds for the current orientation.
     *
     * Launchers report min/max bounds across both orientations: in portrait the widget width is
     * the min-width option and the height is the max-height option. Reading min-width and
     * min-height together mixes a portrait width with a landscape height, which made the rendered
     * bitmap too short and stretched the cells vertically once the launcher scaled it.
     */
    fun sizeFromOptions(
        minWidthDp: Float?,
        maxWidthDp: Float?,
        minHeightDp: Float?,
        maxHeightDp: Float?,
        portrait: Boolean,
    ): WidgetSize {
        fun valid(value: Float?): Float? = value?.takeIf { it.isFinite() && it > 0f }
        val width = if (portrait) {
            valid(minWidthDp) ?: valid(maxWidthDp)
        } else {
            valid(maxWidthDp) ?: valid(minWidthDp)
        }
        val height = if (portrait) {
            valid(maxHeightDp) ?: valid(minHeightDp)
        } else {
            valid(minHeightDp) ?: valid(maxHeightDp)
        }
        return sanitize(width, height)
    }

    fun modeFor(size: WidgetSize): WidgetLayoutMode {
        val aspectRatio = size.widthDp / size.heightDp
        return when {
            size.widthDp < 190f -> WidgetLayoutMode.COMPACT
            // Real 4x2 widgets on Pixel launchers measure around 366x200 dp (ratio ~1.8);
            // keep any clearly landscape widget in the side-by-side layout so wordmark, count and
            // grid never collapse into one column.
            aspectRatio >= 1.35f -> WidgetLayoutMode.WIDE
            else -> WidgetLayoutMode.STACKED
        }
    }

    /**
     * Picks how many recent weeks to show for the available heatmap box. Larger candidate lists
     * are preferred when they keep square cells readable and fill the box; if the box is too short
     * for the minimum cell size, the layout keeps the largest square cells available and prefers
     * more columns on ties so the width is not left empty.
     */
    fun weekCountFor(
        availableWidth: Float,
        availableHeight: Float,
        mode: WidgetLayoutMode,
    ): Int {
        val candidates = if (mode == WidgetLayoutMode.COMPACT) COMPACT_WEEK_CANDIDATES else LARGE_WEEK_CANDIDATES
        val minCell = if (mode == WidgetLayoutMode.COMPACT) COMPACT_MIN_CELL_DP else LARGE_MIN_CELL_DP
        val minFill = if (mode == WidgetLayoutMode.COMPACT) COMPACT_MIN_FILL else LARGE_MIN_FILL
        if (availableWidth <= 0f || availableHeight <= 0f) return candidates.first()

        var fallback = candidates.first()
        var fallbackCell = -1f
        for (candidate in candidates) {
            val grid = GridGeometry.fit(
                left = 0f,
                top = 0f,
                right = availableWidth,
                bottom = availableHeight,
                columns = candidate,
                rows = ROWS,
            )
            val fillsArea = grid.gridWidth >= availableWidth * minFill &&
                grid.gridHeight >= availableHeight * minFill
            if (grid.cellSize >= minCell && fillsArea) return candidate
            // When every candidate is below the readable-cell threshold (short widgets), allow a
            // tiny cell-size difference in favour of more columns so the width is filled cleanly.
            if (grid.cellSize > fallbackCell + 0.25f) {
                fallback = candidate
                fallbackCell = grid.cellSize
            }
        }
        return fallback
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
