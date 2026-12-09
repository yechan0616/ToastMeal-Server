package app.yechan.meal.domain.auth.entity

import app.yechan.meal.domain.user.dto.Email
import app.yechan.meal.global.common.entity.BaseEntity
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import java.security.MessageDigest
import java.time.Instant

@Entity
@Table(name = "email_code")
class EmailCode(
    email: Email,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    val purpose: EmailCodePurpose,
    codeHash: ByteArray,
    sentAt: Instant,
    expiresAt: Instant,
) : BaseEntity() {
    @Column(nullable = false, updatable = false, length = Email.MAX_LENGTH)
    val email: String = email.value

    @Column(nullable = false)
    var codeHash: ByteArray = codeHash
        protected set

    @Column(nullable = false)
    var failedAttempts: Int = 0
        protected set

    @Column(nullable = false)
    var sentAt: Instant = sentAt
        protected set

    @Column(nullable = false)
    var expiresAt: Instant = expiresAt
        protected set

    fun reissue(
        codeHash: ByteArray,
        sentAt: Instant,
        expiresAt: Instant,
    ) {
        this.codeHash = codeHash
        this.sentAt = sentAt
        this.expiresAt = expiresAt
        failedAttempts = 0
    }

    fun matches(
        codeHash: ByteArray,
        now: Instant,
    ): Boolean = now.isBefore(expiresAt) && MessageDigest.isEqual(this.codeHash, codeHash)

    fun recordFailedAttempt() {
        failedAttempts += 1
    }
}

enum class EmailCodePurpose(
    @get:JsonValue val value: String,
) {
    SIGN_UP("sign-up"),
    RESET_PASSWORD("reset-password"),
}
