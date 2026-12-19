package com.wattsup.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Thrown for any invalid or unsupported backup. The message is safe to show in the UI. */
class BackupException(message: String) : Exception(message)

data class BackupPayload(
    val trackingSince: LocalDate,
    val workouts: List<Workout>,
)

/**
 * JSON backup format for local workout history and the calendar's tracking start date.
 *
 * Design goals:
 *  - human-readable and stable across app versions (format tag + integer schema version);
 *  - complete history round trip, independent of settings that belong to this install (theme,
 *    reminders, server URL, install ID and opt-in choice stay on the device);
 *  - strict validation so a malformed or foreign file is rejected with a clear message before any
 *    local data is replaced;
 *  - the backup carries `trackingSince`, so importing restores the same calendar limits and
 *    start-date marker. If a file contains workouts older than its declared start date, the
 *    effective start date is normalised back to the earliest workout so nothing is hidden.
 *
 * Imported workouts are never queued for the global counter.
 */
object BackupCodec {
    const val FORMAT = "wattsup-backup"
    const val SCHEMA_VERSION = 1
    const val MAX_WORKOUTS = 50_000
    const val MAX_BACKUP_CHARS = 8_000_000
    private const val MAX_REPS_PER_WORKOUT = 1_000_000
    private const val MAX_SETS_PER_WORKOUT = 1_000
    private const val MAX_DURATION_MS = 7L * 24 * 60 * 60 * 1000

    private val UUID_PATTERN =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")

    private val prettyJson = Json { prettyPrint = true }

    fun effectiveTrackingSince(trackingSince: LocalDate, workouts: List<Workout>): LocalDate {
        val earliest = workouts.mapNotNull { runCatching { LocalDate.parse(it.localDate) }.getOrNull() }.minOrNull()
        return if (earliest != null && earliest.isBefore(trackingSince)) earliest else trackingSince
    }

    fun encode(
        trackingSince: LocalDate,
        workouts: List<Workout>,
        exportedAt: Instant = Instant.now(),
    ): String {
        val effectiveSince = effectiveTrackingSince(trackingSince, workouts)
        val root = buildJsonObject {
            put("format", FORMAT)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", exportedAt.truncatedTo(ChronoUnit.SECONDS).toString())
            put("trackingSince", effectiveSince.toString())
            putJsonArray("workouts") {
                workouts.sortedBy { it.completedAt }.forEach { workout ->
                    addJsonObject {
                        put("id", workout.id)
                        put("startedAt", workout.startedAt)
                        put("completedAt", workout.completedAt)
                        put("localDate", workout.localDate)
                        put("reps", workout.reps)
                        putJsonArray("sets") { workout.sets.forEach { add(it) } }
                        put("durationMs", workout.durationMs)
                        put("restMs", workout.restMs)
                    }
                }
            }
        }
        return prettyJson.encodeToString(JsonObject.serializer(), root)
    }

    fun decode(text: String): BackupPayload {
        if (text.length > MAX_BACKUP_CHARS) {
            throw BackupException("file is too large to be a watts up backup")
        }
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: throw BackupException("file is not valid JSON")
        return decodeObject(root)
    }

    private fun decodeObject(root: JsonObject): BackupPayload {
        if (root.stringOrNull("format") != FORMAT) {
            throw BackupException("not a watts up backup file")
        }
        val version = root.intOrNull("schemaVersion")
            ?: throw BackupException("backup is missing schemaVersion")
        if (version != SCHEMA_VERSION) {
            throw BackupException("unsupported backup version $version")
        }
        val trackingSinceText = root.stringOrNull("trackingSince")
            ?: throw BackupException("backup is missing trackingSince")
        val trackingSince = runCatching { LocalDate.parse(trackingSinceText) }.getOrNull()
            ?: throw BackupException("trackingSince must be an ISO date like 2026-12-18")
        val workoutElements = root["workouts"] as? JsonArray
            ?: throw BackupException("backup is missing the workouts list")
        if (workoutElements.size > MAX_WORKOUTS) {
            throw BackupException("backup has too many workouts (${workoutElements.size})")
        }
        val seenIds = HashSet<String>(workoutElements.size)
        val workouts = workoutElements.mapIndexed { index, element ->
            parseWorkout(element, index, seenIds)
        }
        return BackupPayload(
            trackingSince = effectiveTrackingSince(trackingSince, workouts),
            workouts = workouts,
        )
    }

    private fun parseWorkout(element: JsonElement, index: Int, seenIds: MutableSet<String>): Workout {
        val label = "workout ${index + 1}"
        val obj = element as? JsonObject ?: throw BackupException("$label must be an object")

        val rawId = obj.stringOrNull("id")?.trim()
            ?: throw BackupException("$label is missing its id")
        if (!UUID_PATTERN.matches(rawId)) throw BackupException("$label has an invalid id")
        val id = rawId.lowercase()
        if (!seenIds.add(id)) throw BackupException("backup contains duplicate workout id $id")

        val startedAt = obj.longOrNull("startedAt")
            ?: throw BackupException("$label has an invalid startedAt")
        val completedAt = obj.longOrNull("completedAt")
            ?: throw BackupException("$label has an invalid completedAt")
        if (startedAt < 0L || completedAt <= 0L || startedAt > completedAt) {
            throw BackupException("$label has an impossible time range")
        }

        val localDateText = obj.stringOrNull("localDate")
            ?: throw BackupException("$label is missing localDate")
        val localDate = runCatching { LocalDate.parse(localDateText) }.getOrNull()
            ?: throw BackupException("$label has an invalid localDate")

        val reps = obj.intOrNull("reps")
            ?: throw BackupException("$label has an invalid reps count")
        if (reps !in 1..MAX_REPS_PER_WORKOUT) {
            throw BackupException("$label reps must be between 1 and $MAX_REPS_PER_WORKOUT")
        }

        val setsArray = obj["sets"] as? JsonArray
            ?: throw BackupException("$label is missing its sets")
        if (setsArray.isEmpty() || setsArray.size > MAX_SETS_PER_WORKOUT) {
            throw BackupException("$label has an invalid number of sets")
        }
        val sets = setsArray.map { setElement ->
            val setReps = (setElement as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
                ?: throw BackupException("$label has a non-numeric set")
            if (setReps <= 0) throw BackupException("$label has a set with zero or negative reps")
            setReps
        }
        if (sets.sum() != reps) {
            throw BackupException("$label sets add up to ${sets.sum()} but reps is $reps")
        }

        val durationMs = obj.longOrNull("durationMs")
            ?: throw BackupException("$label has an invalid durationMs")
        if (durationMs < 0L || durationMs > MAX_DURATION_MS) {
            throw BackupException("$label has an out-of-range durationMs")
        }
        val restMs = obj.longOrNull("restMs")
            ?: throw BackupException("$label has an invalid restMs")
        if (restMs < 0L || restMs > MAX_DURATION_MS) {
            throw BackupException("$label has an out-of-range restMs")
        }

        return Workout(
            id = id,
            startedAt = startedAt,
            completedAt = completedAt,
            localDate = localDate.toString(),
            reps = reps,
            sets = sets,
            durationMs = durationMs,
            restMs = restMs,
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.content
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.intOrNull
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        if (primitive.isString) return null
        return primitive.longOrNull
    }
}
