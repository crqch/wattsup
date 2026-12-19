package com.wattsup.app.data

import android.content.Intent
import com.wattsup.app.domain.BackupCodec
import com.wattsup.app.domain.BackupException
import com.wattsup.app.domain.BackupPayload
import com.wattsup.app.domain.Workout
import java.time.LocalDate

/** A validated backup downloaded from Google Drive and ready for confirmation. */
data class GoogleDriveRestore(
    val file: DriveBackupFile,
    val payload: BackupPayload,
) {
    val workouts: List<Workout> get() = payload.workouts
    val effectiveTrackingSince: LocalDate
        get() = BackupCodec.effectiveTrackingSince(payload.trackingSince, payload.workouts)
    val totalReps: Int get() = workouts.sumOf { it.reps }
}

/** High-level Google Drive backup contract used by the ViewModel and injectable in tests. */
interface GoogleDriveGateway {
    suspend fun authorize(): DriveAuthOutcome
    fun parseAuthorizationResult(data: Intent?): DriveAuthOutcome
    fun saveBackup(accessToken: String, json: String): DriveApiResult<DriveBackupFile>
    fun loadBackup(accessToken: String): DriveApiResult<GoogleDriveRestore>
}

/**
 * Wires on-device Google authorization to the Drive REST client. Backups use the same
 * [BackupCodec] schema as local export/import, so a Drive restore validates exactly like a file.
 */
class GoogleDriveClient(
    private val auth: GoogleDriveAuth,
    private val api: GoogleDriveApi,
) : GoogleDriveGateway {
    override suspend fun authorize(): DriveAuthOutcome = auth.authorize()

    override fun parseAuthorizationResult(data: Intent?): DriveAuthOutcome = auth.resultFromActivity(data)

    override fun saveBackup(accessToken: String, json: String): DriveApiResult<DriveBackupFile> {
        return when (val found = api.findBackup(accessToken)) {
            is DriveApiResult.Success -> api.uploadBackup(
                accessToken = accessToken,
                json = json,
                existingFileId = found.value?.id,
            )
            is DriveApiResult.AuthExpired -> found
            is DriveApiResult.Failure -> found
        }
    }

    override fun loadBackup(accessToken: String): DriveApiResult<GoogleDriveRestore> {
        val file = when (val found = api.findBackup(accessToken)) {
            is DriveApiResult.Success -> found.value
                ?: return DriveApiResult.Failure("no watts up backup found in google drive.")
            is DriveApiResult.AuthExpired -> return found
            is DriveApiResult.Failure -> return found
        }
        val text = when (val downloaded = api.downloadBackup(accessToken, file.id)) {
            is DriveApiResult.Success -> downloaded.value
            is DriveApiResult.AuthExpired -> return downloaded
            is DriveApiResult.Failure -> return downloaded
        }
        val payload = try {
            BackupCodec.decode(text)
        } catch (error: BackupException) {
            return DriveApiResult.Failure(
                "the backup in google drive isn't a valid watts up backup: ${error.message}",
            )
        }
        return DriveApiResult.Success(GoogleDriveRestore(file = file, payload = payload))
    }
}
