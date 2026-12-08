package app.yechan.meal.domain.school.service

import app.yechan.meal.domain.school.dto.SchoolCodes
import app.yechan.meal.domain.school.dto.SchoolResponse
import app.yechan.meal.domain.school.dto.SchoolUpsert
import app.yechan.meal.domain.school.entity.School
import app.yechan.meal.domain.school.entity.SchoolKind
import app.yechan.meal.domain.school.exception.SchoolErrorCode
import app.yechan.meal.domain.school.repository.SchoolBatchRepository
import app.yechan.meal.domain.school.repository.SchoolRepository
import app.yechan.meal.global.error.BusinessException
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class Schools(
    private val schools: SchoolRepository,
    private val batch: SchoolBatchRepository,
) {
    @Transactional(readOnly = true)
    fun search(
        query: String,
        kind: String?,
    ): List<SchoolResponse> {
        val trimmed = query.trim()
        if (trimmed.length !in QUERY_LENGTH) throw BusinessException(SchoolErrorCode.SCHOOL_QUERY_INVALID)
        val schoolKind =
            kind?.let { SchoolKind.fromValue(it) ?: throw BusinessException(SchoolErrorCode.SCHOOL_QUERY_INVALID) }
        return schools.search("%${trimmed.escapeLike()}%", schoolKind, Limit.of(MAX_RESULTS)).map { it.toResponse() }
    }

    @Transactional(readOnly = true)
    fun get(id: UUID): SchoolResponse =
        schools.findById(id).orElse(null)?.toResponse() ?: throw BusinessException(SchoolErrorCode.SCHOOL_NOT_FOUND)

    @Transactional(readOnly = true)
    fun codes(id: UUID): SchoolCodes =
        schools.findById(id).orElse(null)?.let { SchoolCodes(it.id, it.officeCode, it.neisCode) }
            ?: throw BusinessException(SchoolErrorCode.SCHOOL_NOT_FOUND)

    @Transactional(readOnly = true)
    fun lastSyncedAt(): Instant? = schools.lastSyncedAt()

    @Transactional
    fun upsert(
        upserts: List<SchoolUpsert>,
        syncedAt: Instant,
    ) = batch.upsert(upserts, syncedAt)

    private fun String.escapeLike(): String = replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun School.toResponse() = SchoolResponse(id, name, kind, region, address)

    private companion object {
        val QUERY_LENGTH = 2..30
        const val MAX_RESULTS = 20
    }
}
