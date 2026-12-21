package com.wattsup.app.ui.components

import android.content.Context
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewRootForInspector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.wattsup.app.R
import com.wattsup.app.ui.theme.WattsTheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SheetValue {
    Hidden,
    PartiallyExpanded,
    Expanded,
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * Lets content inside a [WattsBottomSheet] close the drawer with its slide-down animation before
 * invoking the parent's dismiss callback, instead of removing the dialog instantly.
 */
@Stable
class SheetDismissHandle {
    internal var dismissAction: (after: (() -> Unit)?) -> Unit = {}

    fun dismiss() {
        dismissAction(null)
    }

    fun dismissThen(action: () -> Unit) {
        dismissAction(action)
    }
}

val LocalSheetDismiss = staticCompositionLocalOf<SheetDismissHandle?> { null }

@Composable
fun rememberSheetDismiss(fallback: () -> Unit): () -> Unit {
    val handle = LocalSheetDismiss.current
    return if (handle != null) {
        { handle.dismiss() }
    } else {
        fallback
    }
}

@Composable
fun rememberSheetDismissThen(): (() -> Unit) -> Unit {
    val handle = LocalSheetDismiss.current
    return if (handle != null) {
        { action -> handle.dismissThen(action) }
    } else {
        { action -> action() }
    }
}

/**
 * Bottom drawer used for contextual details and confirmations. Slides up from the bottom edge with
 * a drag handle and dismisses on scrim tap, system Back or predictive back. Its offset is shared
 * with the root card-stack host continuously so the app zoom follows drags, settling animations
 * and predictive back progress frame for frame.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WattsBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = WattsTheme.colors.surface,
    contentColor: Color = WattsTheme.colors.ink,
    handleColor: Color = WattsTheme.colors.inkFaint.copy(alpha = 0.55f),
    partiallyExpanded: Boolean = false,
    fillAvailableHeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = LocalDensity.current
    val positionalThresholdPx = with(density) { 56.dp.toPx() }
    val velocityThresholdPx = with(density) { 125.dp.toPx() }
    val decaySpec = rememberSplineBasedDecay<Float>()
    val state = remember(partiallyExpanded, positionalThresholdPx, velocityThresholdPx, decaySpec) {
        AnchoredDraggableState(
            initialValue = SheetValue.Hidden,
            positionalThreshold = { positionalThresholdPx },
            velocityThreshold = { velocityThresholdPx },
            snapAnimationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            decayAnimationSpec = decaySpec,
        )
    }

    val scope = rememberCoroutineScope()
    val currentOnDismiss = rememberUpdatedState(onDismissRequest)
    val backdrop = LocalSheetBackdrop.current
    val backdropHandle = remember { arrayOfNulls<SheetBackdropHandle>(1) }
    DisposableEffect(backdrop) {
        val handle = backdrop?.attach()
        backdropHandle[0] = handle
        onDispose {
            handle?.detach()
            if (backdropHandle[0] === handle) backdropHandle[0] = null
        }
    }

    val predictiveBack = remember { Animatable(0f) }
    val predictiveTarget = remember { mutableStateOf<SheetValue?>(null) }
    val predictiveStart = remember { mutableFloatStateOf(0f) }
    val dismissing = remember { mutableStateOf(false) }
    val dismissNotified = remember { mutableStateOf(false) }
    val showInitiated = remember { mutableStateOf(false) }
    val openness = remember { mutableFloatStateOf(0f) }
    val sawNotHidden = remember { booleanArrayOf(false) }
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetDismiss = remember { SheetDismissHandle() }

    fun notifyDismiss() {
        if (!dismissNotified.value) {
            dismissNotified.value = true
            currentOnDismiss.value()
        }
    }

    SheetDialog {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
        ) {
            val fullHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            var sheetHeightPx by remember { mutableIntStateOf(0) }
            val anchors: DraggableAnchors<SheetValue>? = remember(fullHeightPx, sheetHeightPx, partiallyExpanded) {
                if (sheetHeightPx <= 0) {
                    null
                } else {
                    DraggableAnchors<SheetValue> {
                        SheetValue.Hidden at fullHeightPx
                        if (partiallyExpanded && sheetHeightPx > fullHeightPx / 2f) {
                            SheetValue.PartiallyExpanded at fullHeightPx / 2f
                        }
                        SheetValue.Expanded at max(0f, fullHeightPx - sheetHeightPx)
                    }
                }
            }
            val ready = anchors != null

            val requestDismiss: ((() -> Unit)?) -> Unit = { after ->
                if (!dismissing.value) {
                    dismissing.value = true
                    scope.launch {
                        state.animateTo(SheetValue.Hidden)
                        after?.invoke()
                        notifyDismiss()
                    }
                }
            }
            SideEffect {
                sheetDismiss.dismissAction = { after -> requestDismiss(after) }
            }

            // Keep anchors fitted to the current window and content height, then slide open once.
            LaunchedEffect(anchors, state) {
                val currentAnchors = anchors ?: return@LaunchedEffect
                val safeTarget = when (state.targetValue) {
                    SheetValue.Hidden -> SheetValue.Hidden
                    SheetValue.PartiallyExpanded ->
                        when {
                            currentAnchors.hasAnchorFor(SheetValue.PartiallyExpanded) -> SheetValue.PartiallyExpanded
                            currentAnchors.hasAnchorFor(SheetValue.Expanded) -> SheetValue.Expanded
                            else -> SheetValue.Hidden
                        }
                    SheetValue.Expanded ->
                        when {
                            currentAnchors.hasAnchorFor(SheetValue.Expanded) -> SheetValue.Expanded
                            currentAnchors.hasAnchorFor(SheetValue.PartiallyExpanded) -> SheetValue.PartiallyExpanded
                            else -> SheetValue.Hidden
                        }
                }
                state.updateAnchors(currentAnchors, safeTarget)
                if (!showInitiated.value) {
                    showInitiated.value = true
                    val target = if (currentAnchors.hasAnchorFor(SheetValue.PartiallyExpanded)) {
                        SheetValue.PartiallyExpanded
                    } else {
                        SheetValue.Expanded
                    }
                    state.animateTo(target)
                }
            }

            // Dragging or dismissing through the sheet state ends at Hidden. Notify the caller only
            // after the animation has fully settled (not on the initial hidden layout pass).
            LaunchedEffect(state, anchors) {
                val currentAnchors = anchors ?: return@LaunchedEffect
                val hidden = currentAnchors.positionOf(SheetValue.Hidden)
                snapshotFlow {
                    val offset = state.offset
                    val atHidden = !offset.isNaN() && !hidden.isNaN() && abs(offset - hidden) < 1f
                    Triple(state.settledValue, state.isAnimationRunning, atHidden)
                }.collect { (settled, running, atHidden) ->
                    val offset = state.offset
                    if (!offset.isNaN() && !hidden.isNaN() && offset < hidden - 1f) {
                        sawNotHidden[0] = true
                    }
                    if (
                        showInitiated.value &&
                        sawNotHidden[0] &&
                        !running &&
                        atHidden &&
                        settled == SheetValue.Hidden
                    ) {
                        notifyDismiss()
                    }
                }
            }

            // Push live openness (normal drag/animation or predictive back preview) to the scrim
            // and the root backdrop on every frame.
            LaunchedEffect(state, anchors, fullHeightPx, sheetHeightPx) {
                val currentAnchors = anchors ?: return@LaunchedEffect
                val hidden = currentAnchors.positionOf(SheetValue.Hidden)
                val partial = currentAnchors.positionOf(SheetValue.PartiallyExpanded)
                val expanded = currentAnchors.positionOf(SheetValue.Expanded)
                val openAnchor = if (!partial.isNaN()) partial else expanded
                val range = (hidden - openAnchor).coerceAtLeast(1f)
                snapshotFlow {
                    val target = predictiveTarget.value
                    val base = state.offset
                    if (target != null && !base.isNaN()) {
                        val end = currentAnchors.positionOf(target)
                        if (!end.isNaN()) {
                            lerpFloat(predictiveStart.floatValue, end, predictiveBack.value.coerceIn(0f, 1f))
                        } else {
                            base
                        }
                    } else if (base.isNaN()) {
                        hidden
                    } else {
                        base
                    }
                }.collect { offset ->
                    val fraction = ((hidden - offset) / range).coerceIn(0f, 1f)
                    openness.floatValue = fraction
                    backdropHandle[0]?.setProgress(fraction)
                }
            }

            val effectiveOffset: () -> Float = {
                val target = predictiveTarget.value
                val base = state.offset
                if (target != null && anchors != null && !base.isNaN()) {
                    val end = anchors.positionOf(target)
                    if (!end.isNaN()) {
                        lerpFloat(predictiveStart.floatValue, end, predictiveBack.value.coerceIn(0f, 1f))
                    } else {
                        base
                    }
                } else if (base.isNaN()) {
                    fullHeightPx
                } else {
                    base
                }
            }

            PredictiveBackHandler(enabled = ready && !dismissing.value) { backEvents ->
                val start = if (!state.offset.isNaN()) state.offset else fullHeightPx
                val collapseToPartial =
                    state.settledValue == SheetValue.Expanded &&
                        anchors?.hasAnchorFor(SheetValue.PartiallyExpanded) == true
                val target = if (collapseToPartial) SheetValue.PartiallyExpanded else SheetValue.Hidden
                val end = anchors?.positionOf(target) ?: start
                predictiveStart.floatValue = start
                predictiveTarget.value = target
                predictiveBack.snapTo(0f)
                try {
                    backEvents.collect { event ->
                        predictiveBack.snapTo(event.progress.coerceIn(0f, 1f))
                    }
                } catch (cancelled: CancellationException) {
                    withContext(NonCancellable) {
                        predictiveBack.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                        )
                        predictiveTarget.value = null
                        predictiveBack.snapTo(0f)
                    }
                    throw cancelled
                }

                val committedOffset = lerpFloat(
                    start,
                    end,
                    predictiveBack.value.coerceIn(0f, 1f),
                )
                if (target == SheetValue.Hidden) dismissing.value = true
                scope.launch {
                    state.anchoredDrag { dragTo(committedOffset) }
                    predictiveTarget.value = null
                    predictiveBack.snapTo(0f)
                    state.animateTo(target)
                    if (target == SheetValue.Hidden) notifyDismiss()
                }
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = openness.floatValue.coerceIn(0f, 1f) }
                    .background(Color.Black.copy(alpha = 0.50f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        enabled = ready,
                        onClickLabel = "close sheet",
                        onClick = { requestDismiss(null) },
                    )
                    .semantics { contentDescription = "close sheet" },
            )

            Surface(
                modifier = modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .nestedScroll(
                        remember(state) {
                            sheetNestedScrollConnection(state = state, scope = scope)
                        },
                    )
                    .offset { IntOffset(0, effectiveOffset().roundToInt()) }
                    .anchoredDraggable(
                        state = state,
                        orientation = Orientation.Vertical,
                        enabled = ready && !dismissing.value,
                    )
                    .onSizeChanged { sheetHeightPx = it.height }
                    .semantics { paneTitle = "bottom sheet" },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = containerColor,
                contentColor = contentColor,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .then(if (fillAvailableHeight) Modifier.statusBarsPadding() else Modifier)
                            .padding(top = 12.dp, bottom = 10.dp)
                            .width(40.dp)
                            .height(4.dp)
                            .background(handleColor, RoundedCornerShape(percent = 50)),
                    )
                    CompositionLocalProvider(LocalSheetDismiss provides sheetDismiss) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (fillAvailableHeight) Modifier.fillMaxHeight() else Modifier)
                                .navigationBarsPadding()
                                .padding(horizontal = 22.dp)
                                .padding(bottom = 24.dp),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun sheetNestedScrollConnection(
    state: AnchoredDraggableState<SheetValue>,
    scope: CoroutineScope,
): NestedScrollConnection = object : NestedScrollConnection {
    private fun settleWith(velocity: Float) {
        scope.launch { state.settle(velocity) }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (state.anchors.size == 0) return Offset.Zero
        val delta = available.y
        return if (delta < 0f && source == NestedScrollSource.UserInput) {
            Offset(0f, state.dispatchRawDelta(delta))
        } else {
            Offset.Zero
        }
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (state.anchors.size == 0) return Offset.Zero
        return if (source == NestedScrollSource.UserInput) {
            Offset(0f, state.dispatchRawDelta(available.y))
        } else {
            Offset.Zero
        }
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (state.anchors.size == 0) return Velocity.Zero
        val toFling = available.y
        val currentOffset = state.offset
        val minAnchor = state.anchors.minAnchor()
        return if (toFling < 0f && !currentOffset.isNaN() && currentOffset > minAnchor) {
            settleWith(toFling)
            available
        } else {
            Velocity.Zero
        }
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (state.anchors.size == 0) return Velocity.Zero
        settleWith(available.y)
        return available
    }
}

/**
 * Compose dialog host backed by a non-floating edge-to-edge window theme, mirroring the window
 * setup Material3 used for its modal sheet. This keeps the scrim and sheet spanning the entire
 * display (under the status and navigation bars) so content is never pushed past the bottom edge.
 */
@Composable
private fun SheetDialog(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val composition = rememberCompositionContext()
    val currentContent by rememberUpdatedState(content)
    val dialog = remember(view, density) {
        SheetDialogWrapper(
            context = ContextThemeWrapper(view.context, R.style.WattsSheetDialogTheme),
            composeView = view,
            layoutDirection = layoutDirection,
            density = density,
        ).apply {
            setContent(composition) {
                currentContent()
            }
        }
    }
    DisposableEffect(dialog) {
        dialog.show()
        onDispose {
            dialog.dismiss()
            dialog.disposeComposition()
        }
    }
    SideEffect {
        dialog.updateLayoutDirection(layoutDirection)
    }
}

private class SheetDialogWrapper(
    context: Context,
    private val composeView: View,
    layoutDirection: LayoutDirection,
    density: Density,
) : ComponentDialog(context), ViewRootForInspector {

    private val dialogLayout: SheetDialogLayout

    override val subCompositionView: AbstractComposeView
        get() = dialogLayout

    init {
        setCanceledOnTouchOutside(false)
        val window = window ?: error("Dialog has no window")
        window.requestFeature(Window.FEATURE_NO_TITLE)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(0f)
        window.setWindowAnimations(0)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
        )
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        window.setSoftInputMode(
            if (Build.VERSION.SDK_INT >= 30) {
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            },
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            // The app card sits over a dark backdrop while a drawer is open.
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        dialogLayout = SheetDialogLayout(context, window).apply {
            clipChildren = false
            with(density) { elevation = 8.dp.toPx() }
        }
        setContentView(dialogLayout)
        dialogLayout.setViewTreeLifecycleOwner(composeView.findViewTreeLifecycleOwner())
        dialogLayout.setViewTreeViewModelStoreOwner(composeView.findViewTreeViewModelStoreOwner())
        dialogLayout.setViewTreeSavedStateRegistryOwner(composeView.findViewTreeSavedStateRegistryOwner())
        updateLayoutDirection(layoutDirection)
        // Fallback no-op consumer while our predictive handler is disabled during dismissal.
        onBackPressedDispatcher.addCallback(this) { }
    }

    fun setContent(parent: CompositionContext, children: @Composable () -> Unit) {
        dialogLayout.setContent(parent, children)
    }

    fun updateLayoutDirection(layoutDirection: LayoutDirection) {
        dialogLayout.layoutDirection = when (layoutDirection) {
            LayoutDirection.Ltr -> android.util.LayoutDirection.LTR
            LayoutDirection.Rtl -> android.util.LayoutDirection.RTL
        }
    }

    fun disposeComposition() {
        dialogLayout.disposeComposition()
    }

    override fun cancel() {
        // The sheet drives its own collapse animation and calls onDismissRequest when hidden.
    }
}

@Suppress("ViewConstructor")
private class SheetDialogLayout(
    context: Context,
    override val window: Window,
) : AbstractComposeView(context), DialogWindowProvider {

    private var content: @Composable () -> Unit by mutableStateOf({})

    override var shouldCreateCompositionOnAttachedToWindow: Boolean = false
        private set

    fun setContent(parent: CompositionContext, content: @Composable () -> Unit) {
        setParentCompositionContext(parent)
        this.content = content
        shouldCreateCompositionOnAttachedToWindow = true
        createComposition()
    }

    @Composable
    override fun Content() {
        content()
    }
}
