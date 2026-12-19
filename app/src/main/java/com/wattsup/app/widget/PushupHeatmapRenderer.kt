package com.wattsup.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.wattsup.app.R
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.PushupHeatmap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Draws the minimal watts up progress widget onto a Canvas-backed Bitmap using the app's ink / paper /
 * volt palette and bundled fonts. Everything is drawn in dp coordinates so the same code scales
 * cleanly across densities and widget sizes.
 *
 * The bitmap is rendered at the widget's current dp bounds (from the launcher options) and the
 * layout ImageView uses `fitCenter`, so the launcher never has to stretch the bitmap into a
 * different aspect ratio. Each layout shows only the brand wordmark, the big push-up count and a
 * square-cell heatmap grid in a responsive recent-week window, with no stats captions or dots.
 */
object PushupHeatmapRenderer {
    private const val MAX_BITMAP_PIXELS = 1_200_000f

    private val ink = 0xFF0C0D0B.toInt()
    private val paper = 0xFFF4F3EE.toInt()
    private val textPrimary = 0xFFF9F9F5.toInt()
    private val volt = 0xFFC9F23C.toInt()
    private val futureCell = 0xFF181A15.toInt()

    private val levelColors = intArrayOf(
        0xFF23261F.toInt(), // empty day
        0xFF3D4924.toInt(), // level 1
        0xFF6E8628.toInt(), // level 2
        0xFF9AC432.toInt(), // level 3
        0xFFC9F23C.toInt(), // level 4
    )

    fun render(
        context: Context,
        heatmap: PushupHeatmap,
        widthDp: Float,
        heightDp: Float,
    ): Bitmap {
        val size = WidgetGeometry.sanitize(widthDp, heightDp)
        val density = context.resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        val scale = outputScale(size, density)
        val pixelWidth = (size.widthDp * scale).roundToInt().coerceAtLeast(1)
        val pixelHeight = (size.heightDp * scale).roundToInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(pixelWidth, pixelHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(pixelWidth / size.widthDp, pixelHeight / size.heightDp)
        drawWidget(
            canvas = canvas,
            width = size.widthDp,
            height = size.heightDp,
            heatmap = heatmap,
            fonts = WidgetFonts.load(context),
        )
        return bitmap
    }

    internal fun outputScale(size: WidgetSize, density: Float): Float {
        val pixels = size.widthDp * size.heightDp * density * density
        if (pixels <= MAX_BITMAP_PIXELS || pixels <= 0f) return density
        return density * sqrt(MAX_BITMAP_PIXELS / pixels)
    }

    private fun drawWidget(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        drawCard(canvas, width, height)
        when (WidgetGeometry.modeFor(WidgetSize(width, height))) {
            WidgetLayoutMode.WIDE -> drawWideLayout(canvas, width, height, heatmap, fonts)
            WidgetLayoutMode.STACKED -> drawStackedLayout(canvas, width, height, heatmap, fonts)
            WidgetLayoutMode.COMPACT -> drawCompactLayout(canvas, width, height, heatmap, fonts)
        }
    }

    private fun drawCard(canvas: Canvas, width: Float, height: Float) {
        val inset = 1f
        val radius = min(24f, min(width, height) * 0.20f).coerceAtLeast(12f)
        val cardPath = Path().apply {
            addRoundRect(inset, inset, width - inset, height - inset, radius, radius, Path.Direction.CW)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = ink
        }
        canvas.drawPath(cardPath, fillPaint)

        // Soft volt glow in the upper-right corner, clipped to the rounded card.
        canvas.save()
        canvas.clipPath(cardPath)
        val glowCenterX = width * 0.84f
        val glowCenterY = height * 0.02f
        val glowRadius = max(width * 0.58f, height * 1.15f)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowCenterX,
                glowCenterY,
                glowRadius,
                intArrayOf(withAlpha(volt, 0.18f), withAlpha(volt, 0.05f), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(glowCenterX, glowCenterY, glowRadius, glowPaint)
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = withAlpha(paper, 0.10f)
        }
        canvas.drawPath(cardPath, borderPaint)
    }

    // ---------------------------------------------------------------------------------------------
    // Layouts
    // ---------------------------------------------------------------------------------------------

    private fun drawWideLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val padH = (width * 0.055f).coerceIn(14f, 22f)
        val padV = (height * 0.115f).coerceIn(10f, 16f)
        val contentLeft = padH
        val contentTop = padV
        val contentRight = width - padH
        val contentBottom = height - padV
        val contentWidth = contentRight - contentLeft
        val contentHeight = contentBottom - contentTop
        val columnGap = (contentWidth * 0.055f).coerceIn(10f, 18f)
        val heroWidth = (contentWidth * 0.40f).coerceIn(78f, contentWidth * 0.46f)
        val gridLeft = contentLeft + heroWidth + columnGap
        if (contentRight - gridLeft <= 4f) {
            drawHero(canvas, contentLeft, contentTop, contentWidth, contentHeight, heatmap, fonts, WidgetLayoutMode.WIDE)
            return
        }
        drawHero(canvas, contentLeft, contentTop, heroWidth, contentHeight, heatmap, fonts, WidgetLayoutMode.WIDE)
        drawFittedGrid(
            canvas = canvas,
            left = gridLeft,
            top = contentTop,
            right = contentRight,
            bottom = contentBottom,
            heatmap = heatmap,
            mode = WidgetLayoutMode.WIDE,
            boundsWidth = width,
            boundsHeight = height,
        )
    }

    private fun drawStackedLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val padH = (width * 0.06f).coerceIn(16f, 24f)
        val padV = (height * 0.075f).coerceIn(14f, 22f)
        val contentLeft = padH
        val contentTop = padV
        val contentRight = width - padH
        val contentBottom = height - padV
        val contentWidth = contentRight - contentLeft
        val contentHeight = contentBottom - contentTop

        val wordmarkSize = (width * 0.060f).coerceIn(11f, 16f)
        val wordmarkHeight = drawWordmark(canvas, contentLeft, contentTop, wordmarkSize, fonts)
        val numberGap = (height * 0.045f).coerceIn(4f, 8f)
        val gridGap = (height * 0.065f).coerceIn(7f, 13f)
        val maxNumberHeight = (contentHeight * 0.34f).coerceAtLeast(12f)
        val numberText = heatmap.todayReps().toString()
        val preferredNumberSize = (maxNumberHeight / 0.78f).coerceIn(26f, 64f)
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = contentWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 14f,
        )
        val numberBounds = numberPaint.textBounds(numberText)
        val numberHeight = (numberBounds.bottom - numberBounds.top).toFloat()
        val numberTop = contentTop + wordmarkHeight + numberGap
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        val gridTop = (numberTop + numberHeight + gridGap).coerceAtMost(contentBottom - 8f)
        drawFittedGrid(
            canvas = canvas,
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = contentBottom,
            heatmap = heatmap,
            mode = WidgetLayoutMode.STACKED,
            boundsWidth = width,
            boundsHeight = height,
        )
    }

    private fun drawCompactLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val pad = (min(width, height) * 0.085f).coerceIn(11f, 16f)
        val contentLeft = pad
        val contentTop = pad
        val contentRight = width - pad
        val contentBottom = height - pad
        val contentWidth = contentRight - contentLeft
        val contentHeight = contentBottom - contentTop

        val wordmarkSize = (width * 0.085f).coerceIn(9.5f, 13f)
        val wordmarkHeight = drawWordmark(canvas, contentLeft, contentTop, wordmarkSize, fonts)
        val numberGap = (height * 0.035f).coerceIn(3f, 6f)
        val gridGap = (height * 0.05f).coerceIn(4f, 8f)
        val maxNumberHeight = (contentHeight * 0.30f).coerceAtLeast(10f)
        val numberText = heatmap.todayReps().toString()
        val preferredNumberSize = (maxNumberHeight / 0.78f).coerceIn(22f, 48f)
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = contentWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 12f,
        )
        val numberBounds = numberPaint.textBounds(numberText)
        val numberHeight = (numberBounds.bottom - numberBounds.top).toFloat()
        val numberTop = contentTop + wordmarkHeight + numberGap
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        val gridTop = (numberTop + numberHeight + gridGap).coerceAtMost(contentBottom - 8f)
        drawFittedGrid(
            canvas = canvas,
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = contentBottom,
            heatmap = heatmap,
            mode = WidgetLayoutMode.COMPACT,
            boundsWidth = width,
            boundsHeight = height,
        )
    }

    /** Brand wordmark for the left column of the wide layout; vertically centers the block. */
    private fun drawHero(
        canvas: Canvas,
        left: Float,
        top: Float,
        maxWidth: Float,
        maxHeight: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
        mode: WidgetLayoutMode,
    ) {
        val wordmarkSize = when (mode) {
            WidgetLayoutMode.WIDE -> (maxHeight * 0.175f).coerceIn(10.5f, 16f)
            WidgetLayoutMode.STACKED -> (maxWidth * 0.060f).coerceIn(11f, 16f)
            WidgetLayoutMode.COMPACT -> (maxWidth * 0.085f).coerceIn(9.5f, 13f)
        }
        val probePaint = textPaint(fonts.display, wordmarkSize, textPrimary)
        val wordmarkHeight = probePaint.textBounds("watts").let { (it.bottom - it.top).toFloat() }
        val gap = (maxHeight * 0.05f).coerceIn(3f, 7f)
        val availableNumberHeight = (maxHeight - wordmarkHeight - gap).coerceAtLeast(10f)
        val numberText = heatmap.todayReps().toString()
        val preferredNumberSize = when (mode) {
            WidgetLayoutMode.WIDE -> (availableNumberHeight / 0.72f).coerceIn(28f, 60f)
            else -> (availableNumberHeight / 0.78f).coerceIn(24f, 52f)
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = maxWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 14f,
        )
        val numberBounds = numberPaint.textBounds(numberText)
        val numberHeight = (numberBounds.bottom - numberBounds.top).toFloat()
        val blockHeight = wordmarkHeight + gap + numberHeight
        val blockTop = if (mode == WidgetLayoutMode.WIDE) {
            top + ((maxHeight - blockHeight) / 2f).coerceAtLeast(0f)
        } else {
            top
        }
        val wordmarkDrawnHeight = drawWordmark(canvas, left, blockTop, wordmarkSize, fonts)
        val numberTop = blockTop + wordmarkDrawnHeight + gap
        canvas.drawText(numberText, left, numberTop - numberBounds.top, numberPaint)
    }

    /**
     * Draws the lowercase "watts" wordmark with its compact volt up-arrow badge in the dark
     * card palette and returns the rendered glyph height.
     */
    private fun drawWordmark(
        canvas: Canvas,
        left: Float,
        top: Float,
        size: Float,
        fonts: WidgetFonts,
    ): Float {
        val text = "watts"
        val paint = textPaint(fonts.display, size, textPrimary)
        val tracking = -0.055f * size
        val textWidth = trackedTextWidth(text, paint, tracking)
        val bounds = paint.textBounds(text)
        val textHeight = (bounds.bottom - bounds.top).toFloat().coerceAtLeast(size * 0.70f)
        drawTrackedText(
            canvas = canvas,
            text = text,
            x = left,
            baseline = top - bounds.top,
            paint = paint,
            tracking = tracking,
        )
        val badgeSize = size * 0.78f
        val badgeLeft = left + textWidth + size * 0.10f
        val badgeTop = top + (textHeight - badgeSize) / 2f
        val badgeRadius = badgeSize * 0.30f
        canvas.drawRoundRect(
            badgeLeft,
            badgeTop,
            badgeLeft + badgeSize,
            badgeTop + badgeSize,
            badgeRadius,
            badgeRadius,
            fillPaint(volt),
        )
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = ink
            strokeWidth = badgeSize * 0.105f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val centerX = badgeLeft + badgeSize / 2f
        val centerY = badgeTop + badgeSize / 2f
        val arrow = Path().apply {
            moveTo(centerX - badgeSize * 0.20f, centerY + badgeSize * 0.10f)
            lineTo(centerX, centerY - badgeSize * 0.15f)
            lineTo(centerX + badgeSize * 0.20f, centerY + badgeSize * 0.10f)
        }
        canvas.drawPath(arrow, arrowPaint)
        return textHeight
    }

    private fun drawFittedGrid(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        heatmap: PushupHeatmap,
        mode: WidgetLayoutMode,
        boundsWidth: Float,
        boundsHeight: Float,
    ) {
        if (right - left <= 1f || bottom - top <= 1f || heatmap.weeks.isEmpty()) return
        val weekCount = minOf(
            WidgetGeometry.weekCountFor(right - left, bottom - top, mode),
            heatmap.weeks.size,
        )
        val visible = heatmap.recentWeeks(weekCount)
        if (visible.weeks.isEmpty()) return
        val grid = GridGeometry.fit(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            columns = visible.weeks.size,
            rows = visible.rowsCount(),
        )
        drawHeatmapGrid(canvas, visible, grid, boundsWidth, boundsHeight)
    }

    // ---------------------------------------------------------------------------------------------
    // Heatmap + badges
    // ---------------------------------------------------------------------------------------------

    private fun drawHeatmapGrid(
        canvas: Canvas,
        heatmap: PushupHeatmap,
        grid: GridMetrics,
        boundsWidth: Float,
        boundsHeight: Float,
    ) {
        if (heatmap.weeks.isEmpty() || grid.cellSize <= 0f) return
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = (grid.gap * 0.42f).coerceIn(0.5f, 1.4f)
        val ringExpand = grid.gap * 0.22f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
        }
        val corner = grid.cellSize * 0.28f
        val step = grid.cellSize + grid.gap
        for (columnIndex in heatmap.weeks.indices) {
            val days = heatmap.weeks[columnIndex].days
            for (rowIndex in days.indices) {
                val day: HeatmapDay = days[rowIndex]
                val cellLeft = grid.originX + columnIndex * step
                val cellTop = grid.originY + rowIndex * step
                val cellRight = cellLeft + grid.cellSize
                val cellBottom = cellTop + grid.cellSize
                fillPaint.color = when {
                    day.isFuture || day.isBeforeTracking -> futureCell
                    else -> levelColors[day.level.coerceIn(0, levelColors.lastIndex)]
                }
                canvas.drawRoundRect(cellLeft, cellTop, cellRight, cellBottom, corner, corner, fillPaint)
                if (day.isToday) {
                    ringPaint.color = withAlpha(textPrimary, 0.88f)
                    val ringCorner = corner + ringExpand * 0.5f
                    canvas.drawRoundRect(
                        cellLeft - ringExpand,
                        cellTop - ringExpand,
                        cellRight + ringExpand,
                        cellBottom + ringExpand,
                        ringCorner,
                        ringCorner,
                        ringPaint,
                    )
                }
            }
        }
        drawBadges(canvas, heatmap, grid, boundsWidth, boundsHeight)
    }

    /** Milestone emojis sit rotated on the top-right corner of their day cell. */
    private fun drawBadges(
        canvas: Canvas,
        heatmap: PushupHeatmap,
        grid: GridMetrics,
        boundsWidth: Float,
        boundsHeight: Float,
    ) {
        if (heatmap.badges.isEmpty()) return
        val step = grid.cellSize + grid.gap
        val emojiSize = (grid.cellSize * 1.28f).coerceIn(8f, 24f)
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = emojiSize
            typeface = Typeface.DEFAULT
            color = textPrimary
        }
        val margin = max(4f, grid.gap)
        for (badge in heatmap.badges) {
            var column = -1
            var row = -1
            for (weekIndex in heatmap.weeks.indices) {
                val dayIndex = heatmap.weeks[weekIndex].days.indexOfFirst { it.date == badge.date }
                if (dayIndex >= 0) {
                    column = weekIndex
                    row = dayIndex
                    break
                }
            }
            if (column < 0 || row < 0) continue
            val cellLeft = grid.originX + column * step
            val cellTop = grid.originY + row * step
            val textWidth = emojiPaint.measureText(badge.emoji).coerceAtLeast(1f)
            val textBounds = Rect()
            emojiPaint.getTextBounds(badge.emoji, 0, badge.emoji.length, textBounds)
            val textHeight = (textBounds.bottom - textBounds.top).toFloat().takeIf { it > 0f } ?: emojiSize
            val minCenterX = textWidth * 0.5f + margin
            val maxCenterX = (boundsWidth - textWidth * 0.5f - margin).coerceAtLeast(minCenterX)
            val minCenterY = textHeight * 0.5f + margin
            val maxCenterY = (boundsHeight - textHeight * 0.5f - margin).coerceAtLeast(minCenterY)
            val centerX = (cellLeft + grid.cellSize * 0.93f).coerceIn(minCenterX, maxCenterX)
            val centerY = (cellTop + grid.cellSize * 0.07f).coerceIn(minCenterY, maxCenterY)
            canvas.save()
            canvas.rotate(badge.rotationDegrees, centerX, centerY)
            val baseline = centerY - (textBounds.top + textBounds.bottom) / 2f
            canvas.drawText(badge.emoji, centerX - textWidth / 2f, baseline, emojiPaint)
            canvas.restore()
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Shared drawing helpers
    // ---------------------------------------------------------------------------------------------

    private fun PushupHeatmap.rowsCount(): Int = weeks.maxOfOrNull { it.days.size } ?: 7

    private fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    private fun textPaint(typeface: Typeface, size: Float, color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = size
            this.color = color
        }

    private fun Paint.textBounds(text: String): Rect {
        val rect = Rect()
        getTextBounds(text, 0, text.length, rect)
        return rect
    }

    private fun trackedTextWidth(text: String, paint: Paint, tracking: Float): Float {
        if (text.isEmpty()) return 0f
        var width = 0f
        for (index in text.indices) {
            width += paint.measureText(text, index, index + 1)
        }
        if (text.length > 1) width += tracking * (text.length - 1)
        return width
    }

    private fun drawTrackedText(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        paint: Paint,
        tracking: Float,
    ) {
        var cursor = x
        for (index in text.indices) {
            val end = index + 1
            canvas.drawText(text, index, end, cursor, baseline, paint)
            cursor += paint.measureText(text, index, end) + tracking
        }
    }

    private fun fitTextSize(
        text: String,
        paint: Paint,
        maxWidth: Float,
        preferredSize: Float,
        minimumSize: Float,
    ): Float {
        if (maxWidth <= 0f) return minimumSize
        paint.textSize = preferredSize
        val measured = paint.measureText(text)
        if (measured <= 0f || measured <= maxWidth) return preferredSize
        val fitted = preferredSize * maxWidth / measured
        return fitted.coerceIn(minimumSize, preferredSize)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val alphaInt = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        return (color and 0x00FFFFFF) or (alphaInt shl 24)
    }

    private data class WidgetFonts(
        val display: Typeface,
        val medium: Typeface,
        val monoMedium: Typeface,
        val monoBold: Typeface,
    ) {
        companion object {
            fun load(context: Context): WidgetFonts {
                val sansBold = Typeface.create("sans-serif", Typeface.BOLD)
                val sansMedium = Typeface.create("sans-serif", Typeface.NORMAL)
                val mono = Typeface.MONOSPACE
                val monoBold = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                return WidgetFonts(
                    display = loadFont(context, R.font.plus_jakarta_sans_800, sansBold),
                    medium = loadFont(context, R.font.plus_jakarta_sans_500, sansMedium),
                    monoMedium = loadFont(context, R.font.jetbrains_mono_500, mono),
                    monoBold = loadFont(context, R.font.jetbrains_mono_700, monoBold),
                )
            }

            private fun loadFont(context: Context, resId: Int, fallback: Typeface): Typeface =
                runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: fallback
        }
    }
}
