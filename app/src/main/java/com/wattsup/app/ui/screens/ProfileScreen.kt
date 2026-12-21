package com.wattsup.app.ui.screens

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wattsup.app.domain.AchievementBadge
import com.wattsup.app.domain.AchievementCalculator
import com.wattsup.app.domain.AchievementCheckpoint
import com.wattsup.app.domain.AchievementListEntry
import com.wattsup.app.domain.AchievementSession
import com.wattsup.app.domain.AchievementSummary
import com.wattsup.app.domain.DashboardData
import com.wattsup.app.domain.DayBar
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.HeatmapDay
import com.wattsup.app.domain.MissedDayGap
import com.wattsup.app.domain.ProfileDefaults
import com.wattsup.app.domain.ProfileTab
import com.wattsup.app.domain.ProgressiveAchievement
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.domain.StreakCalculator
import com.wattsup.app.domain.StreakFreeze
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import com.wattsup.app.ui.components.GhostTextButton
import com.wattsup.app.ui.components.HeatmapDayDetailDialog
import com.wattsup.app.ui.components.MicroLabel
import com.wattsup.app.ui.components.PillButton
import com.wattsup.app.ui.components.PushupHeatmapGrid
import com.wattsup.app.ui.components.RadialGlow
import com.wattsup.app.ui.components.RollingNumber
import com.wattsup.app.ui.components.SegmentedControl
import com.wattsup.app.ui.components.WattsCard
import com.wattsup.app.ui.theme.InterTight
import com.wattsup.app.ui.theme.JetBrainsMono
import com.wattsup.app.ui.theme.WattsTheme
import com.wattsup.app.ui.theme.WattsType
import com.wattsup.app.util.formatCompactCount
import com.wattsup.app.util.formatCount
import com.wattsup.app.util.formatDuration
import com.wattsup.app.util.formatShortDuration
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Profile state owned above the navigation destination so scrolling and the active tab survive a
 * trip into a workout detail and back.
 */
@Stable
class ProfileUiState(initialTab: ProfileTab = ProfileTab.ACHIEVEMENTS) {
    var tabIndex by mutableIntStateOf(initialTab.ordinal.coerceIn(0, ProfileTab.entries.lastIndex))
    val scrollState = ScrollState(0)
}

/** Reuses horizontal blur RenderEffects across drag frames so tab motion stays smooth. */
private class TabDragBlurCache {
    private var lastRadius = -1f
    private var effect: BlurEffect? = null

    fun effectFor(radiusPx: Float, enabled: Boolean): BlurEffect? {
        if (!enabled || radiusPx < 0.5f) {
            lastRadius = -1f
            effect = null
            return null
        }
        val quantized = kotlin.math.round(radiusPx * 2f) / 2f
        if (quantized != lastRadius) {
            lastRadius = quantized
            effect = BlurEffect(quantized, (quantized * 0.45f).coerceAtLeast(0.5f), TileMode.Decal)
        }
        return effect
    }
}

private data class AchievementSheetState(
    val title: String,
    val emoji: String,
    val description: String,
    val sessions: List<AchievementSession>,
)

/**
 * Profile hub: optional name/photo header, streak stats, a flat achievements list (progressive
 * streak / daily / lifetime rows, repeatable badges with counts, hidden easter eggs), workout
 * history, and the scrollable heatmap — all behind the single Home profile button.
 */
@Composable
fun ProfileScreen(
    dashboard: DashboardData,
    onBack: () -> Unit,
    onStartWorkout: () -> Unit,
    onOpenWorkout: (String) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: ProfileTab = ProfileTab.ACHIEVEMENTS,
    uiState: ProfileUiState? = null,
    profileName: String = "",
    profilePhoto: String = "",
    freezes: List<StreakFreeze> = emptyList(),
    onUpdateProfile: (String, String) -> Unit = { _, _ -> },
    onAddFreeze: (LocalDate, LocalDate, String) -> Unit = { _, _, _ -> },
    onRemoveFreeze: (String) -> Unit = {},
    trackingSince: LocalDate = LocalDate.now(),
    weekStart: WeekStart = WeekStart.SUNDAY,
    today: LocalDate = LocalDate.now(),
    sharedWorkoutDates: List<LocalDate> = emptyList(),
    precomputedAchievements: AchievementSummary? = null,
    precomputedHeatmap: PushupHeatmap? = null,
) {
    val colors = WattsTheme.colors
    val effectiveSince = if (trackingSince.isAfter(today)) today else trackingSince
    val locale = Locale.getDefault()
    val state = uiState ?: remember(initialTab) { ProfileUiState(initialTab) }
    val scope = rememberCoroutineScope()
    val tabIndex = state.tabIndex.coerceIn(0, ProfileTab.entries.lastIndex)
    val currentTab = ProfileTab.entries[tabIndex]
    var selectedDay by remember { mutableStateOf<HeatmapDay?>(null) }
    var showEditProfile by remember { mutableStateOf(false) }
    var showFreezeSheet by remember { mutableStateOf(false) }
    var sessionSheet by remember { mutableStateOf<AchievementSheetState?>(null) }
    // Interactive tab drag: content follows the finger, blurs with motion like the selector
    // pill, then snaps or slides to the next tab.
    var dragPx by remember { mutableFloatStateOf(0f) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var tabContentWidthPx by remember { mutableFloatStateOf(0f) }
    val dragJob = remember { mutableStateOf<Job?>(null) }
    val useRenderEffect = remember { Build.VERSION.SDK_INT >= 31 }
    val tabBlurCache = remember { TabDragBlurCache() }

    fun animateDragTo(target: Float, durationMs: Int) {
        dragJob.value?.cancel()
        dragJob.value = scope.launch {
            animate(
                initialValue = dragPx,
                targetValue = target,
                animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
            ) { value, velocity ->
                dragPx = value
                dragVelocity = velocity
            }
            dragPx = target
            dragVelocity = 0f
        }
    }

    // Selector taps use the same slide + velocity-blur language as a drag release: switch
    // immediately, enter from the matching side, then settle crisply.
    fun switchTabWithTransition(target: Int) {
        if (target == state.tabIndex) return
        dragJob.value?.cancel()
        val widthPx = tabContentWidthPx.coerceAtLeast(1f)
        val enterFrom = if (target > state.tabIndex) widthPx * 0.42f else -widthPx * 0.42f
        dragPx = enterFrom
        dragVelocity = 0f
        state.tabIndex = target
        scope.launch { state.scrollState.scrollTo(0) }
        dragJob.value = scope.launch {
            animate(
                initialValue = dragPx,
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            ) { value, velocity ->
                dragPx = value
                dragVelocity = velocity
            }
            dragPx = 0f
            dragVelocity = 0f
        }
    }

    val fallbackSeed = abs(effectiveSince.toEpochDay().toInt())
    val displayName = profileName.ifBlank { ProfileDefaults.names[fallbackSeed % ProfileDefaults.names.size] }
    val workoutsById = remember(dashboard.workouts) { dashboard.workouts.associateBy { it.id } }

    val computedAchievements = precomputedAchievements ?: remember(
        dashboard.workouts,
        freezes,
        effectiveSince,
        today,
        weekStart,
        sharedWorkoutDates,
    ) {
        AchievementCalculator.compute(
            workouts = dashboard.workouts,
            freezes = freezes,
            trackingSince = effectiveSince,
            today = today,
            weekStart = weekStart,
            sharedWorkoutDates = sharedWorkoutDates,
        )
    }
    val achievements = computedAchievements
    val heatmap = precomputedHeatmap ?: remember(
        dashboard.workouts,
        today,
        weekStart,
        effectiveSince,
        freezes,
        achievements,
    ) {
        HeatmapCalculator.compute(
            workouts = dashboard.workouts,
            today = today,
            weeks = HeatmapCalculator.DEFAULT_WEEKS,
            weekStart = weekStart,
            trackingSince = effectiveSince,
            scrollableHistory = true,
            frozenDates = StreakCalculator.frozenDates(freezes),
            extraBadges = achievements.heatmapBadges(),
        )
    }
    val gaps = remember(dashboard.workouts, freezes, effectiveSince, today) {
        StreakCalculator.missedDayGaps(dashboard.workouts, freezes, effectiveSince, today)
    }
    val openAchievement: (String, String, String, List<AchievementSession>) -> Unit = { title, emoji, description, sessions ->
        if (sessions.size == 1) {
            onOpenWorkout(sessions.single().workoutId)
        } else {
            sessionSheet = AchievementSheetState(title, emoji, description, sessions)
        }
    }
    val startedLabel = remember(effectiveSince, locale) {
        "pushing since " + DateTimeFormatter.ofPattern("MMM d, yyyy", locale)
            .format(effectiveSince)
            .lowercase(locale)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        RadialGlow(
            modifier = Modifier.matchParentSize(),
            color = colors.volt,
            alpha = if (colors.isDark) 0.13f else 0.24f,
            centerXFraction = 0.94f,
            centerYFraction = 0.0f,
            radiusFraction = 0.78f,
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            val density = LocalDensity.current
            val viewportHeightPx = constraints.maxHeight.toFloat()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state.scrollState)
                    .padding(horizontal = 20.dp),
            ) {
                var topContentHeightPx by remember { mutableIntStateOf(0) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { topContentHeightPx = it.height },
                ) {
                    Spacer(Modifier.height(18.dp))
                    Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    ProfilePhotoAvatar(
                        photo = profilePhoto,
                        name = displayName,
                        size = 84.dp,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 3.dp, y = 3.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.volt)
                            .border(2.dp, colors.paper, CircleShape)
                            .clickable(role = Role.Button) { showEditProfile = true }
                            .semantics { contentDescription = "edit profile" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = colors.inkOnVolt,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        color = colors.ink,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Black,
                            fontSize = 34.sp,
                            lineHeight = 35.sp,
                            letterSpacing = (-1.4).sp,
                        ),
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = startedLabel,
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    )
                }
                GhostTextButton(
                    text = "edit",
                    onClick = { showEditProfile = true },
                    color = colors.ink,
                    fontSize = 13.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
            ProfileStatsStrip(achievements)
            Spacer(Modifier.height(14.dp))
            SegmentedControl(
                options = ProfileTab.entries.map { it.label },
                selectedIndex = tabIndex,
                onSelect = { selected -> switchTabWithTransition(selected) },
            )
            Spacer(Modifier.height(16.dp))
                }

            val minTabHeight = with(density) {
                (viewportHeightPx - topContentHeightPx.toFloat())
                    .coerceAtLeast(0f)
                    .toDp()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minTabHeight)
                    .testTag("profileTabContent")
                    // Pointer input sits outside graphicsLayer so drag deltas stay in fixed
                    // coordinates while the content translates under the finger. Putting it inside
                    // let the moving layer feed back into position deltas and occasionally flip them.
                    .pointerInput(tabIndex, tabContentWidthPx) {
                        val widthPx = (if (tabContentWidthPx > 0f) tabContentWidthPx else size.width.toFloat())
                            .coerceAtLeast(1f)
                        val velocityTracker = VelocityTracker()
                        var dragTotal = 0f
                        var lastDragTimeMs = 0L
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragJob.value?.cancel()
                                dragPx = 0f
                                dragVelocity = 0f
                                dragTotal = 0f
                                lastDragTimeMs = 0L
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                dragTotal += dragAmount
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val atEdge = (tabIndex == 0 && dragTotal > 0f) ||
                                    (tabIndex == ProfileTab.entries.lastIndex && dragTotal < 0f)
                                val nextDragPx = if (atEdge) {
                                    dragTotal * 0.26f
                                } else {
                                    dragTotal.coerceIn(-widthPx, widthPx)
                                }
                                val now = change.uptimeMillis
                                val dt = if (lastDragTimeMs == 0L) {
                                    16L
                                } else {
                                    (now - lastDragTimeMs).coerceIn(1L, 64L)
                                }
                                lastDragTimeMs = now
                                val instantVelocity = (nextDragPx - dragPx) * 1000f / dt.toFloat()
                                dragVelocity = dragVelocity * 0.4f + instantVelocity * 0.6f
                                dragPx = nextDragPx
                            },
                            onDragCancel = {
                                dragTotal = 0f
                                animateDragTo(0f, 160)
                            },
                            onDragEnd = {
                                val horizontalVelocity = runCatching {
                                    velocityTracker.calculateVelocity().x
                                }.getOrDefault(0f)
                                val fling = horizontalVelocity / widthPx
                                val threshold = widthPx * 0.18f
                                val target = when {
                                    tabIndex < ProfileTab.entries.lastIndex &&
                                        (dragTotal <= -threshold || fling <= -0.75f) -> tabIndex + 1
                                    tabIndex > 0 &&
                                        (dragTotal >= threshold || fling >= 0.75f) -> tabIndex - 1
                                    else -> null
                                }
                                dragTotal = 0f
                                if (target == null) {
                                    animateDragTo(0f, 160)
                                } else {
                                    val direction = if (target > tabIndex) -1f else 1f
                                    val exit = direction * widthPx
                                    val enter = -exit
                                    dragJob.value?.cancel()
                                    dragJob.value = scope.launch {
                                        animate(
                                            initialValue = dragPx,
                                            targetValue = exit,
                                            animationSpec = tween(90, easing = FastOutSlowInEasing),
                                        ) { value, velocity ->
                                            dragPx = value
                                            dragVelocity = velocity
                                        }
                                        state.tabIndex = target
                                        state.scrollState.scrollTo(0)
                                        dragPx = enter
                                        dragVelocity = 0f
                                        animate(
                                            initialValue = dragPx,
                                            targetValue = 0f,
                                            animationSpec = tween(150, easing = FastOutSlowInEasing),
                                        ) { value, velocity ->
                                            dragPx = value
                                            dragVelocity = velocity
                                        }
                                        dragPx = 0f
                                        dragVelocity = 0f
                                    }
                                }
                            },
                        )
                    }
                    .onSizeChanged { tabContentWidthPx = it.width.toFloat() }
                    .graphicsLayer {
                        val width = size.width.coerceAtLeast(1f)
                        translationX = dragPx
                        val fraction = (abs(dragPx) / width).coerceIn(0f, 1f)
                        alpha = 1f - fraction * 0.16f
                        val normalizedVelocity = abs(dragVelocity) / width
                        val blurDp = (normalizedVelocity * 2.4f).coerceIn(0f, 9f)
                        val radiusPx = blurDp.dp.toPx()
                        renderEffect = tabBlurCache.effectFor(radiusPx, useRenderEffect)
                        val stretch = (blurDp / 9f).coerceIn(0f, 1f)
                        val baseScale = 1f - fraction * 0.012f
                        scaleX = baseScale * (1f + stretch * 0.035f)
                        scaleY = baseScale
                    },
            ) {
                TabContent(
                    currentTab = currentTab,
                    achievements = achievements,
                    dashboard = dashboard,
                    gaps = gaps,
                    heatmap = heatmap,
                    startedLabel = startedLabel,
                    onDayClick = { selectedDay = it },
                    onOpenFreeze = { showFreezeSheet = true },
                    onOpenAchievement = openAchievement,
                    onOpenWorkout = onOpenWorkout,
                    onStartWorkout = onStartWorkout,
                )
            }
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    selectedDay?.let { day ->
        HeatmapDayDetailDialog(
            day = day,
            workouts = dashboard.workouts,
            badges = heatmap.badges,
            achievementsForDay = achievements.heatmapBadgesOn(day.date),
            onDismiss = { selectedDay = null },
            onOpenWorkout = { workoutId ->
                selectedDay = null
                onOpenWorkout(workoutId)
            },
        )
    }
    if (showEditProfile) {
        EditProfileDialog(
            initialName = displayName,
            initialPhoto = profilePhoto,
            onDismiss = { showEditProfile = false },
            onSave = { name, photo ->
                showEditProfile = false
                onUpdateProfile(name, photo)
            },
        )
    }
    if (showFreezeSheet) {
        StreakFreezeSheet(
            freezes = freezes,
            gaps = gaps,
            onDismiss = { showFreezeSheet = false },
            onAddFreeze = onAddFreeze,
            onRemoveFreeze = onRemoveFreeze,
        )
    }
    sessionSheet?.let { sheet ->
        AchievementSessionsSheet(
            title = sheet.title,
            emoji = sheet.emoji,
            description = sheet.description,
            sessions = sheet.sessions,
            workouts = workoutsById,
            onOpenWorkout = onOpenWorkout,
            onDismiss = { sessionSheet = null },
        )
    }
}

@Composable
private fun TabContent(
    currentTab: ProfileTab,
    achievements: AchievementSummary,
    dashboard: DashboardData,
    gaps: List<MissedDayGap>,
    heatmap: PushupHeatmap,
    startedLabel: String,
    onDayClick: (HeatmapDay) -> Unit,
    onOpenFreeze: () -> Unit,
    onOpenAchievement: (String, String, String, List<AchievementSession>) -> Unit,
    onOpenWorkout: (String) -> Unit,
    onStartWorkout: () -> Unit,
) {
    when (currentTab) {
        ProfileTab.ACHIEVEMENTS -> AchievementsList(
            summary = achievements,
            gaps = gaps,
            onOpenFreeze = onOpenFreeze,
            onOpenAchievement = onOpenAchievement,
        )
        ProfileTab.HISTORY -> {
            if (dashboard.workouts.isEmpty()) {
                ProfileEmpty(onStartWorkout = onStartWorkout)
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Last7DaysCard(dashboard)
                    dashboard.groups.forEach { group ->
                        Spacer(Modifier.height(20.dp))
                        MicroLabel(text = group.label)
                        Spacer(Modifier.height(9.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            group.workouts.forEach { workout ->
                                HistoryWorkoutCard(
                                    workout = workout,
                                    onClick = { onOpenWorkout(workout.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
        ProfileTab.PROGRESS -> {
            HistoryHeatmapCard(
                heatmap = heatmap,
                startedLabel = startedLabel,
                onDayClick = onDayClick,
            )
        }
    }
}

@Composable
private fun ProfileStatsStrip(achievements: AchievementSummary) {
    val colors = WattsTheme.colors
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 26.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileMetric(
                value = achievements.currentStreak,
                label = "day streak",
                showFlame = true,
                modifier = Modifier.weight(1f),
            )
            ProfileMetricDivider()
            ProfileMetric(
                value = achievements.totalReps,
                label = "total reps",
                modifier = Modifier.weight(1f),
                compact = true,
            )
            ProfileMetricDivider()
            ProfileMetric(
                value = achievements.activeDays,
                label = "active days",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProfileMetricDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(WattsTheme.colors.hairline),
    )
}

@Composable
private fun ProfileMetric(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    showFlame: Boolean = false,
    compact: Boolean = false,
) {
    val colors = WattsTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showFlame) {
                Icon(
                    imageVector = Icons.Rounded.Whatshot,
                    contentDescription = null,
                    tint = if (colors.isDark) colors.volt else colors.ink,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = if (compact) formatCompactCount(value) else value.toString(),
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 25.sp,
                    lineHeight = 27.sp,
                    letterSpacing = (-0.7).sp,
                ),
                modifier = Modifier.semantics {
                    contentDescription = if (compact) formatCount(value) else value.toString()
                },
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 14.sp,
            ),
        )
    }
}

@Composable
private fun AchievementsList(
    summary: AchievementSummary,
    gaps: List<MissedDayGap>,
    onOpenFreeze: () -> Unit,
    onOpenAchievement: (String, String, String, List<AchievementSession>) -> Unit,
) {
    val colors = WattsTheme.colors
    val earnedHighlight = if (colors.isDark) colors.volt else colors.ink
    val earnedTracks = summary.entries.filter { it.unlocked && it is AchievementListEntry.Progressive }
    val earnedBadges = summary.entries.filter { it.unlocked && it is AchievementListEntry.Badge }
    val lockedEntries = summary.entries.filter { !it.unlocked }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.inkMuted)) { append("earned ") }
                withStyle(
                    SpanStyle(
                        color = earnedHighlight,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                    ),
                ) {
                    append(summary.earnedTotal.toString())
                }
                withStyle(SpanStyle(color = colors.inkMuted)) { append(" out of ") }
                withStyle(
                    SpanStyle(
                        color = earnedHighlight,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                    ),
                ) {
                    append(summary.total.toString())
                }
                withStyle(SpanStyle(color = colors.inkMuted)) { append(" available") }
            },
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                letterSpacing = 0.1.sp,
            ),
            modifier = Modifier
                .padding(start = 2.dp)
                .semantics { heading() },
        )
        if (earnedTracks.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                earnedTracks.forEach { entry ->
                    AchievementEntry(entry, gaps, onOpenFreeze, onOpenAchievement)
                }
            }
        }
        if (earnedBadges.isNotEmpty()) {
            if (earnedTracks.isNotEmpty()) Spacer(Modifier.height(14.dp)) else Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                earnedBadges.forEach { entry ->
                    AchievementEntry(entry, gaps, onOpenFreeze, onOpenAchievement)
                }
            }
        }
        if (lockedEntries.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "locked",
                color = colors.inkMuted,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    letterSpacing = 0.1.sp,
                ),
                modifier = Modifier
                    .padding(start = 2.dp)
                    .semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lockedEntries.forEach { entry ->
                    AchievementEntry(entry, gaps, onOpenFreeze, onOpenAchievement)
                }
            }
        }
    }
}

@Composable
private fun AchievementEntry(
    entry: AchievementListEntry,
    gaps: List<MissedDayGap>,
    onOpenFreeze: () -> Unit,
    onOpenAchievement: (String, String, String, List<AchievementSession>) -> Unit,
) {
    when (entry) {
        is AchievementListEntry.Progressive -> {
            val achievement = entry.achievement
            ProgressiveAchievementCard(
                achievement = achievement,
                gaps = gaps,
                onOpenFreeze = onOpenFreeze,
                onClick = if (entry.unlocked) {
                    {
                        onOpenAchievement(
                            achievement.title,
                            achievement.emoji,
                            achievement.description,
                            achievement.sessions,
                        )
                    }
                } else {
                    null
                },
            )
        }
        is AchievementListEntry.Badge -> {
            val badge = entry.achievement
            AchievementBadgeCard(
                badge = badge,
                onClick = if (badge.unlocked) {
                    {
                        onOpenAchievement(
                            badge.label,
                            badge.emoji,
                            badge.description,
                            badge.sessions,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

/** Shared press-scale + ripple feedback for tappable achievement cards. */
@Composable
private fun rememberPressModifier(shape: Shape, onClick: (() -> Unit)?): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "profileCardPress",
    )
    if (onClick == null) return Modifier
    return Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
        )
}

@Composable
private fun ProgressiveAchievementCard(
    achievement: ProgressiveAchievement,
    gaps: List<MissedDayGap>,
    onOpenFreeze: () -> Unit,
    onClick: (() -> Unit)?,
) {
    val colors = WattsTheme.colors
    val cardShape = RoundedCornerShape(24.dp)
    val active = achievement.achievedCount > 0
    val cardModifier = Modifier
        .fillMaxWidth()
        .then(rememberPressModifier(cardShape, onClick))
    WattsCard(modifier = cardModifier, radius = 24.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (active) {
                                colors.volt.copy(alpha = if (colors.isDark) 0.18f else 0.34f)
                            } else {
                                colors.surfaceAlt
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (achievement.id == "streak") {
                        Icon(
                            imageVector = Icons.Rounded.Whatshot,
                            contentDescription = null,
                            tint = if (colors.isDark) colors.volt else colors.ink,
                            modifier = Modifier.size(25.dp),
                        )
                    } else {
                        Text(
                            text = achievement.emoji,
                            style = TextStyle(fontSize = 22.sp, lineHeight = 25.sp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = achievement.title,
                        color = colors.ink,
                        style = WattsType.cardTitle.copy(fontSize = 19.sp, lineHeight = 22.sp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = achievement.description,
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                when (achievement.id) {
                    "streak" -> ProgressiveMetric(
                        value = achievement.personalBest,
                        label = "personal best",
                        modifier = Modifier.weight(1f),
                    )
                    "daily_reps" -> {
                        ProgressiveMetric(
                            value = achievement.currentValue,
                            label = "today",
                            modifier = Modifier.weight(1f),
                        )
                        ProgressiveMetric(
                            value = achievement.personalBest,
                            label = "best day",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    else -> ProgressiveMetric(
                        value = achievement.achievedCount,
                        label = "checkpoints",
                        suffix = "/${achievement.checkpoints.size}",
                        modifier = Modifier.weight(1f),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    val next = achievement.nextThreshold
                    if (next != null) {
                        Text(
                            text = formatCompactCount(next),
                            color = colors.ink,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                lineHeight = 24.sp,
                                letterSpacing = (-0.5).sp,
                            ),
                        )
                        Text(
                            text = if (achievement.id == "streak") "next · days" else "next · reps",
                            color = colors.inkMuted,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                            ),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(colors.volt, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.inkOnVolt,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "all done",
                            color = colors.inkMuted,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                            ),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            AchievementMilestoneRail(
                checkpoints = achievement.checkpoints,
                unit = achievement.unit,
            )
            if (achievement.id == "streak" && gaps.isNotEmpty()) {
                val latestGap = gaps.first()
                val gapDetail = if (gaps.size == 1) {
                    "missed ${formatDateRange(latestGap.startDate, latestGap.endDate)}. restore it to keep your streak alive — the reason stays private."
                } else {
                    "${gaps.size} missed gaps. restore them to keep your streak alive — the reason stays private."
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.ink)
                        .clickable(role = Role.Button, onClick = onOpenFreeze)
                        .padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.volt),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = null,
                            tint = colors.inkOnVolt,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "restore your streak",
                            color = colors.onInk,
                            style = WattsType.settingTitle.copy(
                                fontSize = 14.5.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = gapDetail,
                            color = colors.onInk.copy(alpha = 0.72f),
                            style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.onInk.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressiveMetric(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String = "",
) {
    val colors = WattsTheme.colors
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value.toString(),
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    lineHeight = 24.sp,
                    letterSpacing = (-0.5).sp,
                ),
            )
            if (suffix.isNotEmpty()) {
                Text(
                    text = suffix,
                    color = colors.inkMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                    ),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
            ),
        )
    }
}

/**
 * Milestone rail: one connected track of checkpoint nodes. Earned milestones are filled volt
 * checks, the next target is an ink ring, and later milestones sit quiet in surfaceAlt. It
 * replaces the separate progress bar and detached checkpoint row with a single progress read.
 */
@Composable
private fun AchievementMilestoneRail(
    checkpoints: List<AchievementCheckpoint>,
    unit: String,
) {
    val colors = WattsTheme.colors
    val nextIndex = checkpoints.indexOfFirst { !it.achieved }
    Row(modifier = Modifier.fillMaxWidth()) {
        checkpoints.forEachIndexed { index, checkpoint ->
            val achievedTile = checkpoint.achieved
            val isNext = index == nextIndex
            val label = when {
                unit == "days" -> "${checkpoint.threshold}d"
                checkpoint.threshold >= 1_000 -> formatCompactCount(checkpoint.threshold)
                else -> checkpoint.threshold.toString()
            }
            val status = if (achievedTile) "unlocked" else "locked"
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = "${checkpoint.title}, $label, $status"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .drawBehind {
                            val y = size.height / 2f
                            val stroke = 1.5.dp.toPx()
                            if (index > 0) {
                                drawLine(
                                    color = colors.hairline,
                                    start = Offset(0f, y),
                                    end = Offset(size.width / 2f, y),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                            }
                            if (index < checkpoints.lastIndex) {
                                drawLine(
                                    color = colors.hairline,
                                    start = Offset(size.width / 2f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        achievedTile -> Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(colors.volt, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.inkOnVolt,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        isNext -> Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(colors.surface, CircleShape)
                                .border(1.5.dp, colors.ink, CircleShape),
                        )
                        else -> Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(colors.surfaceAlt, CircleShape),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    color = if (achievedTile || isNext) colors.ink else colors.inkMuted,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontWeight = if (achievedTile || isNext) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.1.sp,
                    ),
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun AchievementBadgeCard(
    badge: AchievementBadge,
    onClick: (() -> Unit)?,
) {
    val colors = WattsTheme.colors
    val masked = badge.hidden && !badge.unlocked
    val shape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(rememberPressModifier(shape, onClick)),
        shape = shape,
        color = colors.surface,
        contentColor = colors.ink,
        border = if (badge.unlocked && badge.major) {
            BorderStroke(1.2.dp, colors.volt.copy(alpha = 0.80f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        when {
                            badge.unlocked && badge.major ->
                                colors.volt.copy(alpha = if (colors.isDark) 0.26f else 0.42f)
                            badge.unlocked ->
                                colors.volt.copy(alpha = if (colors.isDark) 0.16f else 0.32f)
                            else -> colors.surfaceAlt
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (masked) "?" else badge.emoji,
                    color = if (masked) colors.inkMuted else colors.ink,
                    style = TextStyle(
                        fontSize = 21.sp,
                        lineHeight = 24.sp,
                        fontWeight = if (masked) FontWeight.Black else FontWeight.Normal,
                    ),
                    modifier = if (!badge.unlocked && !masked) Modifier.alpha(0.62f) else Modifier,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (masked) "hidden achievement" else badge.label,
                    color = if (badge.unlocked) colors.ink else colors.inkMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        lineHeight = 19.sp,
                    ),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (masked) "keep pushing to uncover it." else badge.description,
                    color = colors.inkMuted,
                    style = TextStyle(
                        fontFamily = InterTight,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                    ),
                )
                if (badge.unlocked) {
                    val latest = badge.latestDate?.let { formatAchievementDate(it) }
                    val dateLine = when {
                        badge.repeatable && latest != null -> "latest $latest"
                        latest != null -> latest
                        else -> ""
                    }
                    if (dateLine.isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = dateLine,
                            color = colors.inkMuted,
                            style = TextStyle(
                                fontFamily = InterTight,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                letterSpacing = 0.1.sp,
                            ),
                        )
                    }
                }
            }
            if (badge.unlocked) {
                Spacer(Modifier.width(10.dp))
                if (badge.repeatable) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(percent = 50))
                            .background(colors.volt)
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×${badge.count}",
                            color = colors.inkOnVolt,
                            style = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                            ),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(colors.volt, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "unlocked",
                            tint = colors.inkOnVolt,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "locked",
                    tint = colors.inkMuted,
                    modifier = Modifier.size(17.dp),
                )
            }
        }
    }
}

private fun formatAchievementDate(date: LocalDate, locale: Locale = Locale.getDefault()): String {
    val pattern = if (date.year == LocalDate.now().year) "MMM d" else "MMM d, yyyy"
    return DateTimeFormatter.ofPattern(pattern, locale).format(date).lowercase(locale)
}

@Composable
private fun HistoryHeatmapCard(
    heatmap: PushupHeatmap,
    startedLabel: String,
    onDayClick: (HeatmapDay) -> Unit,
) {
    val colors = WattsTheme.colors
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 30.dp) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "your progress",
                    color = colors.ink,
                    style = WattsType.cardTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${heatmap.currentStreak} day streak"
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Whatshot,
                        contentDescription = null,
                        tint = if (colors.isDark) colors.volt else colors.ink,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    RollingNumber(
                        value = heatmap.currentStreak,
                        style = TextStyle(
                            fontFamily = InterTight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            lineHeight = 21.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = colors.ink,
                        durationMs = 480,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            PushupHeatmapGrid(
                heatmap = heatmap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                onDayClick = onDayClick,
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                HeatmapStat(
                    label = "reps",
                    value = heatmap.totalReps,
                    modifier = Modifier.weight(1f),
                    formatter = { formatCompactCount(it) },
                )
                HeatmapStat(
                    label = "active days",
                    value = heatmap.activeDays,
                    modifier = Modifier.weight(1f),
                )
                HeatmapStat(
                    label = "best day",
                    value = heatmap.bestDayReps,
                    modifier = Modifier.weight(1f),
                    formatter = { formatCompactCount(it) },
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🐣",
                        style = TextStyle(fontSize = 13.sp, lineHeight = 15.sp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = startedLabel,
                        color = colors.inkMuted,
                        style = WattsType.settingSubtitle.copy(fontSize = 12.sp, lineHeight = 15.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeatmapStat(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
    formatter: (Int) -> String = { "$it" },
) {
    val colors = WattsTheme.colors
    Column(modifier = modifier) {
        RollingNumber(
            value = value,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 23.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.6).sp,
            ),
            color = colors.ink,
            durationMs = 520,
            formatter = formatter,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
            ),
        )
    }
}

@Composable
private fun ProfileEmpty(onStartWorkout: () -> Unit) {
    val colors = WattsTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "0",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.Black,
                    fontSize = 112.sp,
                    lineHeight = 112.sp,
                    letterSpacing = (-5).sp,
                ),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "no workouts yet.",
            color = colors.ink,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 31.sp,
                letterSpacing = (-0.9).sp,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "your first set is one tap away.",
            color = colors.inkMuted,
            style = WattsType.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
        )
        Spacer(Modifier.height(22.dp))
        PillButton(
            text = "start a set",
            onClick = onStartWorkout,
            modifier = Modifier.width(224.dp),
            style = com.wattsup.app.ui.components.PillStyle.Volt,
        )
    }
}

@Composable
private fun Last7DaysCard(dashboard: DashboardData) {
    val colors = WattsTheme.colors
    val days = dashboard.last7Days
    val total = days.sumOf { it.reps }
    val maxReps = (days.maxOfOrNull { it.reps } ?: 0).coerceAtLeast(1)
    WattsCard(modifier = Modifier.fillMaxWidth(), radius = 30.dp) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "last 7 days",
                    color = colors.ink,
                    style = WattsType.cardTitle.copy(fontSize = 21.sp, lineHeight = 24.sp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RollingNumber(
                        value = total,
                        style = WattsType.label.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 1.0.sp,
                        ),
                        color = colors.inkMuted,
                        durationMs = 520,
                        formatter = { formatCompactCount(it).uppercase() },
                    )
                    Text(
                        text = " REPS",
                        color = colors.inkMuted,
                        style = WattsType.label.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            letterSpacing = 1.0.sp,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                days.forEach { day ->
                    DayBarColumn(
                        day = day,
                        maxReps = maxReps,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBarColumn(day: DayBar, maxReps: Int, modifier: Modifier = Modifier) {
    val colors = WattsTheme.colors
    val barHeight = if (day.reps > 0) {
        (84f * day.reps.toFloat() / maxReps.toFloat()).coerceAtLeast(10f).dp
    } else {
        6.dp
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .height(88.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (day.reps > 0) {
                Box(
                    modifier = Modifier
                        .width(12.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(if (day.isToday) colors.volt else colors.ink),
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            text = day.letter,
            color = if (day.isToday) colors.ink else colors.inkMuted,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 14.sp,
            ),
        )
    }
}

@Composable
private fun HistoryWorkoutCard(
    workout: Workout,
    onClick: () -> Unit,
) {
    val colors = WattsTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 18.dp, end = 14.dp, top = 15.dp, bottom = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RollingNumber(
            value = workout.reps,
            style = TextStyle(
                fontFamily = InterTight,
                fontWeight = FontWeight.Black,
                fontSize = 31.sp,
                lineHeight = 32.sp,
                letterSpacing = (-1.1).sp,
            ),
            color = colors.ink,
            durationMs = 520,
            formatter = { it.toString() },
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "push-ups",
                color = colors.ink,
                style = TextStyle(
                    fontFamily = InterTight,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    lineHeight = 18.sp,
                    letterSpacing = (-0.2).sp,
                ),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${workout.sets.size} ${if (workout.sets.size == 1) "set" else "sets"} · ${formatDuration(workout.durationMs)}",
                color = colors.inkMuted,
                style = WattsType.settingSubtitle.copy(fontSize = 13.sp, lineHeight = 17.sp),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(colors.ink)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            RollingNumber(
                value = (workout.durationMs / 1000L).toInt().coerceAtLeast(0),
                color = colors.onInk,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 0.3.sp,
                ),
                durationMs = 420,
                formatter = { formatShortDuration(it * 1000L) },
            )
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(19.dp),
        )
    }
}
