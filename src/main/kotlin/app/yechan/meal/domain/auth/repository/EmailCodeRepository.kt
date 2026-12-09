package app.yechan.meal.domain.auth.repository

import app.yechan.meal.domain.auth.entity.EmailCode
import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.UUID

interface EmailCodeRepository : JpaRepository<EmailCode, UUID> {
    fun findByEmailAndPurpose(
        email: String,
        purpose: EmailCodePurpose,
    ): EmailCode?

    @Modifying
    @Query("delete from EmailCode c where c.expiresAt <= :now")
    fun deleteExpired(now: Instant): Int
}
