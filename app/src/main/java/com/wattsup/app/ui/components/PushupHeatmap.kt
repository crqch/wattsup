package com.wattsup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.HeatmapBadge
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.ui.theme.WattsTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Contribution-style push-up heatmap. Columns are weeks (oldest left, current week right) and rows
 * run from the configured first day of the week to the last. Empty days use a recessed surface
 * tone; activity climbs through four volt intensities. Today gets a thin ink ring so it stays easy
 * to find, and milestone emojis (such as the hatching chick on tracking day one) sit rotated on
 * the corner of their day.
 *
 * Tapping a day (including empty past days) calls [onDayClick] with that day; future days ignore
 * taps. Each day also exposes a clickable accessibility node with its date and rep count.
 */
@Composable
fun PushupHeatmapGrid(
    heatmap: PushupHeatmap,
    modifier: Modifier = Modifier,
    showTodayMarker: Boolean = true,
    onDayClick: (HeatmapDay) -> Unit = {},
) {
    val colors = WattsTheme.colors
    val currentOnDayClick = rememberUpdatedState(onDayClick)
    val description = buildString {
        append("push-up heatmap, ${heatmap.activeDays} active days and ${heatmap.totalReps} reps in the last ${heatmap.weeks.size} weeks")
        heatmap.firstDay?.let { append(", tracking started $it") }
    }
    BoxWithConstraints(
        modifier = modifier
            .pointerInput(heatmap) {
                detectTapGestures { offset ->
                    val day = heatmapDayAt(
                        heatmap = heatmap,
                        x = offset.x,
                        y = offset.y,
                        widthPx = size.width.toFloat(),
                        heightPx = size.height.toFloat(),
                    )
                    if (day != null && !day.isFuture) {
                        currentOnDayClick.value(day)
                    }
                }
            }
            .semantics { contentDescription = description },
    ) {
        val columns = heatmap.weeks.size
        Canvas(modifier = Modifier.matchParentSize()) {
            if (columns <= 0 || size.width <= 0f || size.height <= 0f) return@Canvas
            val gap = 3.dp.toPx()
            val stepX = size.width / columns
            val stepY = size.height / 7f
            val cell = minOf(stepX - gap, stepY - gap).coerceAtLeast(1f)
            val corner = CornerRadius(cell * 0.28f, cell * 0.28f)
            val todayStroke = Stroke(width = 1.3.dp.toPx())
            for (column in 0 until columns) {
                val days = heatmap.weeks[column].days
                for (row in 0 until 7) {
                    val day = days.getOrNull(row) ?: continue
                    val left = column * stepX + (stepX - cell) / 2f
                    val top = row * stepY + (stepY - cell) / 2f
                    val color = heatmapColor(
                        level = day.level,
                        empty = colors.surfaceAlt.copy(alpha = if (day.isFuture || day.isBeforeTracking) 0.45f else 1f),
                        volt = colors.volt,
                    )
                    val topLeft = Offset(left, top)
                    val cellSize = Size(cell, cell)
                    drawRoundRect(
                        color = color,
                        topLeft = topLeft,
                        size = cellSize,
                        cornerRadius = corner,
                    )
                    if (showTodayMarker && day.isToday) {
                        drawRoundRect(
                            color = colors.ink.copy(alpha = 0.72f),
                            topLeft = topLeft,
                            size = cellSize,
                            cornerRadius = corner,
                            style = todayStroke,
                        )
                    }
                }
            }
        }

        if (columns > 0) {
            val gap = 3.dp
            val stepX = maxWidth / columns.toFloat()
            val stepY = maxHeight / 7f
            val cell = minOf(stepX - gap, stepY - gap)
            val cellSize = cell.coerceAtLeast(1.dp)
            val emojiSize = (cell.value * 1.28f).coerceIn(12f, 17f).sp
            heatmap.badges.forEach { badge ->
                val position = badgePosition(heatmap, badge) ?: return@forEach
                val emojiLeft = stepX * position.first + (stepX - cell) / 2f + cell - 4.dp
                val emojiTop = stepY * position.second + (stepY - cell) / 2f - 5.dp
                Text(
                    text = badge.emoji,
                    color = colors.ink,
                    style = TextStyle(
                        fontSize = emojiSize,
                        lineHeight = emojiSize * 1.05f,
                        fontWeight = FontWeight.Normal,
                    ),
                    modifier = Modifier
                        .offset(x = emojiLeft, y = emojiTop)
                        .rotate(badge.rotationDegrees),
                )
            }
            heatmap.weeks.forEachIndexed { column, week ->
                week.days.forEachIndexed { row, day ->
                    val left = stepX * column + (stepX - cell) / 2f
                    val top = stepY * row + (stepY - cell) / 2f
                    Box(
                        modifier = Modifier
                            .offset(x = left, y = top)
                            .size(cellSize)
                            .semantics {
                                contentDescription = heatmapDayDescription(day)
                                if (!day.isFuture) {
                                    role = Role.Button
                                    onClick(label = "view day details") {
                                        currentOnDayClick.value(day)
                                        true
                                    }
                                }
                            },
                    ) {}
                }
            }
        }
    }
}

/**
 * Maps a tap in grid pixels to the day whose slot contains it. The Canvas centers each rounded
 * cell in its column/row slot, so snapping every point (including gaps and corners) to its slot
 * gives forgiving touch targets using the same geometry as the renderer.
 */
internal fun heatmapDayAt(
    heatmap: PushupHeatmap,
    x: Float,
    y: Float,
    widthPx: Float,
    heightPx: Float,
): HeatmapDay? {
    val columns = heatmap.weeks.size
    if (columns <= 0 || widthPx <= 0f || heightPx <= 0f) return null
    if (!x.isFinite() || !y.isFinite()) return null
    val stepX = widthPx / columns
    val stepY = heightPx / 7f
    val column = (x / stepX).toInt().coerceIn(0, columns - 1)
    val row = (y / stepY).toInt().coerceIn(0, 6)
    return heatmap.weeks[column].days.getOrNull(row)
}

internal fun heatmapDayDescription(day: HeatmapDay, locale: Locale = Locale.getDefault()): String {
    val dateText = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", locale).format(day.date)
    val activity = when {
        day.isFuture -> "upcoming"
        day.isBeforeTracking -> "before tracking started"
        day.reps == 1 -> "1 push-up"
        day.reps > 1 -> "${day.reps} push-ups"
        else -> "no push-ups"
    }
    return "$dateText, $activity"
}

private fun badgePosition(heatmap: PushupHeatmap, badge: HeatmapBadge): Pair<Int, Int>? {
    heatmap.weeks.forEachIndexed { column, week ->
        val row = week.days.indexOfFirst { it.date == badge.date }
        if (row >= 0) return column to row
    }
    return null
}

internal fun heatmapColor(level: Int, empty: Color, volt: Color): Color = when (level) {
    0 -> empty
    1 -> volt.copy(alpha = 0.24f)
    2 -> volt.copy(alpha = 0.46f)
    3 -> volt.copy(alpha = 0.72f)
    else -> volt
}
