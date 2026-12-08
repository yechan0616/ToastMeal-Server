package app.yechan.meal.domain.user.entity

import app.yechan.meal.domain.user.dto.Email
import app.yechan.meal.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "app_user")
class AppUser(
    email: Email,
    passwordHash: String,
    nickname: Nickname,
) : BaseEntity() {
    @Column(nullable = false, updatable = false, length = Email.MAX_LENGTH)
    val email: String = email.value

    @Column(nullable = false)
    var passwordHash: String = passwordHash
        protected set

    @Column(nullable = false, length = Nickname.MAX_LENGTH)
    var nickname: String = nickname.value
        protected set

    var schoolId: UUID? = null
        protected set

    @Column(nullable = false)
    var failedSignIns: Int = 0
        protected set

    var lockedUntil: Instant? = null
        protected set

    fun rename(nickname: Nickname) {
        this.nickname = nickname.value
    }

    fun chooseSchool(schoolId: UUID) {
        this.schoolId = schoolId
    }

    fun changePassword(passwordHash: String) {
        this.passwordHash = passwordHash
    }

    fun recordFailedSignIn(
        now: Instant,
        maxAttempts: Int,
        lockFor: Duration,
    ) {
        failedSignIns += 1
        if (failedSignIns >= maxAttempts) {
            lockedUntil = now.plus(lockFor)
            failedSignIns = 0
        }
    }

    fun recordSignIn() {
        failedSignIns = 0
        lockedUntil = null
    }
}

@JvmInline
value class Nickname private constructor(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 20

        fun parse(raw: String): Nickname? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
            if (trimmed.any { it.isISOControl() }) return null
            return Nickname(trimmed)
        }
    }
}
