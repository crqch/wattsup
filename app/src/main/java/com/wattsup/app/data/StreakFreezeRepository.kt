package com.wattsup.app.data

import com.wattsup.app.data.db.StreakFreezeDao
import com.wattsup.app.data.db.StreakFreezeEntity
import com.wattsup.app.data.db.toDomainOrNull
import com.wattsup.app.data.db.toEntity
import com.wattsup.app.domain.StreakFreeze
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Local storage for user-annotated streak freezes. Reasons never leave the device. */
class StreakFreezeRepository(private val dao: StreakFreezeDao) {

    val freezes: Flow<List<StreakFreeze>> = dao.observeAll().map { entities ->
        entities.mapNotNull { it.toDomainOrNull() }
    }

    suspend fun add(startDate: LocalDate, endDate: LocalDate, reason: String): StreakFreeze {
        val normalizedReason = reason.trim().take(MAX_REASON_LENGTH)
        val freeze = StreakFreeze(
            id = UUID.randomUUID().toString(),
            startDate = startDate,
            endDate = endDate,
            reason = normalizedReason,
            createdAt = System.currentTimeMillis(),
        )
        dao.upsert(freeze.toEntity())
        return freeze
    }

    suspend fun remove(id: String) {
        dao.deleteById(id)
    }

    suspend fun clear() {
        dao.clear()
    }

    suspend fun getAll(): List<StreakFreeze> = dao.getAll().mapNotNull { it.toDomainOrNull() }

    companion object {
        const val MAX_REASON_LENGTH = 140
    }
}
