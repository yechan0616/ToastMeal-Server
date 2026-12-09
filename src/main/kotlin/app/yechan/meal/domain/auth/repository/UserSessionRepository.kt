package app.yechan.meal.domain.auth.repository

import app.yechan.meal.domain.auth.entity.UserSession
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.UUID

interface UserSessionRepository : JpaRepository<UserSession, UUID> {
    fun findByTokenHash(tokenHash: ByteArray): UserSession?

    @Modifying
    @Query("delete from UserSession s where s.userId = :userId and s.id <> :keepId")
    fun deleteOthers(
        userId: UUID,
        keepId: UUID,
    ): Int

    @Modifying
    @Query("delete from UserSession s where s.userId = :userId")
    fun deleteByUserId(userId: UUID): Int

    @Modifying
    @Query("delete from UserSession s where s.expiresAt <= :now or s.lastUsedAt <= :idleCutoff")
    fun deleteInactive(
        now: Instant,
        idleCutoff: Instant,
    ): Int
}
