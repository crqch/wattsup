package com.wattsup.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.WeekStart
import com.wattsup.app.domain.Workout
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real AppWidget bitmap at the launcher sizes used by the widget picker and
 * home-screen cells, checks the output is non-empty and writes review captures to
 * `app/build/outputs/roborazzi/`.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class WidgetRendererTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        context = ApplicationProvider.getApplicationContext()
    }

    private val today = LocalDate.of(2026, 12, 18)

    private fun epoch(date: LocalDate, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute)
            .toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun workout(id: String, date: LocalDate, reps: Int): Workout {
        val completed = epoch(date, 16)
        return Workout(
            id = id,
            startedAt = completed - 61_000L,
            completedAt = completed,
            localDate = date.toString(),
            reps = reps,
            sets = listOf(reps),
            durationMs = 60_000L,
            restMs = 0L,
        )
    }

    private fun sampleHeatmap() = HeatmapCalculator.compute(
        workouts = listOf(
            workout("today", today, 28),
            workout("thu", today.minusDays(1), 18),
            workout("wed", today.minusDays(2), 24),
            workout("tue", today.minusDays(3), 14),
            workout("sun", today.minusDays(5), 12),
            workout("nov", LocalDate.of(2026, 11, 30), 20),
            workout("oct", LocalDate.of(2026, 10, 12), 24),
        ),
        today = today,
        weekStart = WeekStart.SUNDAY,
        trackingSince = LocalDate.of(2026, 11, 1),
    )

    private fun render(name: String, widthDp: Float, heightDp: Float): Bitmap {
        val bitmap = PushupHeatmapRenderer.render(
            context = context,
            heatmap = sampleHeatmap(),
            widthDp = widthDp,
            heightDp = heightDp,
        )
        val outDir = File("build/outputs/roborazzi").apply { mkdirs() }
        FileOutputStream(File(outDir, "$name.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        return bitmap
    }

    private fun assertHasVisiblePixels(bitmap: Bitmap) {
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        assertTrue(pixels.any { Color.alpha(it) > 0 && it != Color.BLACK })
        assertEquals(Color.TRANSPARENT, pixels[0])
    }

    @Test
    fun wideFourByTwoRendersCleanly() {
        val bitmap = render("widget-wide-4x2", 320f, 130f)
        assertHasVisiblePixels(bitmap)
        assertEquals(640, bitmap.width)
        assertEquals(260, bitmap.height)
    }

    @Test
    fun stackedFourByThreeRendersCleanly() {
        val bitmap = render("widget-stacked-4x3", 320f, 200f)
        assertHasVisiblePixels(bitmap)
    }

    @Test
    fun compactTwoByTwoRendersCleanly() {
        val bitmap = render("widget-compact-2x2", 160f, 160f)
        assertHasVisiblePixels(bitmap)
    }

    @Test
    fun squareThreeByThreeRendersCleanly() {
        val bitmap = render("widget-square-3x3", 220f, 220f)
        assertHasVisiblePixels(bitmap)
    }
}
