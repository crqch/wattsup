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
 * Draws the push-up heatmap widget onto a Canvas-backed Bitmap using the app's ink / paper /
 * volt palette and bundled fonts. Everything is drawn in dp coordinates so the same code scales
 * cleanly across densities and widget sizes.
 *
 * The bitmap is rendered at the widget's current dp bounds (from the launcher options) and the
 * layout ImageView uses `fitCenter`, so the launcher never has to stretch the bitmap into a
 * different aspect ratio. Each layout mode picks a responsive window of recent weeks with square
 * cells sized to fill the available area instead of squeezing all 15 weeks into tiny pills.
 */
object PushupHeatmapRenderer {
    private const val MAX_BITMAP_PIXELS = 1_200_000f

    private val ink = 0xFF0C0D0B.toInt()
    private val paper = 0xFFF4F3EE.toInt()
    private val textPrimary = 0xFFF9F9F5.toInt()
    private val muted = 0xFF9DA096.toInt()
    private val faint = 0xFF62665C.toInt()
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
        val padV = (height * 0.13f).coerceIn(11f, 18f)
        val contentLeft = padH
        val contentTop = padV
        val contentRight = width - padH
        val contentBottom = height - padV
        val contentWidth = contentRight - contentLeft
        val contentHeight = contentBottom - contentTop
        val columnGap = (contentWidth * 0.06f).coerceIn(10f, 18f)
        val heroWidth = (contentWidth * 0.38f).coerceIn(64f, contentWidth * 0.44f)
        val gridLeft = contentLeft + heroWidth + columnGap
        val gridWidthAvailable = contentRight - gridLeft
        if (gridWidthAvailable <= 4f) {
            drawWideHero(canvas, contentLeft, contentTop, heroWidth, contentHeight, heatmap, fonts)
            return
        }

        drawWideHero(canvas, contentLeft, contentTop, heroWidth, contentHeight, heatmap, fonts)

        val captionSize = (width * 0.025f).coerceIn(6.4f, 8.2f)
        val captionGap = (height * 0.045f).coerceIn(4f, 6f)
        val captionSampleBounds = textPaint(fonts.monoMedium, captionSize, muted).textBounds("00 ACTIVE DAYS")
        val captionHeight = (captionSampleBounds.bottom - captionSampleBounds.top).toFloat()
        val gridBottom = contentBottom - captionHeight - captionGap
        val gridHeightAvailable = gridBottom - contentTop
        if (gridHeightAvailable < 8f) return

        val weekCount = minOf(
            WidgetGeometry.weekCountFor(gridWidthAvailable, gridHeightAvailable, WidgetLayoutMode.WIDE),
            heatmap.weeks.size,
        )
        val visible = heatmap.recentWeeks(weekCount)
        if (visible.weeks.isEmpty()) return
        val grid = GridGeometry.fit(
            left = gridLeft,
            top = contentTop,
            right = contentRight,
            bottom = gridBottom,
            columns = visible.weeks.size,
            rows = visible.rowsCount(),
        )
        drawHeatmapGrid(canvas, visible, grid, width, height)
        if (grid.cellSize <= 0f) return

        val captionText = captionFor(visible)
        val callToAction = visible.activeDays == 0
        val captionPaint = textPaint(
            typeface = if (callToAction) fonts.monoBold else fonts.monoMedium,
            size = captionSize,
            color = if (callToAction) volt else muted,
        )
        var captionTracking = captionSize * 0.11f
        fitTrackedCaption(captionText, captionPaint, captionTracking, gridWidthAvailable)
        captionTracking = captionPaint.textSize * 0.11f
        val captionBounds = captionPaint.textBounds(captionText)
        val captionWidth = trackedTextWidth(captionText, captionPaint, captionTracking)
        val captionTop = grid.originY + grid.gridHeight + captionGap
        val captionX = grid.originX.coerceAtMost((contentRight - captionWidth).coerceAtLeast(contentLeft))
        drawTrackedText(
            canvas = canvas,
            text = captionText,
            x = captionX,
            baseline = captionTop - captionBounds.top,
            paint = captionPaint,
            tracking = captionTracking,
        )
    }

    private fun drawWideHero(
        canvas: Canvas,
        left: Float,
        top: Float,
        maxWidth: Float,
        maxHeight: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val labelSize = (maxHeight * 0.10f).coerceIn(8f, 10.5f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.16f
        val labelBounds = labelPaint.textBounds(labelText)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()

        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val preferredNumberSize = (maxHeight * 0.58f).coerceIn(32f, 54f)
        val suffixSize = (preferredNumberSize * 0.23f).coerceIn(8f, 12f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.07f
        var showSuffix = true
        var maxNumberWidth = maxWidth - suffixWidth - suffixGap
        if (maxNumberWidth < maxWidth * 0.45f) {
            showSuffix = false
            maxNumberWidth = maxWidth
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = maxNumberWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 12f,
        )
        val numberWidth = numberPaint.measureText(numberText)
        val numberBounds = numberPaint.textBounds(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)
        val numberBlockHeight = (max(numberBounds.bottom, suffixBounds.bottom) - numberBounds.top).toFloat()

        val streakActive = heatmap.currentStreak > 0
        val pillTextSize = (labelSize * 0.88f).coerceIn(6.8f, 9f)
        val pill = measurePill(
            text = "STREAK ${heatmap.currentStreak}D",
            fonts = fonts,
            requestedSize = pillTextSize,
            active = streakActive,
            maxWidth = maxWidth,
        )

        val labelGap = (preferredNumberSize * 0.045f).coerceIn(1.5f, 3.5f)
        val pillGap = (preferredNumberSize * 0.15f).coerceIn(4f, 8f)
        val blockHeight = labelHeight + labelGap + numberBlockHeight + pillGap + pill.height
        val blockTop = top + ((maxHeight - blockHeight) / 2f).coerceAtLeast(0f)

        val labelBottom = drawLabel(
            canvas = canvas,
            left = left,
            top = blockTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
        )
        val numberTop = labelBottom + labelGap
        val baseline = numberTop - numberBounds.top
        canvas.drawText(numberText, left, baseline, numberPaint)
        if (showSuffix) {
            canvas.drawText(suffixText, left + numberWidth + suffixGap, baseline, suffixPaint)
        }
        val pillTop = numberTop + numberBlockHeight + pillGap
        drawPill(canvas, left, pillTop, pill)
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

        val labelSize = (width * 0.032f).coerceIn(8f, 10.5f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.16f
        val labelBounds = labelPaint.textBounds(labelText)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()
        val labelWidth = trackedTextWidth(labelText, labelPaint, labelTracking)

        val streakActive = heatmap.currentStreak > 0
        val pillTextSize = (labelSize * 0.86f).coerceIn(7f, 9.2f)
        val maxPillWidth = (contentWidth - labelWidth - 10f).coerceAtLeast(0f)
        val pill = if (maxPillWidth > 20f) {
            measurePill(
                text = "STREAK ${heatmap.currentStreak}D",
                fonts = fonts,
                requestedSize = pillTextSize,
                active = streakActive,
                maxWidth = maxPillWidth,
            )
        } else {
            null
        }
        val heroMaxWidth = if (pill != null) {
            (contentWidth - pill.width - 10f).coerceAtLeast(40f)
        } else {
            contentWidth
        }

        val labelBottom = drawLabel(
            canvas = canvas,
            left = contentLeft,
            top = contentTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
        )
        if (pill != null) {
            drawPill(canvas, contentRight - pill.width, contentTop, pill)
        }

        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val preferredNumberSize = minOf(width * 0.155f, height * 0.25f).coerceIn(30f, 54f)
        val suffixSize = (preferredNumberSize * 0.23f).coerceIn(8f, 12f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.07f
        var showSuffix = true
        var maxNumberWidth = heroMaxWidth - suffixWidth - suffixGap
        if (maxNumberWidth < heroMaxWidth * 0.45f) {
            showSuffix = false
            maxNumberWidth = heroMaxWidth
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = maxNumberWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 13f,
        )
        val numberBounds = numberPaint.textBounds(numberText)
        val numberWidth = numberPaint.measureText(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)
        val numberBlockHeight = (max(numberBounds.bottom, suffixBounds.bottom) - numberBounds.top).toFloat()

        val numberTop = labelBottom + (preferredNumberSize * 0.05f).coerceAtLeast(2f)
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        if (showSuffix) {
            canvas.drawText(suffixText, contentLeft + numberWidth + suffixGap, numberBaseline, suffixPaint)
        }
        val numberBottom = numberTop + numberBlockHeight
        val headerBottom = max(numberBottom, pill?.let { contentTop + it.height } ?: contentTop)

        val captionSize = (width * 0.026f).coerceIn(6.8f, 8.4f)
        val captionGap = (height * 0.04f).coerceIn(5f, 8f)
        val captionSampleBounds = textPaint(fonts.monoMedium, captionSize, muted).textBounds("00 ACTIVE DAYS")
        val captionHeight = (captionSampleBounds.bottom - captionSampleBounds.top).toFloat()
        val gridTop = headerBottom + (height * 0.055f).coerceIn(8f, 14f)
        val gridBottom = contentBottom - captionHeight - captionGap
        if (gridBottom - gridTop < 8f) return

        val weekCount = minOf(
            WidgetGeometry.weekCountFor(contentWidth, gridBottom - gridTop, WidgetLayoutMode.STACKED),
            heatmap.weeks.size,
        )
        val visible = heatmap.recentWeeks(weekCount)
        if (visible.weeks.isEmpty()) return
        val grid = GridGeometry.fit(
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = gridBottom,
            columns = visible.weeks.size,
            rows = visible.rowsCount(),
        )
        drawHeatmapGrid(canvas, visible, grid, width, height)
        if (grid.cellSize <= 0f) return

        val captionText = captionFor(visible)
        val callToAction = visible.activeDays == 0
        val captionPaint = textPaint(
            typeface = if (callToAction) fonts.monoBold else fonts.monoMedium,
            size = captionSize,
            color = if (callToAction) volt else muted,
        )
        var captionTracking = captionSize * 0.11f
        fitTrackedCaption(captionText, captionPaint, captionTracking, contentWidth)
        captionTracking = captionPaint.textSize * 0.11f
        val captionBounds = captionPaint.textBounds(captionText)
        val captionWidth = trackedTextWidth(captionText, captionPaint, captionTracking)
        val captionTop = grid.originY + grid.gridHeight + captionGap
        val captionX = grid.originX.coerceAtMost((contentRight - captionWidth).coerceAtLeast(contentLeft))
        drawTrackedText(
            canvas = canvas,
            text = captionText,
            x = captionX,
            baseline = captionTop - captionBounds.top,
            paint = captionPaint,
            tracking = captionTracking,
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

        val labelSize = (width * 0.055f).coerceIn(6.8f, 9f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.14f
        val labelBounds = labelPaint.textBounds(labelText)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()
        val labelWidth = trackedTextWidth(labelText, labelPaint, labelTracking)

        // Streak sits cleanly on the eyebrow row; no dot, no extra card chrome.
        val streakActive = heatmap.currentStreak > 0
        var streakText = "STREAK ${heatmap.currentStreak}D"
        val streakPaint = textPaint(
            typeface = if (streakActive) fonts.monoBold else fonts.monoMedium,
            size = labelSize,
            color = if (streakActive) volt else faint,
        )
        var streakTracking = labelSize * 0.10f
        val availableStreak = (contentWidth - labelWidth - 8f).coerceAtLeast(0f)
        var streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
        if (streakWidth > availableStreak && streakWidth > 0f && availableStreak > 0f) {
            val factor = (availableStreak / streakWidth).coerceIn(0.45f, 1f)
            streakPaint.textSize = labelSize * factor
            streakTracking = streakPaint.textSize * 0.10f
            streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
        }
        if (streakWidth > availableStreak + 0.5f) {
            streakText = "${heatmap.currentStreak}D"
            streakPaint.textSize = labelSize
            streakTracking = labelSize * 0.10f
            streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
            if (streakWidth > availableStreak && streakWidth > 0f && availableStreak > 0f) {
                val factor = (availableStreak / streakWidth).coerceIn(0.45f, 1f)
                streakPaint.textSize = labelSize * factor
                streakTracking = streakPaint.textSize * 0.10f
                streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
            }
        }
        val streakBounds = streakPaint.textBounds(streakText)
        val streakHeight = (streakBounds.bottom - streakBounds.top).toFloat()

        drawLabel(
            canvas = canvas,
            left = contentLeft,
            top = contentTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
        )
        if (streakWidth <= contentWidth - labelWidth - 2f) {
            val streakTop = contentTop + (labelHeight - streakHeight) / 2f
            drawTrackedText(
                canvas = canvas,
                text = streakText,
                x = contentRight - streakWidth,
                baseline = streakTop - streakBounds.top,
                paint = streakPaint,
                tracking = streakTracking,
            )
        }
        val topRowBottom = contentTop + max(labelHeight, streakHeight)

        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val preferredNumberSize = (min(width, height) * 0.31f).coerceIn(30f, 46f)
        val suffixSize = (preferredNumberSize * 0.22f).coerceIn(7.5f, 10f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.07f
        var showSuffix = true
        var maxNumberWidth = contentWidth - suffixWidth - suffixGap
        if (maxNumberWidth < contentWidth * 0.42f) {
            showSuffix = false
            maxNumberWidth = contentWidth
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(
            text = numberText,
            paint = numberPaint,
            maxWidth = maxNumberWidth.coerceAtLeast(12f),
            preferredSize = preferredNumberSize,
            minimumSize = 12f,
        )
        val numberBounds = numberPaint.textBounds(numberText)
        val numberWidth = numberPaint.measureText(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)
        val numberBlockHeight = (max(numberBounds.bottom, suffixBounds.bottom) - numberBounds.top).toFloat()

        val numberTop = topRowBottom + (preferredNumberSize * 0.04f).coerceAtLeast(1f)
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        if (showSuffix) {
            canvas.drawText(suffixText, contentLeft + numberWidth + suffixGap, numberBaseline, suffixPaint)
        }
        val numberBottom = numberTop + numberBlockHeight

        val gridTop = numberBottom + (height * 0.035f).coerceIn(4f, 7f)
        if (contentBottom - gridTop < 8f) return
        val weekCount = minOf(
            WidgetGeometry.weekCountFor(contentWidth, contentBottom - gridTop, WidgetLayoutMode.COMPACT),
            heatmap.weeks.size,
        )
        val visible = heatmap.recentWeeks(weekCount)
        if (visible.weeks.isEmpty()) return
        val grid = GridGeometry.fit(
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = contentBottom,
            columns = visible.weeks.size,
            rows = visible.rowsCount(),
        )
        drawHeatmapGrid(canvas, visible, grid, width, height)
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

    private fun captionFor(heatmap: PushupHeatmap): String {
        val activeDays = heatmap.activeDays
        return when {
            activeDays <= 0 -> "START TODAY"
            activeDays == 1 -> "1 ACTIVE DAY"
            else -> "$activeDays ACTIVE DAYS"
        }
    }

    private fun drawLabel(
        canvas: Canvas,
        left: Float,
        top: Float,
        text: String,
        paint: Paint,
        tracking: Float,
    ): Float {
        val bounds = paint.textBounds(text)
        val baseline = top - bounds.top
        drawTrackedText(canvas, text, left, baseline, paint, tracking)
        return top + (bounds.bottom - bounds.top)
    }

    private fun fitTrackedCaption(
        text: String,
        paint: Paint,
        tracking: Float,
        maxWidth: Float,
    ) {
        val rawWidth = trackedTextWidth(text, paint, tracking)
        if (rawWidth > maxWidth && rawWidth > 0f && maxWidth > 0f) {
            val factor = (maxWidth / rawWidth).coerceAtLeast(0.55f)
            paint.textSize *= factor
        }
    }

    private data class PillMetrics(
        val paint: Paint,
        val text: String,
        val tracking: Float,
        val textWidth: Float,
        val bounds: Rect,
        val padV: Float,
        val width: Float,
        val height: Float,
        val active: Boolean,
    )

    private fun measurePill(
        text: String,
        fonts: WidgetFonts,
        requestedSize: Float,
        active: Boolean,
        maxWidth: Float,
    ): PillMetrics {
        val paint = textPaint(
            typeface = if (active) fonts.monoBold else fonts.monoMedium,
            size = requestedSize,
            color = if (active) volt else muted,
        )
        var size = requestedSize
        var tracking = size * 0.10f
        var textWidth = trackedTextWidth(text, paint, tracking)
        val maxTextWidth = (maxWidth - size * 0.82f * 2f).coerceAtLeast(1f)
        if (textWidth > maxTextWidth && textWidth > 0f) {
            size *= (maxTextWidth / textWidth).coerceAtLeast(0.45f)
            paint.textSize = size
            tracking = size * 0.10f
            textWidth = trackedTextWidth(text, paint, tracking)
        }
        val padH = size * 0.82f
        val padV = size * 0.56f
        val bounds = paint.textBounds(text)
        val textHeight = (bounds.bottom - bounds.top).toFloat()
        return PillMetrics(
            paint = paint,
            text = text,
            tracking = tracking,
            textWidth = textWidth,
            bounds = bounds,
            padV = padV,
            width = min(maxWidth, textWidth + padH * 2f),
            height = textHeight + padV * 2f,
            active = active,
        )
    }

    private fun drawPill(canvas: Canvas, left: Float, top: Float, pill: PillMetrics) {
        val backgroundPaint = fillPaint(
            if (pill.active) withAlpha(volt, 0.15f) else withAlpha(paper, 0.07f),
        )
        val radius = pill.height / 2f
        canvas.drawRoundRect(
            left,
            top,
            left + pill.width,
            top + pill.height,
            radius,
            radius,
            backgroundPaint,
        )
        val baseline = top + pill.padV - pill.bounds.top
        val textLeft = left + (pill.width - pill.textWidth) / 2f
        drawTrackedText(canvas, pill.text, textLeft, baseline, pill.paint, pill.tracking)
    }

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
