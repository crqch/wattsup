package com.wattsup.app.data

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/** The narrow Drive scope: the app can only see files it creates or the user opens with it. */
const val GOOGLE_DRIVE_FILE_SCOPE: String = "https://www.googleapis.com/auth/drive.file"

/** Result of an on-device Google authorization attempt for Google Drive backup. */
sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class ResolutionRequired(val intentSender: IntentSender) : DriveAuthOutcome
    data object Cancelled : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

/**
 * On-device Google authorization. No tokens are persisted by watts up: each Drive action asks
 * Play services for a short-lived access token, which it can return silently after first consent.
 */
interface GoogleDriveAuth {
    suspend fun authorize(): DriveAuthOutcome

    /** Reads the result of the consent activity launched for [DriveAuthOutcome.ResolutionRequired]. */
    fun resultFromActivity(data: Intent?): DriveAuthOutcome
}

class PlayServicesGoogleDriveAuth(context: Context) : GoogleDriveAuth {
    private val appContext = context.applicationContext

    private val authorizationClient
        get() = Identity.getAuthorizationClient(appContext)

    override suspend fun authorize(): DriveAuthOutcome {
        val availability = GoogleApiAvailability.getInstance()
        if (availability.isGooglePlayServicesAvailable(appContext) != ConnectionResult.SUCCESS) {
            return DriveAuthOutcome.Failed(
                "google play services isn't available on this device. use export data to save a backup file instead.",
            )
        }
        val request = AuthorizationRequest.Builder()
            .setRequestedScopes(listOf(Scope(GOOGLE_DRIVE_FILE_SCOPE)))
            .build()
        return try {
            authorizationClient.authorize(request).awaitTask().fold(
                onSuccess = { authorizeResultToOutcome(it) },
                onFailure = { authErrorToOutcome(it) },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            authErrorToOutcome(error)
        }
    }

    override fun resultFromActivity(data: Intent?): DriveAuthOutcome {
        if (data == null) return DriveAuthOutcome.Cancelled
        return try {
            authorizeResultToOutcome(authorizationClient.getAuthorizationResultFromIntent(data))
        } catch (error: ApiException) {
            authErrorToOutcome(error)
        } catch (_: Exception) {
            DriveAuthOutcome.Failed("google sign-in didn't finish. try again.")
        }
    }

    private fun authorizeResultToOutcome(result: AuthorizationResult): DriveAuthOutcome {
        if (result.hasResolution()) {
            val pendingIntent = result.pendingIntent
            return if (pendingIntent != null) {
                DriveAuthOutcome.ResolutionRequired(pendingIntent.intentSender)
            } else {
                DriveAuthOutcome.Failed("google sign-in couldn't be opened. try again.")
            }
        }
        val token = result.accessToken
        return if (!token.isNullOrBlank()) {
            DriveAuthOutcome.Authorized(token)
        } else {
            DriveAuthOutcome.Failed("google didn't return an access token. try again.")
        }
    }

    private fun authErrorToOutcome(error: Throwable): DriveAuthOutcome {
        if (error is CancellationException) return DriveAuthOutcome.Cancelled
        if (error is ApiException) {
            return when (error.statusCode) {
                CommonStatusCodes.CANCELED -> DriveAuthOutcome.Cancelled
                CommonStatusCodes.NETWORK_ERROR -> DriveAuthOutcome.Failed(
                    "couldn't reach google. check your connection and try again.",
                )
                CommonStatusCodes.TIMEOUT -> DriveAuthOutcome.Failed(
                    "google sign-in timed out. try again.",
                )
                CommonStatusCodes.DEVELOPER_ERROR -> DriveAuthOutcome.Failed(
                    "google sign-in isn't configured for this build yet. register the android oauth client for this package and signing certificate.",
                )
                else -> DriveAuthOutcome.Failed("google sign-in failed (${error.statusCode}). try again.")
            }
        }
        val message = error.message
        return DriveAuthOutcome.Failed(
            if (message.isNullOrBlank()) "google sign-in failed. try again." else "google sign-in failed: $message",
        )
    }
}

private suspend fun <T> Task<T>.awaitTask(): Result<T> = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value ->
        if (continuation.isActive) continuation.resume(Result.success(value))
    }
    addOnFailureListener { error ->
        if (continuation.isActive) continuation.resume(Result.failure(error))
    }
    addOnCanceledListener {
        if (continuation.isActive) {
            continuation.resume(Result.failure(CancellationException("google sign-in was canceled")))
        }
    }
}
