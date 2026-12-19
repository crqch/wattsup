package com.wattsup.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import androidx.room.Room
import com.wattsup.app.MainActivity
import com.wattsup.app.R
import com.wattsup.app.data.db.WattsDatabase
import com.wattsup.app.data.db.toDomain
import com.wattsup.app.domain.HeatmapCalculator
import com.wattsup.app.domain.PushupHeatmap
import com.wattsup.app.domain.WeekStart
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Home-screen widget showing today's push-ups, streak and a responsive recent-weeks heatmap.
 *
 * The provider is completely stateless: every update opens the Room database off the main thread,
 * renders a Bitmap per widget size and pushes a RemoteViews containing that Bitmap. Call
 * [requestRefresh] after workouts change to refresh all placed widgets.
 */
class PushupHeatmapWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val ids = appWidgetIds.filter { it > 0 }.toIntArray()
        if (ids.isEmpty()) return
        refreshWidgets(context, appWidgetManager, ids, optionsById = null)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        if (appWidgetId <= 0) return
        refreshWidgets(
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = intArrayOf(appWidgetId),
            optionsById = mapOf(appWidgetId to newOptions),
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val explicitIds = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                ?.filter { it > 0 }
                ?.toIntArray()
                ?.takeIf { it.isNotEmpty() }
            val ids = explicitIds ?: widgetIds(context)
            if (ids.isNotEmpty()) {
                refreshWidgets(context, manager, ids, optionsById = null)
            }
            return
        }
        super.onReceive(context, intent)
    }

    private fun refreshWidgets(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
        optionsById: Map<Int, Bundle>?,
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val heatmap = loadHeatmap(appContext)
                val contentDescription = describeHeatmap(appContext, heatmap)
                for (widgetId in appWidgetIds) {
                    val pushedOptions = optionsById?.get(widgetId)
                    val hostOptions = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                    val options = when {
                        pushedOptions != null && pushedOptions.hasDimensions() -> pushedOptions
                        hostOptions != null && hostOptions.hasDimensions() -> hostOptions
                        pushedOptions != null -> pushedOptions
                        else -> hostOptions
                    }
                    val sizeMapOptions = pushedOptions?.takeIf { it.widgetSizes().isNotEmpty() } ?: hostOptions
                    val updatedWithSizeMap = updateWithSizeMap(
                        context = appContext,
                        appWidgetManager = appWidgetManager,
                        widgetId = widgetId,
                        options = sizeMapOptions,
                        heatmap = heatmap,
                        contentDescription = contentDescription,
                    )
                    if (updatedWithSizeMap) continue
                    val size = options.toWidgetSize(appContext)
                    val views = renderRemoteViews(appContext, heatmap, contentDescription, size) ?: continue
                    runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
                }
            } catch (error: Throwable) {
                Log.w(TAG, "Unable to refresh push-up heatmap widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun loadHeatmap(context: Context): PushupHeatmap {
        val workouts = try {
            val database = Room.databaseBuilder(
                context.applicationContext,
                WattsDatabase::class.java,
                DATABASE_NAME,
            ).build()
            try {
                database.workoutDao().getAll().map { it.toDomain() }
            } finally {
                database.close()
            }
        } catch (error: Exception) {
            // A corrupt or unreadable local database should show a calm empty state, not crash.
            Log.w(TAG, "Unable to read workouts for widget; rendering empty heatmap", error)
            emptyList()
        }
        return HeatmapCalculator.compute(
            workouts = workouts,
            today = LocalDate.now(),
            weeks = HeatmapCalculator.DEFAULT_WEEKS,
            weekStart = WeekStart.forLocale(),
        )
    }

    private fun describeHeatmap(context: Context, heatmap: PushupHeatmap): String =
        context.getString(
            R.string.widget_pushup_heatmap_content_description_format,
            heatmap.todayReps(),
            heatmap.currentStreak,
            heatmap.activeDays,
        )

    /**
     * On Android 12+ launchers can supply the exact list of sizes the widget is shown at (for
     * example portrait and landscape). Rendering one bitmap per size and letting the system pick
     * the matching RemoteViews keeps square cells square on first placement, resize and rotation.
     */
    private fun updateWithSizeMap(
        context: Context,
        appWidgetManager: AppWidgetManager,
        widgetId: Int,
        options: Bundle?,
        heatmap: PushupHeatmap,
        contentDescription: String,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val sizes = options?.widgetSizes().orEmpty()
        if (sizes.isEmpty()) return false
        val mapping = LinkedHashMap<SizeF, RemoteViews>()
        for (size in sizes) {
            val views = renderRemoteViews(
                context = context,
                heatmap = heatmap,
                contentDescription = contentDescription,
                widthDp = size.width,
                heightDp = size.height,
            ) ?: continue
            mapping[size] = views
        }
        if (mapping.isEmpty()) return false
        return runCatching { appWidgetManager.updateAppWidget(widgetId, RemoteViews(mapping)) }.isSuccess
    }

    private fun renderRemoteViews(
        context: Context,
        heatmap: PushupHeatmap,
        contentDescription: String,
        size: WidgetSize,
    ): RemoteViews? {
        val bitmap = runCatching {
            PushupHeatmapRenderer.render(
                context = context,
                heatmap = heatmap,
                widthDp = size.widthDp,
                heightDp = size.heightDp,
            )
        }.getOrNull() ?: return null
        return runCatching { buildRemoteViews(context, bitmap, contentDescription) }.getOrNull()
    }

    private fun renderRemoteViews(
        context: Context,
        heatmap: PushupHeatmap,
        contentDescription: String,
        widthDp: Float,
        heightDp: Float,
    ): RemoteViews? = renderRemoteViews(
        context = context,
        heatmap = heatmap,
        contentDescription = contentDescription,
        size = WidgetGeometry.sanitize(widthDp, heightDp),
    )

    @Suppress("DEPRECATION")
    private fun Bundle.widgetSizes(): List<SizeF> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return emptyList()
        val raw = runCatching {
            getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }.getOrNull()
        return raw.orEmpty().filter { it.width > 0f && it.height > 0f }
    }

    private fun buildRemoteViews(
        context: Context,
        bitmap: Bitmap,
        contentDescription: String,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pushup_heatmap)
        views.setImageViewBitmap(R.id.widget_image, bitmap)
        views.setContentDescription(R.id.widget_image, contentDescription)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openApp)
        views.setOnClickPendingIntent(R.id.widget_image, openApp)
        return views
    }

    private fun Bundle?.toWidgetSize(context: Context): WidgetSize {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return WidgetGeometry.sizeFromOptions(
            minWidthDp = this?.dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
            maxWidthDp = this?.dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            minHeightDp = this?.dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
            maxHeightDp = this?.dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            portrait = portrait,
        )
    }

    private fun Bundle.dimensionDp(key: String): Float? {
        val raw = runCatching { get(key) }.getOrNull()
        val value = when (raw) {
            is Number -> raw.toFloat()
            else -> runCatching { getInt(key, 0).toFloat() }.getOrDefault(0f)
        }
        return value.takeIf { it.isFinite() && it > 0f }
    }

    private fun Bundle.hasDimensions(): Boolean {
        val hasWidth = dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) != null ||
            dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) != null
        val hasHeight = dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) != null ||
            dimensionDp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) != null
        return hasWidth && hasHeight
    }

    companion object {
        private const val TAG = "PushupHeatmapWidget"
        private const val DATABASE_NAME = "wattsup.db"

        /** Internal broadcast action used by [requestRefresh] to redraw all placed widgets. */
        const val ACTION_REFRESH = "com.wattsup.app.widget.action.REFRESH"

        /**
         * Requests a redraw of every placed push-up heatmap widget. Safe to call from any thread
         * and from app code after workouts are added, changed or removed.
         */
        @JvmStatic
        fun requestRefresh(context: Context) {
            val appContext = context.applicationContext
            val ids = widgetIds(appContext)
            if (ids.isEmpty()) return
            val intent = Intent(appContext, PushupHeatmapWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(intent)
        }

        private fun widgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, PushupHeatmapWidgetProvider::class.java)
            return runCatching { manager.getAppWidgetIds(component) }
                .getOrDefault(IntArray(0))
                .filter { it > 0 }
                .toIntArray()
        }
    }
}
