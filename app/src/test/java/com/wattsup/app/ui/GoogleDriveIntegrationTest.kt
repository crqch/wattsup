package com.wattsup.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.AppContainer
import com.wattsup.app.MainViewModel
import com.wattsup.app.data.DriveApiResult
import com.wattsup.app.data.DriveAuthOutcome
import com.wattsup.app.data.DriveBackupFile
import com.wattsup.app.data.GoogleDriveApi
import com.wattsup.app.data.GoogleDriveGateway
import com.wattsup.app.data.GoogleDriveRestore
import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.BackupPayload
import com.wattsup.app.domain.GoogleDriveAction
import com.wattsup.app.domain.GoogleDriveState
import com.wattsup.app.domain.Settings
import com.wattsup.app.domain.Workout
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private class FakeGoogleDriveGateway : GoogleDriveGateway {
    var authorizeOutcome: DriveAuthOutcome = DriveAuthOutcome.Authorized("token-1")
    var parsedOutcome: DriveAuthOutcome = DriveAuthOutcome.Authorized("token-2")
    var saveResult: DriveApiResult<DriveBackupFile> = DriveApiResult.Success(
        DriveBackupFile(
            id = "file-1",
            name = GoogleDriveApi.BACKUP_FILE_NAME,
            modifiedAtMs = Instant.parse("2026-12-19T08:31:00Z").toEpochMilli(),
            sizeBytes = 1_200L,
        ),
    )
    var loadResult: DriveApiResult<GoogleDriveRestore> = DriveApiResult.Failure("no backup configured")

    var saveCalls = 0
    var loadCalls = 0
    var savedToken: String? = null
    var savedJson: String? = null
    var loadedToken: String? = null
    var parseCalls = 0

    override suspend fun authorize(): DriveAuthOutcome = authorizeOutcome

    override fun parseAuthorizationResult(data: Intent?): DriveAuthOutcome {
        parseCalls += 1
        return parsedOutcome
    }

    override fun saveBackup(accessToken: String, json: String): DriveApiResult<DriveBackupFile> {
        saveCalls += 1
        savedToken = accessToken
        savedJson = json
        return saveResult
    }

    override fun loadBackup(accessToken: String): DriveApiResult<GoogleDriveRestore> {
        loadCalls += 1
        loadedToken = accessToken
        return loadResult
    }
}

private fun sampleWorkout(
    id: String,
    localDate: String,
    reps: Int,
    completedAt: Long,
) = Workout(
    id = id,
    startedAt = completedAt - 60_000L,
    completedAt = completedAt,
    localDate = localDate,
    reps = reps,
    sets = listOf(reps),
    durationMs = 50_000L,
    restMs = 0L,
)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class GoogleDriveIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    private fun pump() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        Thread.sleep(25L)
    }

    private fun waitForText(text: String, timeoutMs: Long = 15_000L) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pump()
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return
        }
        throw AssertionError("text not shown: $text")
    }

    private fun waitForBackupMessage(viewModel: MainViewModel, timeoutMs: Long = 12_000L): String? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pump()
            viewModel.backupMessage.value?.let { return it }
        }
        return viewModel.backupMessage.value
    }

    private fun waitForDriveState(
        viewModel: MainViewModel,
        timeoutMs: Long = 12_000L,
        predicate: (GoogleDriveState) -> Boolean,
    ): GoogleDriveState? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pump()
            val current = viewModel.googleDriveState.value
            if (predicate(current)) return current
        }
        return viewModel.googleDriveState.value.takeIf(predicate)
    }

    private fun waitForSettings(
        container: AppContainer,
        timeoutMs: Long = 12_000L,
        predicate: (Settings) -> Boolean,
    ): Settings? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pump()
            val current = runBlocking {
                withTimeoutOrNull(250L) { container.settingsRepository.settings.first() }
            }
            if (current != null && predicate(current)) return current
        }
        return null
    }

    @Test
    fun backupAndRestoreFromGoogleDriveThroughSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeGoogleDriveGateway()
        val container = AppContainer(context, "http://127.0.0.1:1", driveGateway = fake)
        val localWorkout = sampleWorkout(
            id = "11111111-1111-4111-8111-111111111111",
            localDate = "2026-12-13",
            reps = 28,
            completedAt = Instant.parse("2026-12-13T10:00:00Z").toEpochMilli(),
        )
        runBlocking {
            container.settingsRepository.completeOnboarding(false)
            container.settingsRepository.setTrackingSince("2026-12-13")
            container.workoutRepository.saveWorkout(localWorkout, queueContribution = false)
        }
        val viewModel = MainViewModel(container)

        composeRule.setContent {
            Box(modifier = Modifier.fillMaxSize()) { WattsApp(viewModel) }
        }
        waitForText("start workout")
        composeRule.runOnIdle { viewModel.openSettings() }
        waitForText("back up to google drive")

        // Back up: on-device Google authorization returns a token and the JSON backup is uploaded.
        composeRule.onNodeWithText("back up to google drive").performScrollTo().performClick()
        val backupMessage = waitForBackupMessage(viewModel)
        assertEquals(
            "google drive backup saved with 1 workout. calendar starts 2026-12-13.",
            backupMessage,
        )
        assertEquals(1, fake.saveCalls)
        assertEquals("token-1", fake.savedToken)
        val saved = BackupCodec.decode(fake.savedJson.orEmpty())
        assertEquals(LocalDate.of(2026, 12, 13), saved.trackingSince)
        assertEquals(listOf(localWorkout), saved.workouts)
        waitForText(backupMessage!!)
        composeRule.onNodeWithText("ok").performClick()
        assertNull(waitForBackupMessageAfterDismiss(viewModel))

        // Restore: download and validate, show confirmation, cancel keeps local history.
        val remoteWorkout = sampleWorkout(
            id = "22222222-2222-4222-8222-222222222222",
            localDate = "2026-12-10",
            reps = 14,
            completedAt = Instant.parse("2026-12-10T09:00:00Z").toEpochMilli(),
        )
        fake.authorizeOutcome = DriveAuthOutcome.Authorized("token-restore")
        fake.loadResult = DriveApiResult.Success(
            GoogleDriveRestore(
                file = DriveBackupFile(
                    id = "file-123",
                    name = GoogleDriveApi.BACKUP_FILE_NAME,
                    modifiedAtMs = Instant.parse("2026-12-19T08:45:00Z").toEpochMilli(),
                    sizeBytes = 900L,
                ),
                payload = BackupPayload(
                    trackingSince = LocalDate.of(2026, 12, 10),
                    workouts = listOf(remoteWorkout),
                ),
            ),
        )
        composeRule.onNodeWithText("restore from google drive").performScrollTo().performClick()
        waitForText("restore from google drive?")
        assertNotNull(viewModel.googleDriveState.value.restorePreview)
        composeRule.onNode(
            hasText("with 1 workout (14 reps) from google drive.", substring = true),
        ).assertExists()
        assertEquals("token-restore", fake.loadedToken)
        composeRule.onNodeWithText("keep it").performClick()
        assertNotNull(waitForDriveState(viewModel) { it.restorePreview == null })
        assertEquals(1, viewModel.dashboard.value.workouts.size)
        assertEquals(localWorkout.id, viewModel.dashboard.value.workouts.single().id)

        // Restore and confirm: replaces local workouts, restores start date, never queues.
        composeRule.onNodeWithText("restore from google drive").performScrollTo().performClick()
        waitForText("restore from google drive?")
        composeRule.onNodeWithText("restore").performClick()
        val restoreMessage = waitForBackupMessage(viewModel)
        assertEquals(
            "restored 1 workout from google drive. history was replaced and the calendar starts 2026-12-10.",
            restoreMessage,
        )
        assertEquals(1, viewModel.dashboard.value.workouts.size)
        assertEquals(remoteWorkout.id, viewModel.dashboard.value.workouts.single().id)
        assertEquals(14, viewModel.dashboard.value.allTimeReps)
        val restoredSettings = waitForSettings(container) { it.trackingSince == "2026-12-10" }
        assertNotNull(restoredSettings)
        assertEquals(0, runBlocking { container.workoutRepository.pendingCount() })
        assertNull(viewModel.googleDriveState.value.busy)
        waitForText(restoreMessage!!)
        composeRule.onNodeWithText("ok").performClick()
        pump()

        // An unavailable Google Play services environment reports a friendly message and no upload.
        val savesBefore = fake.saveCalls
        fake.authorizeOutcome = DriveAuthOutcome.Failed(
            "google play services isn't available on this device. use export data to save a backup file instead.",
        )
        composeRule.onNodeWithText("back up to google drive").performScrollTo().performClick()
        val failedMessage = waitForBackupMessage(viewModel)
        assertEquals(
            "google play services isn't available on this device. use export data to save a backup file instead.",
            failedMessage,
        )
        assertEquals(savesBefore, fake.saveCalls)
        assertNull(viewModel.googleDriveState.value.busy)
        composeRule.onNodeWithText("ok").performClick()
        assertNull(waitForBackupMessageAfterDismiss(viewModel))
    }

    private fun waitForBackupMessageAfterDismiss(viewModel: MainViewModel): String? {
        val deadline = System.currentTimeMillis() + 4_000L
        while (System.currentTimeMillis() < deadline) {
            pump()
            if (viewModel.backupMessage.value == null) return null
        }
        return viewModel.backupMessage.value
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class GoogleDriveAuthFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun pump() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(100L)
        Thread.sleep(25L)
    }

    private fun waitFor(timeoutMs: Long = 10_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pump()
            if (predicate()) return
        }
        assertTrue("condition not met before timeout", predicate())
    }

    @Test
    fun consentResolutionContinuesThePendingBackup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeGoogleDriveGateway()
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            0,
            Intent("com.wattsup.app.TEST_CONSENT"),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fake.authorizeOutcome = DriveAuthOutcome.ResolutionRequired(pendingIntent.intentSender)
        fake.parsedOutcome = DriveAuthOutcome.Authorized("token-after-consent")
        val container = AppContainer(context, "http://127.0.0.1:1", driveGateway = fake)
        runBlocking {
            container.settingsRepository.completeOnboarding(false)
            container.settingsRepository.setTrackingSince("2026-12-18")
        }
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }

        composeRule.runOnIdle { viewModel.backupToGoogleDrive() }
        waitFor { viewModel.googleDriveAuthIntent.value != null }
        assertEquals(GoogleDriveAction.BACKUP, viewModel.googleDriveState.value.busy)
        assertEquals(0, fake.saveCalls)

        composeRule.runOnIdle {
            viewModel.onGoogleDriveAuthIntentLaunched()
            viewModel.onGoogleDriveAuthResult(Activity.RESULT_OK, Intent("consent-result"))
        }
        waitFor { viewModel.backupMessage.value != null }
        assertEquals(1, fake.parseCalls)
        assertEquals(1, fake.saveCalls)
        assertEquals("token-after-consent", fake.savedToken)
        assertTrue(viewModel.backupMessage.value!!.startsWith("google drive backup saved"))
        assertNull(viewModel.googleDriveState.value.busy)
    }

    @Test
    fun cancelledConsentLeavesSessionIdleWithoutAnErrorDialog() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeGoogleDriveGateway()
        val pendingIntent = android.app.PendingIntent.getActivity(
            context,
            0,
            Intent("com.wattsup.app.TEST_CONSENT"),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fake.authorizeOutcome = DriveAuthOutcome.ResolutionRequired(pendingIntent.intentSender)
        val container = AppContainer(context, "http://127.0.0.1:1", driveGateway = fake)
        runBlocking { container.settingsRepository.completeOnboarding(false) }
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }

        composeRule.runOnIdle { viewModel.restoreFromGoogleDrive() }
        waitFor { viewModel.googleDriveAuthIntent.value != null }
        composeRule.runOnIdle {
            viewModel.onGoogleDriveAuthIntentLaunched()
            viewModel.onGoogleDriveAuthResult(Activity.RESULT_CANCELED, null)
        }
        waitFor { viewModel.googleDriveState.value.busy == null }
        assertEquals(0, fake.parseCalls)
        assertEquals(0, fake.loadCalls)
        assertNull(viewModel.backupMessage.value)
        assertNull(viewModel.googleDriveState.value.restorePreview)
    }

    @Test
    fun aFailedAuthorizationDuringRestoreShowsItsMessage() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fake = FakeGoogleDriveGateway()
        fake.authorizeOutcome = DriveAuthOutcome.Failed("google sign-in isn't configured for this build yet.")
        val container = AppContainer(context, "http://127.0.0.1:1", driveGateway = fake)
        runBlocking { container.settingsRepository.completeOnboarding(false) }
        val viewModel = MainViewModel(container)
        composeRule.setContent { Box(modifier = Modifier.fillMaxSize()) }

        composeRule.runOnIdle { viewModel.restoreFromGoogleDrive() }
        waitFor { viewModel.backupMessage.value != null }
        assertEquals("google sign-in isn't configured for this build yet.", viewModel.backupMessage.value)
        assertEquals(0, fake.loadCalls)
        assertNull(viewModel.googleDriveState.value.busy)
        assertFalse(viewModel.googleDriveState.value.restorePreview != null)
    }
}
