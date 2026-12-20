package com.wattsup.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.wattsup.app.data.CameraPerformanceProbe
import com.wattsup.app.data.GlobalApi
import com.wattsup.app.data.GlobalRepository
import com.wattsup.app.data.GoogleDriveApi
import com.wattsup.app.data.GoogleDriveClient
import com.wattsup.app.data.GoogleDriveGateway
import com.wattsup.app.data.PlayServicesGoogleDriveAuth
import com.wattsup.app.data.ReminderScheduler
import com.wattsup.app.data.SettingsRepository
import com.wattsup.app.data.StreakFreezeRepository
import com.wattsup.app.data.WorkoutRepository
import com.wattsup.app.data.db.WattsDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency graph. Everything is lazy so process starts that only need one piece (for
 * example [BootReceiver] rescheduling a reminder) don't build the database, network stack or UI.
 */
class AppContainer(
    context: Context,
    defaultServerUrl: String,
    /** Optional override for tests; production builds use Play services auth and Drive REST. */
    driveGateway: GoogleDriveGateway? = null,
) {
    val appContext: Context = context.applicationContext
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        // One-shot first-launch detector throughput probe; persisted for the camera pipeline.
        CameraPerformanceProbe.ensureMeasured(appContext, applicationScope)
    }

    private val database: WattsDatabase by lazy {
        Room.databaseBuilder(appContext, WattsDatabase::class.java, "wattsup.db")
            .addMigrations(WattsDatabase.MIGRATION_1_2)
            .build()
    }

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(
            produceFile = { appContext.preferencesDataStoreFile("watts_settings") },
        )
    }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(database.workoutDao(), database.pendingDao())
    }

    val streakFreezeRepository: StreakFreezeRepository by lazy {
        StreakFreezeRepository(database.streakFreezeDao())
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(
            dataStore = dataStore,
            defaultServerUrl = defaultServerUrl,
            scope = applicationScope,
        )
    }

    val globalRepository: GlobalRepository by lazy {
        GlobalRepository(
            settingsRepository = settingsRepository,
            workoutRepository = workoutRepository,
            api = GlobalApi(),
            scope = applicationScope,
        )
    }

    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(appContext) }

    val googleDrive: GoogleDriveGateway by lazy {
        driveGateway ?: GoogleDriveClient(
            auth = PlayServicesGoogleDriveAuth(appContext),
            api = GoogleDriveApi(),
        )
    }
}
