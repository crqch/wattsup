package com.wattsup.app.domain

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {

    private fun workout(
        id: String = "11111111-1111-4111-8111-111111111111",
        startedAt: Long = 1_700_000_000_000L,
        completedAt: Long = 1_700_000_060_000L,
        localDate: String = "2026-12-18",
        reps: Int = 28,
        sets: List<Int> = listOf(10, 8, 10),
        durationMs: Long = 92_000L,
        restMs: Long = 28_000L,
    ) = Workout(id, startedAt, completedAt, localDate, reps, sets, durationMs, restMs)

    private fun backupWith(workoutJson: String, trackingSince: String = "2026-12-13"): String =
        """{"format":"wattsup-backup","schemaVersion":1,"trackingSince":"$trackingSince","workouts":[$workoutJson]}"""

    private val validWorkoutJson =
        """{"id":"11111111-1111-4111-8111-111111111111","startedAt":1000,"completedAt":61000,"localDate":"2026-12-18","reps":28,"sets":[10,8,10],"durationMs":92000,"restMs":28000}"""

    private fun failureMessage(text: String): String {
        try {
            BackupCodec.decode(text)
        } catch (error: BackupException) {
            return error.message.orEmpty()
        }
        throw AssertionError("Expected BackupException for input: ${text.take(60)}")
    }

    @Test
    fun roundTripPreservesWorkoutsAndStartDate() {
        val first = workout(completedAt = 1_700_000_060_000L, localDate = "2026-12-18")
        val second = workout(
            id = "22222222-2222-4222-8222-222222222222",
            startedAt = 1_700_000_100_000L,
            completedAt = 1_700_000_150_000L,
            localDate = "2026-12-17",
            reps = 12,
            sets = listOf(12),
            durationMs = 31_000L,
            restMs = 0L,
        )
        val encoded = BackupCodec.encode(
            trackingSince = LocalDate.of(2026, 12, 13),
            workouts = listOf(first, second),
            exportedAt = Instant.parse("2026-12-19T01:02:03Z"),
        )
        assertTrue("backup should be human-readable JSON", encoded.contains("\n"))
        val root = Json.parseToJsonElement(encoded) as JsonObject
        assertEquals("wattsup-backup", (root["format"] as JsonPrimitive).content)
        assertEquals("1", (root["schemaVersion"] as JsonPrimitive).content)
        assertEquals("2026-12-19T01:02:03Z", (root["exportedAt"] as JsonPrimitive).content)
        assertEquals("2026-12-13", (root["trackingSince"] as JsonPrimitive).content)

        val decoded = BackupCodec.decode(encoded)
        assertEquals(LocalDate.of(2026, 12, 13), decoded.trackingSince)
        // Exported chronologically by completedAt: the earlier finish (first) comes first.
        assertEquals(listOf(first, second), decoded.workouts)
        assertEquals(listOf(10, 8, 10), decoded.workouts.first().sets)
        assertEquals(92_000L, decoded.workouts.first().durationMs)
        assertEquals(28_000L, decoded.workouts.first().restMs)
        assertEquals(listOf(12), decoded.workouts.last().sets)
        assertEquals(31_000L, decoded.workouts.last().durationMs)
    }

    @Test
    fun emptyHistoryStillRoundTripsWithItsStartDate() {
        val encoded = BackupCodec.encode(LocalDate.of(2026, 12, 18), emptyList(), Instant.EPOCH)
        val decoded = BackupCodec.decode(encoded)
        assertTrue(decoded.workouts.isEmpty())
        assertEquals(LocalDate.of(2026, 12, 18), decoded.trackingSince)
    }

    @Test
    fun trackingStartIsNormalisedToEarliestWorkoutIfFileIsInconsistent() {
        val olderWorkout = workout(localDate = "2026-12-10", completedAt = 1_700_000_060_000L)
        val encoded = BackupCodec.encode(LocalDate.of(2026, 12, 18), listOf(olderWorkout), Instant.EPOCH)
        val root = Json.parseToJsonElement(encoded) as JsonObject
        assertEquals("2026-12-10", (root["trackingSince"] as JsonPrimitive).content)

        val handEdited = backupWith(validWorkoutJson.replace("2026-12-18", "2026-12-10"), trackingSince = "2026-12-18")
        val decoded = BackupCodec.decode(handEdited)
        assertEquals(LocalDate.of(2026, 12, 10), decoded.trackingSince)
    }

    @Test
    fun uuidIsNormalisedToLowercaseAndExtraFieldsAreIgnored() {
        val upper = validWorkoutJson
            .replace("11111111-1111-4111-8111-111111111111", "ABCDEF12-3456-4789-8ABC-DEF123456789")
            .replaceFirst("{", """{"futureField":"ignored",""")
        val text = """{"format":"wattsup-backup","schemaVersion":1,"futureTopLevel":true,"trackingSince":"2026-12-13","workouts":[$upper]}"""
        val decoded = BackupCodec.decode(text)
        assertEquals("abcdef12-3456-4789-8abc-def123456789", decoded.workouts.single().id)
    }

    @Test
    fun rejectsMalformedOrForeignFilesWithFriendlyMessages() {
        val tooLarge = "x".repeat(BackupCodec.MAX_BACKUP_CHARS + 1)
        assertTrue(failureMessage(tooLarge).contains("too large"))
        assertTrue(failureMessage("not json").contains("not valid JSON"))
        assertTrue(failureMessage("[]").contains("not valid JSON"))
        assertTrue(failureMessage("""{"format":"other","schemaVersion":1}""").contains("not a watts up backup"))
        assertTrue(failureMessage("""{"format":"wattsup-backup"}""").contains("schemaVersion"))
        assertTrue(failureMessage("""{"format":"wattsup-backup","schemaVersion":2,"workouts":[]}""").contains("unsupported backup version 2"))
        assertTrue(failureMessage("""{"format":"wattsup-backup","schemaVersion":1,"workouts":[]}""").contains("trackingSince"))
        assertTrue(
            failureMessage("""{"format":"wattsup-backup","schemaVersion":1,"trackingSince":"18-12-2026","workouts":[]}""")
                .contains("ISO date"),
        )
        assertTrue(
            failureMessage("""{"format":"wattsup-backup","schemaVersion":1,"trackingSince":"2026-12-13"}""")
                .contains("workouts list"),
        )
        assertTrue(
            failureMessage("""{"format":"wattsup-backup","schemaVersion":1,"trackingSince":"2026-12-13","workouts":{}}""")
                .contains("workouts list"),
        )
    }

    @Test
    fun rejectsInvalidWorkoutFieldsBeforeReplacingLocalData() {
        assertTrue(failureMessage(backupWith("42")).contains("workout 1 must be an object"))
        assertTrue(failureMessage(backupWith("""{"startedAt":1}""")).contains("missing its id"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("11111111-1111-4111-8111-111111111111", "nope"))).contains("invalid id"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"startedAt\":1000", "\"startedAt\":\"1000\""))).contains("invalid startedAt"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"startedAt\":1000", "\"startedAt\":70000"))).contains("impossible time range"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"completedAt\":61000", "\"completedAt\":0"))).contains("impossible time range"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("2026-12-18", "2026-13-40"))).contains("invalid localDate"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"reps\":28", "\"reps\":0"))).contains("reps must be between"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"reps\":28", "\"reps\":\"28\""))).contains("invalid reps"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"reps\":28", "\"reps\":1000001"))).contains("reps must be between"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"sets\":[10,8,10]", "\"sets\":[]"))).contains("invalid number of sets"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"sets\":[10,8,10]", "\"sets\":[10,8]"))).contains("sets add up to 18"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"sets\":[10,8,10]", "\"sets\":[10,\"8\",10]"))).contains("non-numeric set"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"sets\":[10,8,10]", "\"sets\":[10,0,18]"))).contains("zero or negative"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"durationMs\":92000", "\"durationMs\":-1"))).contains("out-of-range durationMs"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace(",\"restMs\":28000", ""))).contains("invalid restMs"))
        assertTrue(failureMessage(backupWith(validWorkoutJson.replace("\"restMs\":28000", "\"restMs\":999999999999"))).contains("out-of-range restMs"))

        val duplicate = validWorkoutJson + "," + validWorkoutJson.replace(
            "11111111-1111-4111-8111-111111111111",
            "11111111-1111-4111-8111-111111111111".uppercase(),
        )
        assertTrue(failureMessage(backupWith(duplicate)).contains("duplicate workout id"))
    }

    @Test
    fun validationAcceptsMissingOptionalExportMetadata() {
        // exportedAt is informational only; files without it still import.
        val text = """{"format":"wattsup-backup","schemaVersion":1,"trackingSince":"2026-12-13","workouts":[$validWorkoutJson]}"""
        val decoded = BackupCodec.decode(text)
        assertEquals(1, decoded.workouts.size)
        assertFalse(decoded.workouts.isEmpty())
    }
}
