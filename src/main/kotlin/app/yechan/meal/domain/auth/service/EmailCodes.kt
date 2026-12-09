package app.yechan.meal.domain.auth.service

import app.yechan.meal.domain.auth.entity.EmailCode
import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import app.yechan.meal.domain.auth.exception.AuthErrorCode
import app.yechan.meal.domain.auth.repository.EmailCodeRepository
import app.yechan.meal.domain.user.dto.Email
import app.yechan.meal.global.error.BusinessException
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration

@Service
class EmailCodes(
    private val codes: EmailCodeRepository,
    private val clock: Clock,
) {
    private val random = SecureRandom()

    // A new code replaces the previous one for the same email and purpose.
    @Transactional
    fun issue(
        email: Email,
        purpose: EmailCodePurpose,
    ): String {
        val now = clock.instant()
        val code = (0 until CODE_LENGTH).joinToString("") { random.nextInt(10).toString() }
        val hash = hash(email, purpose, code)
        val existing = codes.findByEmailAndPurpose(email.value, purpose)
        when {
            existing == null -> {
                codes.save(EmailCode(email, purpose, hash, now, now.plus(TTL)))
            }

            existing.sentAt.plus(RESEND_INTERVAL).isAfter(now) -> {
                throw BusinessException(AuthErrorCode.AUTH_EMAIL_CODE_TOO_SOON)
            }

            else -> {
                existing.reissue(hash, now, now.plus(TTL))
            }
        }
        return code
    }

    // Wrong guesses must be saved even though the call ends with an exception.
    @Transactional(noRollbackFor = [BusinessException::class])
    fun verify(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    ) {
        val saved =
            codes.findByEmailAndPurpose(email.value, purpose)
                ?: throw BusinessException(AuthErrorCode.AUTH_EMAIL_CODE_INVALID)
        if (saved.matches(hash(email, purpose, code), clock.instant())) return
        saved.recordFailedAttempt()
        if (saved.failedAttempts >= MAX_ATTEMPTS) codes.delete(saved)
        throw BusinessException(AuthErrorCode.AUTH_EMAIL_CODE_INVALID)
    }

    @Transactional(noRollbackFor = [BusinessException::class])
    fun consume(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    ) {
        verify(email, purpose, code)
        codes.findByEmailAndPurpose(email.value, purpose)?.let(codes::delete)
    }

    @Transactional
    fun deleteExpired(): Int = codes.deleteExpired(clock.instant())

    // Keeps the plain code out of the table; six digits are not meant to survive an offline attack.
    private fun hash(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    ): ByteArray = MessageDigest.getInstance("SHA-256").digest("${purpose.name}:${email.value}:$code".toByteArray())

    companion object {
        const val CODE_LENGTH = 6
        private const val MAX_ATTEMPTS = 5
        private val TTL: Duration = Duration.ofMinutes(30)
        private val RESEND_INTERVAL: Duration = Duration.ofSeconds(30)
    }
}

@Component
class EmailCodeHousekeeping(
    private val codes: EmailCodes,
) {
    @Scheduled(cron = "0 10 5 * * *", zone = "Asia/Seoul")
    fun deleteExpired() {
        codes.deleteExpired()
    }
}
