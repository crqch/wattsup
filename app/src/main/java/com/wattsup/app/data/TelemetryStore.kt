package com.wattsup.app.data

import android.content.Context
import com.wattsup.app.domain.DetectorTelemetryCodec
import com.wattsup.app.domain.TelemetrySession
import com.wattsup.app.domain.TelemetrySessionInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local-only storage for temporary detector telemetry sessions. Files live in the app's external
 * files directory under `telemetry/` (falling back to internal files) so they can be exported via
 * the system document picker or pulled from a debug build. Numeric telemetry only: no camera frames
 * or images are ever written here.
 */
object TelemetryStore {

    private const val DIRECTORY_NAME = "telemetry"
    private const val FILE_PREFIX = "wattsup-telemetry-"
    private const val FILE_SUFFIX = ".json"

    fun directory(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, DIRECTORY_NAME).apply { mkdirs() }
    }

    fun fileNameFor(session: TelemetrySession): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
            .format(Date(session.meta.startedAtWallMs))
        val shortId = session.meta.sessionId.filter { it.isLetterOrDigit() }.take(8).ifEmpty { "session" }
        return "$FILE_PREFIX$stamp-$shortId$FILE_SUFFIX"
    }

    fun saveSession(context: Context, session: TelemetrySession): TelemetrySessionInfo? {
        val dir = directory(context)
        val json = DetectorTelemetryCodec.encode(session)
        val file = File(dir, fileNameFor(session))
        file.writeText(json, Charsets.UTF_8)
        prune(dir)
        return TelemetrySessionInfo(
            fileName = file.name,
            savedAtMs = session.meta.startedAtWallMs,
            sizeBytes = file.length(),
        )
    }

    fun listSessions(context: Context): List<TelemetrySessionInfo> {
        val dir = directory(context)
        val files = dir.listFiles { file ->
            file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(FILE_SUFFIX)
        } ?: return emptyList()
        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                TelemetrySessionInfo(
                    fileName = file.name,
                    savedAtMs = file.lastModified(),
                    sizeBytes = file.length(),
                )
            }
    }

    fun readSession(context: Context, fileName: String): String? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        if (!fileName.startsWith(FILE_PREFIX) || !fileName.endsWith(FILE_SUFFIX)) return null
        val file = File(directory(context), fileName)
        if (!file.isFile) return null
        return file.readText(Charsets.UTF_8)
    }

    fun deleteAll(context: Context) {
        val dir = directory(context)
        dir.listFiles { file -> file.isFile && file.name.endsWith(FILE_SUFFIX) }?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    private fun prune(dir: File) {
        val files = dir.listFiles { file ->
            file.isFile && file.name.startsWith(FILE_PREFIX) && file.name.endsWith(FILE_SUFFIX)
        } ?: return
        if (files.size <= DetectorTelemetryCodec.MAX_SESSIONS) return
        files.sortedBy { it.lastModified() }
            .take(files.size - DetectorTelemetryCodec.MAX_SESSIONS)
            .forEach { runCatching { it.delete() } }
    }
}
