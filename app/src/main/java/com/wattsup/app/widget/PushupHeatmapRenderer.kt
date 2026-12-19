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

internal fun PushupHeatmap.todayReps(): Int =
    weeks.asSequence()
        .flatMap { it.days.asSequence() }
        .firstOrNull { it.isToday }
        ?.reps
        ?: 0

/**
 * Draws the push-up heatmap widget onto a Canvas-backed Bitmap using the app's ink / paper /
 * volt palette and bundled fonts. Everything is drawn in dp coordinates so the same code scales
 * cleanly across densities and widget sizes.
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
        val inset = 1.5f
        val radius = min(22f, min(width, height) * 0.22f).coerceAtLeast(12f)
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
        val glowCenterX = width * 0.86f
        val glowCenterY = height * 0.02f
        val glowRadius = max(width * 0.62f, height * 1.2f)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                glowCenterX,
                glowCenterY,
                glowRadius,
                intArrayOf(withAlpha(volt, 0.22f), withAlpha(volt, 0.06f), Color.TRANSPARENT),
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

    private fun drawWideLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val padH = (width * 0.064f).coerceIn(13f, 20f)
        val padV = (height * 0.115f).coerceIn(10f, 18f)
        val contentLeft = padH
        val contentTop = padV
        val contentRight = width - padH
        val contentBottom = height - padV
        val contentWidth = contentRight - contentLeft
        val contentHeight = contentBottom - contentTop
        val columnGap = (contentWidth * 0.045f).coerceIn(8f, 16f)
        val heroWidth = min(max(contentWidth * 0.37f, 58f), contentWidth * 0.44f)
        val gridLeft = contentLeft + heroWidth + columnGap

        drawWideHero(
            canvas = canvas,
            left = contentLeft,
            top = contentTop,
            maxWidth = heroWidth,
            maxHeight = contentHeight,
            heatmap = heatmap,
            fonts = fonts,
        )

        val gridWidthAvailable = contentRight - gridLeft
        val callToAction = heatmap.activeDays == 0
        val longCaption = gridWidthAvailable >= 96f
        val captionText = when {
            callToAction -> "START TODAY"
            longCaption -> "${heatmap.activeDays} ACTIVE · ${heatmap.weeks.size} WEEKS"
            else -> "${heatmap.activeDays} ACTIVE"
        }
        var captionSize = (width * 0.0265f).coerceIn(6.4f, 8.2f)
        val captionPaint = textPaint(
            typeface = if (callToAction) fonts.monoBold else fonts.monoMedium,
            size = captionSize,
            color = if (callToAction) volt else muted,
        )
        var captionTracking = captionSize * 0.11f
        val rawCaptionWidth = trackedTextWidth(captionText, captionPaint, captionTracking)
        if (rawCaptionWidth > gridWidthAvailable && rawCaptionWidth > 0f && gridWidthAvailable > 0f) {
            val factor = (gridWidthAvailable / rawCaptionWidth).coerceAtLeast(0.55f)
            captionSize *= factor
            captionPaint.textSize = captionSize
            captionTracking = captionSize * 0.11f
        }
        val captionBounds = captionPaint.textBounds(captionText)
        val captionHeight = (captionBounds.bottom - captionBounds.top).toFloat()
        val captionGap = (height * 0.045f).coerceIn(3.5f, 6f)

        val columns = heatmap.weeks.size
        val rows = heatmap.rowsCount()
        val grid = GridGeometry.fit(
            left = gridLeft,
            top = contentTop,
            right = contentRight,
            bottom = contentBottom - captionHeight - captionGap,
            columns = columns,
            rows = rows,
        )
        drawHeatmapGrid(canvas, heatmap, grid, width, height)
        if (grid.cellSize > 0f) {
            val captionTop = grid.originY + grid.gridHeight + captionGap
            drawTrackedText(
                canvas = canvas,
                text = captionText,
                x = grid.originX,
                baseline = captionTop - captionBounds.top,
                paint = captionPaint,
                tracking = captionTracking,
            )
        }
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
        val labelSize = (maxHeight * 0.088f + 1.5f).coerceIn(7.5f, 10f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.16f
        val labelBounds = labelPaint.textBounds(labelText)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()
        val dotDiameter = labelSize * 0.62f
        val dotGap = labelSize * 0.42f
        val dotPaint = fillPaint(volt)

        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val preferredNumberSize = (maxHeight * 0.60f).coerceIn(28f, 58f)
        val suffixSize = (preferredNumberSize * 0.22f).coerceIn(8f, 11.5f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.07f
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        val maxNumberWidth = (maxWidth - suffixWidth - suffixGap).coerceAtLeast(16f)
        numberPaint.textSize = fitTextSize(numberText, numberPaint, maxNumberWidth, preferredNumberSize, 12f)
        val numberWidth = numberPaint.measureText(numberText)
        val numberBounds = numberPaint.textBounds(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)
        val lineBottom = max(numberBounds.bottom, suffixBounds.bottom)

        val streakActive = heatmap.currentStreak > 0
        val pillTextSize = (labelSize * 0.88f).coerceIn(6.8f, 9f)
        val pill = measurePill(
            text = "STREAK ${heatmap.currentStreak}D",
            fonts = fonts,
            requestedSize = pillTextSize,
            active = streakActive,
            maxWidth = maxWidth,
        )

        val labelGap = (preferredNumberSize * 0.06f).coerceAtLeast(1.5f)
        val numberHeight = (-numberBounds.top + lineBottom).toFloat()
        val pillGap = (preferredNumberSize * 0.13f).coerceIn(4f, 7.5f)
        val blockHeight = labelHeight + labelGap + numberHeight + pillGap + pill.height
        val blockTop = top + ((maxHeight - blockHeight) / 2f).coerceAtLeast(0f)

        val labelBottom = drawEyebrowLabel(
            canvas = canvas,
            left = left,
            top = blockTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
            dotDiameter = dotDiameter,
            dotGap = dotGap,
            dotPaint = dotPaint,
            dotColor = volt,
        )
        val numberTop = labelBottom + labelGap
        val baseline = numberTop - numberBounds.top
        canvas.drawText(numberText, left, baseline, numberPaint)
        canvas.drawText(suffixText, left + numberWidth + suffixGap, baseline, suffixPaint)

        val pillTop = numberTop + numberHeight + pillGap
        drawPill(canvas, left, pillTop, pill)
    }

    private fun drawStackedLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val padH = (width * 0.066f).coerceIn(14f, 22f)
        val padV = (height * 0.085f).coerceIn(13f, 20f)
        val contentLeft = padH
        val contentTop = padV
        val contentRight = width - padH
        val contentBottom = height - padV
        val contentWidth = contentRight - contentLeft

        // Right-side stat columns.
        val statLabelSize = (width * 0.027f).coerceIn(6.4f, 8f)
        val statValueSize = (width * 0.062f).coerceIn(12f, 17f)
        val statLabelTracking = statLabelSize * 0.14f
        val statLabelPaint = textPaint(fonts.monoMedium, statLabelSize, muted)
        val statValuePaint = textPaint(fonts.display, statValueSize, textPrimary)
        val streakLabel = "STREAK"
        val streakValue = "${heatmap.currentStreak}D"
        val activeLabel = "ACTIVE"
        val activeValue = "${heatmap.activeDays}D"
        val streakColumnWidth = max(
            trackedTextWidth(streakLabel, statLabelPaint, statLabelTracking),
            statValuePaint.measureText(streakValue),
        )
        val activeColumnWidth = max(
            trackedTextWidth(activeLabel, statLabelPaint, statLabelTracking),
            statValuePaint.measureText(activeValue),
        )
        val statGap = (width * 0.055f).coerceIn(10f, 16f)
        val heroStatGap = (width * 0.05f).coerceIn(10f, 16f)
        val includeActive = contentWidth - heroStatGap - (streakColumnWidth + statGap + activeColumnWidth) >= 72f
        val statsWidth = if (includeActive) streakColumnWidth + statGap + activeColumnWidth else streakColumnWidth
        val heroMaxWidth = (contentWidth - heroStatGap - statsWidth).coerceAtLeast(40f)

        // Left-side hero: eyebrow + big today count + small "reps" suffix.
        val labelSize = (width * 0.036f).coerceIn(7.8f, 10.5f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.16f
        val dotDiameter = labelSize * 0.62f
        val dotGap = labelSize * 0.42f
        val dotPaint = fillPaint(volt)

        val preferredNumberSize = minOf(width * 0.165f, height * 0.24f).coerceIn(28f, 52f)
        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val suffixSize = (preferredNumberSize * 0.24f).coerceIn(8f, 12f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.07f
        var showSuffix = true
        var maxNumberWidth = heroMaxWidth - suffixWidth - suffixGap
        if (maxNumberWidth < 34f) {
            showSuffix = false
            maxNumberWidth = heroMaxWidth
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(numberText, numberPaint, maxNumberWidth, preferredNumberSize, 13f)
        val numberBounds = numberPaint.textBounds(numberText)
        val numberWidth = numberPaint.measureText(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)

        val labelBottom = drawEyebrowLabel(
            canvas = canvas,
            left = contentLeft,
            top = contentTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
            dotDiameter = dotDiameter,
            dotGap = dotGap,
            dotPaint = dotPaint,
            dotColor = volt,
        )
        val numberTop = labelBottom + (preferredNumberSize * 0.06f).coerceAtLeast(4f)
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        if (showSuffix) {
            canvas.drawText(suffixText, contentLeft + numberWidth + suffixGap, numberBaseline, suffixPaint)
        }
        val heroBottom = numberBaseline + max(numberBounds.bottom, if (showSuffix) suffixBounds.bottom else numberBounds.bottom)

        // Draw stats right-to-left, top-aligned with the eyebrow.
        val statValueGap = statLabelSize * 0.36f
        var statsBottom = contentTop
        val activeColumnRight = contentRight
        if (includeActive) {
            statsBottom = max(
                statsBottom,
                drawStatColumn(
                    canvas = canvas,
                    right = activeColumnRight,
                    top = contentTop,
                    label = activeLabel,
                    value = activeValue,
                    labelPaint = statLabelPaint,
                    labelTracking = statLabelTracking,
                    valuePaint = statValuePaint,
                    valueGap = statValueGap,
                ),
            )
        }
        val streakColumnRight = if (includeActive) activeColumnRight - activeColumnWidth - statGap else contentRight
        statsBottom = max(
            statsBottom,
            drawStatColumn(
                canvas = canvas,
                right = streakColumnRight,
                top = contentTop,
                label = streakLabel,
                value = streakValue,
                labelPaint = statLabelPaint,
                labelTracking = statLabelTracking,
                valuePaint = statValuePaint,
                valueGap = statValueGap,
            ),
        )

        val headerGap = (height * 0.06f).coerceIn(8f, 14f)
        val gridTop = max(heroBottom, statsBottom) + headerGap
        if (gridTop >= contentBottom - 8f) return
        val grid = GridGeometry.fit(
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = contentBottom,
            columns = heatmap.weeks.size,
            rows = heatmap.rowsCount(),
        )
        drawHeatmapGrid(canvas, heatmap, grid, width, height)
    }

    private fun drawCompactLayout(
        canvas: Canvas,
        width: Float,
        height: Float,
        heatmap: PushupHeatmap,
        fonts: WidgetFonts,
    ) {
        val pad = (min(width, height) * 0.09f).coerceIn(9f, 14f)
        val contentLeft = pad
        val contentTop = pad
        val contentRight = width - pad
        val contentBottom = height - pad
        val contentWidth = contentRight - contentLeft

        val labelSize = (width * 0.062f).coerceIn(6.2f, 8.5f)
        val labelText = "TODAY"
        val labelPaint = textPaint(fonts.monoMedium, labelSize, muted)
        val labelTracking = labelSize * 0.14f
        val labelBounds = labelPaint.textBounds(labelText)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()
        val dotDiameter = labelSize * 0.62f
        val dotGap = labelSize * 0.40f
        val dotPaint = fillPaint(volt)

        val labelBottom = drawEyebrowLabel(
            canvas = canvas,
            left = contentLeft,
            top = contentTop,
            text = labelText,
            paint = labelPaint,
            tracking = labelTracking,
            dotDiameter = dotDiameter,
            dotGap = dotGap,
            dotPaint = dotPaint,
            dotColor = volt,
        )

        // Streak indicator on the top-right of the eyebrow row.
        val streakActive = heatmap.currentStreak > 0
        val streakText = "STREAK ${heatmap.currentStreak}D"
        val streakPaint = textPaint(
            typeface = if (streakActive) fonts.monoBold else fonts.monoMedium,
            size = labelSize,
            color = if (streakActive) volt else faint,
        )
        var streakTracking = labelSize * 0.10f
        var streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
        val labelWidth = dotDiameter + dotGap + trackedTextWidth(labelText, labelPaint, labelTracking)
        val maxStreakWidth = contentWidth - labelWidth - 6f
        if (maxStreakWidth > 4f && streakWidth > maxStreakWidth) {
            val factor = (maxStreakWidth / streakWidth).coerceAtLeast(0.5f)
            streakPaint.textSize = labelSize * factor
            streakTracking = streakPaint.textSize * 0.10f
            streakWidth = trackedTextWidth(streakText, streakPaint, streakTracking)
        }
        val streakBounds = streakPaint.textBounds(streakText)
        val streakHeight = (streakBounds.bottom - streakBounds.top).toFloat()
        val streakTop = contentTop + (labelHeight - streakHeight) / 2f
        if (streakWidth <= contentWidth - labelWidth - 2f) {
            drawTrackedText(
                canvas = canvas,
                text = streakText,
                x = contentRight - streakWidth,
                baseline = streakTop - streakBounds.top,
                paint = streakPaint,
                tracking = streakTracking,
            )
        }

        val numberText = heatmap.todayReps().toString()
        val suffixText = "reps"
        val preferredNumberSize = (min(width, height) * 0.36f).coerceIn(26f, 40f)
        val suffixSize = (preferredNumberSize * 0.22f).coerceIn(7f, 9.5f)
        val suffixPaint = textPaint(fonts.medium, suffixSize, muted)
        val suffixWidth = suffixPaint.measureText(suffixText)
        val suffixGap = preferredNumberSize * 0.08f
        var maxNumberWidth = contentWidth - suffixWidth - suffixGap
        var showSuffix = true
        if (maxNumberWidth < contentWidth * 0.45f) {
            showSuffix = false
            maxNumberWidth = contentWidth
        }
        val numberPaint = textPaint(fonts.display, preferredNumberSize, textPrimary)
        numberPaint.textSize = fitTextSize(numberText, numberPaint, maxNumberWidth, preferredNumberSize, 12f)
        val numberBounds = numberPaint.textBounds(numberText)
        val numberWidth = numberPaint.measureText(numberText)
        val suffixBounds = suffixPaint.textBounds(suffixText)

        val numberTop = labelBottom + (preferredNumberSize * 0.06f).coerceAtLeast(1f)
        val numberBaseline = numberTop - numberBounds.top
        canvas.drawText(numberText, contentLeft, numberBaseline, numberPaint)
        if (showSuffix) {
            canvas.drawText(suffixText, contentLeft + numberWidth + suffixGap, numberBaseline, suffixPaint)
        }
        val numberBottom = numberBaseline + max(numberBounds.bottom, if (showSuffix) suffixBounds.bottom else numberBounds.bottom)

        val gridTop = numberBottom + (height * 0.04f).coerceIn(3.5f, 6f)
        if (contentBottom - gridTop < 8f) return
        val grid = GridGeometry.fit(
            left = contentLeft,
            top = gridTop,
            right = contentRight,
            bottom = contentBottom,
            columns = heatmap.weeks.size,
            rows = heatmap.rowsCount(),
        )
        drawHeatmapGrid(canvas, heatmap, grid, width, height)
    }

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
        val emojiSize = (grid.cellSize * 1.4f).coerceAtLeast(9f)
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = emojiSize
            typeface = Typeface.DEFAULT
            color = textPrimary
        }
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
            val margin = 2f
            val centerX = (cellLeft + grid.cellSize - grid.cellSize * 0.06f)
                .coerceIn(textWidth * 0.5f + margin, (boundsWidth - textWidth * 0.5f - margin).coerceAtLeast(textWidth * 0.5f + margin))
            val centerY = (cellTop + grid.cellSize * 0.06f)
                .coerceIn(textHeight * 0.5f + margin, (boundsHeight - textHeight * 0.5f - margin).coerceAtLeast(textHeight * 0.5f + margin))
            canvas.save()
            canvas.rotate(badge.rotationDegrees, centerX, centerY)
            val baseline = centerY - (textBounds.top + textBounds.bottom) / 2f
            canvas.drawText(badge.emoji, centerX - textWidth / 2f, baseline, emojiPaint)
            canvas.restore()
        }
    }

    private fun drawEyebrowLabel(
        canvas: Canvas,
        left: Float,
        top: Float,
        text: String,
        paint: Paint,
        tracking: Float,
        dotDiameter: Float,
        dotGap: Float,
        dotPaint: Paint,
        dotColor: Int,
    ): Float {
        val bounds = paint.textBounds(text)
        val baseline = top - bounds.top
        if (dotDiameter > 0f) {
            dotPaint.color = dotColor
            canvas.drawCircle(
                left + dotDiameter / 2f,
                baseline + bounds.exactCenterY(),
                dotDiameter / 2f,
                dotPaint,
            )
        }
        val textLeft = if (dotDiameter > 0f) left + dotDiameter + dotGap else left
        drawTrackedText(canvas, text, textLeft, baseline, paint, tracking)
        return top + (bounds.bottom - bounds.top)
    }

    private fun drawStatColumn(
        canvas: Canvas,
        right: Float,
        top: Float,
        label: String,
        value: String,
        labelPaint: Paint,
        labelTracking: Float,
        valuePaint: Paint,
        valueGap: Float,
    ): Float {
        val labelBounds = labelPaint.textBounds(label)
        val labelHeight = (labelBounds.bottom - labelBounds.top).toFloat()
        val labelWidth = trackedTextWidth(label, labelPaint, labelTracking)
        drawTrackedText(canvas, label, right - labelWidth, top - labelBounds.top, labelPaint, labelTracking)
        val valueTop = top + labelHeight + valueGap
        val valueBounds = valuePaint.textBounds(value)
        val valueWidth = valuePaint.measureText(value)
        canvas.drawText(value, right - valueWidth, valueTop - valueBounds.top, valuePaint)
        return valueTop + (valueBounds.bottom - valueBounds.top)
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
                    display = loadFont(context, R.font.inter_800, sansBold),
                    medium = loadFont(context, R.font.inter_500, sansMedium),
                    monoMedium = loadFont(context, R.font.jetbrains_mono_500, mono),
                    monoBold = loadFont(context, R.font.jetbrains_mono_700, monoBold),
                )
            }

            private fun loadFont(context: Context, resId: Int, fallback: Typeface): Typeface =
                runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: fallback
        }
    }
}
