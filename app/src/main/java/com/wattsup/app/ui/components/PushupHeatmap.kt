package com.wattsup.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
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
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

internal data class HeatmapMonthLabel(val column: Int, val label: String)

/**
 * Short month labels at week columns where a new month begins, plus the oldest visible month at
 * the first column so scrolled history always has a time anchor.
 */
internal fun heatmapMonthLabels(
    heatmap: PushupHeatmap,
    locale: Locale = Locale.getDefault(),
): List<HeatmapMonthLabel> {
    if (heatmap.weeks.isEmpty()) return emptyList()
    val formatter = DateTimeFormatter.ofPattern("MMM", locale)
    fun labelFor(date: java.time.LocalDate): String =
        formatter.format(date).uppercase(locale)
    val labels = mutableListOf<HeatmapMonthLabel>()
    val firstDate = heatmap.weeks.first().days.firstOrNull()?.date ?: return emptyList()
    var currentMonth: YearMonth = YearMonth.from(firstDate)
    labels += HeatmapMonthLabel(0, labelFor(firstDate))
    heatmap.weeks.forEachIndexed { column, week ->
        week.days.forEach { day ->
            if (day.date.dayOfMonth == 1) {
                val month = YearMonth.from(day.date)
                if (month != currentMonth) {
                    labels += HeatmapMonthLabel(column, labelFor(day.date))
                    currentMonth = month
                }
            }
        }
    }
    return labels
}

/**
 * Interactive contribution-style progress heatmap. Columns are weeks (oldest left, current week
 * right) with short month labels along the top. The grid always shows at least the latest 15
 * weeks (105 days) and extends as far back as the earliest tracked day or workout, scrolling
 * horizontally with the newest days in view when there is more history. Empty days use a recessed
 * surface tone, activity climbs through four volt intensities, today gets a thin ink ring and
 * milestone emojis sit rotated on their day corner.
 *
 * Tapping a non-future day (including empty days) calls [onDayClick]. Each day also exposes a
 * clickable accessibility node with its date and rep count.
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
        append("your progress, ${heatmap.activeDays} active days and ${heatmap.totalReps} reps")
        heatmap.firstDay?.let { append(", tracking started $it") }
    }
    val columns = heatmap.weeks.size
    if (columns <= 0) {
        Box(modifier = modifier.semantics { contentDescription = description })
        return
    }
    BoxWithConstraints(
        modifier = modifier.semantics { contentDescription = description },
    ) {
        val totalWidth = maxWidth
        val totalHeight = maxHeight
        val labelHeight = 14.dp
        val labelGap = 5.dp
        val gridHeight = (totalHeight - labelHeight - labelGap).coerceAtLeast(1.dp)
        val visibleColumns = minOf(columns, HeatmapCalculator.DEFAULT_WEEKS)
        val slotWidth = totalWidth / visibleColumns
        val contentWidth = slotWidth * columns
        val scrollState = rememberScrollState()
        val monthLabels = remember(heatmap) { heatmapMonthLabels(heatmap) }
        LaunchedEffect(columns, totalWidth) {
            if (columns > visibleColumns) {
                snapshotFlow { scrollState.maxValue }.first { it > 0 }
                scrollState.scrollTo(scrollState.maxValue)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState),
        ) {
            Box(
                modifier = Modifier
                    .width(contentWidth)
                    .height(totalHeight),
            ) {
                monthLabels.forEach { monthLabel ->
                    Text(
                        text = monthLabel.label,
                        color = colors.inkMuted,
                        style = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 0.2.sp,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.offset(x = slotWidth * monthLabel.column + 1.dp),
                    )
                }
                val gap = 3.dp
                val stepY = gridHeight / 7f
                val cellSize = minOf(slotWidth - gap, stepY - gap).coerceAtLeast(1.dp)
                Box(
                    modifier = Modifier
                        .offset(y = labelHeight + labelGap)
                        .width(contentWidth)
                        .height(gridHeight)
                        .pointerInput(heatmap, contentWidth, gridHeight) {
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
                        },
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        if (size.width <= 0f || size.height <= 0f) return@Canvas
                        val gapPx = gap.toPx()
                        val stepX = size.width / columns
                        val stepYPx = size.height / 7f
                        val cell = minOf(stepX - gapPx, stepYPx - gapPx).coerceAtLeast(1f)
                        val corner = CornerRadius(cell * 0.28f, cell * 0.28f)
                        val todayStroke = Stroke(width = 1.3.dp.toPx())
                        for (column in 0 until columns) {
                            val days = heatmap.weeks[column].days
                            for (row in 0 until 7) {
                                val day = days.getOrNull(row) ?: continue
                                val left = column * stepX + (stepX - cell) / 2f
                                val top = row * stepYPx + (stepYPx - cell) / 2f
                                val color = heatmapColor(
                                    level = day.level,
                                    empty = colors.surfaceAlt.copy(alpha = if (day.isFuture || day.isBeforeTracking) 0.45f else 1f),
                                    volt = colors.volt,
                                )
                                val topLeft = Offset(left, top)
                                val cellArea = Size(cell, cell)
                                drawRoundRect(
                                    color = color,
                                    topLeft = topLeft,
                                    size = cellArea,
                                    cornerRadius = corner,
                                )
                                if (showTodayMarker && day.isToday) {
                                    drawRoundRect(
                                        color = colors.ink.copy(alpha = 0.72f),
                                        topLeft = topLeft,
                                        size = cellArea,
                                        cornerRadius = corner,
                                        style = todayStroke,
                                    )
                                }
                            }
                        }
                    }

                    val emojiSize = (cellSize.value * 1.28f).coerceIn(12f, 17f).sp
                    heatmap.badges.forEach { badge ->
                        val position = badgePosition(heatmap, badge) ?: return@forEach
                        val emojiLeft = slotWidth * position.first + (slotWidth - cellSize) / 2f + cellSize - 4.dp
                        val emojiTop = stepY * position.second + (stepY - cellSize) / 2f - 5.dp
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
                            val left = slotWidth * column + (slotWidth - cellSize) / 2f
                            val top = stepY * row + (stepY - cellSize) / 2f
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
