package com.wattsup.app.ui.components

import android.app.Activity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.wattsup.app.ui.theme.WorkoutBg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Tracks active bottom drawers and their live openness (0 = hidden, 1 = resting open). Drawers are
 * hosted in their own window, so each one reports its offset-driven progress here and the root
 * scales the app card in lockstep with the sheet's drag, animation and predictive back gesture.
 */
@Stable
class SheetBackdropState {
    private val active = mutableMapOf<Int, Float>()
    private var nextId = 0
    private var hostScope: CoroutineScope? = null
    private var exitJob: Job? = null

    var openCount by mutableIntStateOf(0)
        private set

    /** Current card-stack progress (0..1), read only from the root graphics layer. */
    var progress by mutableFloatStateOf(0f)
        internal set

    val isOpen: Boolean get() = openCount > 0

    fun attach(): SheetBackdropHandle {
        val id = nextId++
        exitJob?.cancel()
        exitJob = null
        active[id] = 0f
        openCount = active.size
        progress = active.values.maxOrNull() ?: 0f
        return SheetBackdropHandle(this, id)
    }

    internal fun setHostScope(scope: CoroutineScope?) {
        hostScope = scope
    }

    internal fun update(id: Int, fraction: Float) {
        if (!active.containsKey(id)) return
        exitJob?.cancel()
        exitJob = null
        active[id] = fraction.coerceIn(0f, 1f)
        progress = active.values.maxOrNull() ?: 0f
    }

    internal fun detach(id: Int) {
        if (active.remove(id) == null) return
        openCount = active.size
        if (active.isNotEmpty()) {
            exitJob?.cancel()
            exitJob = null
            progress = active.values.maxOrNull() ?: 0f
            return
        }
        val from = progress
        if (from <= 0.001f) {
            progress = 0f
            return
        }
        val scope = hostScope
        if (scope == null) {
            progress = 0f
            return
        }
        // A sheet can be removed immediately by a button inside it instead of sliding out. In
        // that case zoom the app back in quickly from wherever the card was left.
        exitJob?.cancel()
        exitJob = scope.launch {
            animate(
                initialValue = from,
                targetValue = 0f,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
            progress = 0f
        }
    }

    internal fun disposeHost() {
        exitJob?.cancel()
        exitJob = null
        hostScope = null
    }
}

@Stable
class SheetBackdropHandle internal constructor(
    private val state: SheetBackdropState,
    private val id: Int,
) {
    private var detached = false

    fun setProgress(fraction: Float) {
        if (!detached) state.update(id, fraction)
    }

    fun detach() {
        if (!detached) {
            detached = true
            state.detach(id)
        }
    }
}

val LocalSheetBackdrop = staticCompositionLocalOf<SheetBackdropState?> { null }

/**
 * Root host that applies the iOS-style card-stack modal transition: while a bottom drawer is
 * open, the entire app shrinks toward the center, clips to rounded corners and sits over a
 * near-black backdrop. Its scale follows the drawer's live progress directly so dragging,
 * dismissing and predictive back all move together with no trailing animation.
 */
@Composable
fun SheetBackdropHost(
    state: SheetBackdropState,
    modifier: Modifier = Modifier,
    lightStatusBars: Boolean = false,
    lightNavigationBars: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    DisposableEffect(state) {
        state.setHostScope(scope)
        onDispose { state.disposeHost() }
    }
    val sheetOpen = state.isOpen
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    // The app card recedes over the dark backdrop, so system bar icons stay light
                    // while a drawer is open even in the light theme.
                    isAppearanceLightStatusBars = lightStatusBars && !sheetOpen
                    isAppearanceLightNavigationBars = lightNavigationBars && !sheetOpen
                }
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WorkoutBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("sheetBackdropContent")
                .graphicsLayer {
                    val fraction = state.progress.coerceIn(0f, 1f)
                    val scale = 1f - 0.08f * fraction
                    scaleX = scale
                    scaleY = scale
                    shape = RoundedCornerShape(24.dp * fraction)
                    clip = fraction > 0f
                },
        ) {
            content()
        }
    }
}
