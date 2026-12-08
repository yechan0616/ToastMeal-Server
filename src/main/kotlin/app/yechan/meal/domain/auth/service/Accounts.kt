package app.yechan.meal.domain.auth.service

import app.yechan.meal.domain.auth.dto.SessionResponse
import app.yechan.meal.domain.auth.exception.AuthErrorCode
import app.yechan.meal.domain.user.dto.Account
import app.yechan.meal.domain.user.dto.Email
import app.yechan.meal.domain.user.service.Users
import app.yechan.meal.global.error.BusinessException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.util.UUID

@Service
class Accounts(
    private val users: Users,
    private val sessions: UserSessions,
    private val passwordEncoder: PasswordEncoder,
    private val clock: Clock,
) {
    private val dummyHash: String by lazy { checkNotNull(passwordEncoder.encode("timing-equalizer-password")) }

    @Transactional
    fun signUp(
        email: String,
        password: String,
        nickname: String,
    ): SessionResponse {
        val parsed = Email.parse(email) ?: throw BusinessException(AuthErrorCode.AUTH_EMAIL_INVALID)
        requireStrong(password, parsed)
        if (users.isEmailTaken(parsed)) throw BusinessException(AuthErrorCode.AUTH_EMAIL_TAKEN)
        val user = users.register(parsed, encode(password), nickname)
        val session = sessions.open(user.id)
        return SessionResponse(session.token, session.expiresAt, user)
    }

    // Failed attempts and locks must be saved even though the call ends with an exception.
    @Transactional(noRollbackFor = [BusinessException::class])
    fun signIn(
        email: String,
        password: String,
    ): SessionResponse {
        val account = Email.parse(email)?.let { users.findAccount(it) }
        if (account == null) {
            passwordEncoder.matches(password, dummyHash)
            throw BusinessException(AuthErrorCode.AUTH_SIGN_IN_FAILED)
        }
        verify(account, password, AuthErrorCode.AUTH_SIGN_IN_FAILED)
        users.recordSignIn(account.id)
        val session = sessions.open(account.id)
        return SessionResponse(session.token, session.expiresAt, users.get(account.id))
    }

    @Transactional(noRollbackFor = [BusinessException::class])
    fun changePassword(
        userId: UUID,
        sessionId: UUID,
        currentPassword: String,
        newPassword: String,
    ) {
        val account = users.account(userId)
        verify(account, currentPassword, AuthErrorCode.AUTH_PASSWORD_INVALID)
        requireStrong(newPassword, checkNotNull(Email.parse(account.email)))
        users.changePassword(userId, encode(newPassword))
        sessions.closeOthers(userId, sessionId)
    }

    @Transactional(noRollbackFor = [BusinessException::class])
    fun delete(
        userId: UUID,
        password: String,
    ) {
        verify(users.account(userId), password, AuthErrorCode.AUTH_PASSWORD_INVALID)
        users.delete(userId)
    }

    private fun verify(
        account: Account,
        password: String,
        failure: AuthErrorCode,
    ) {
        val now = clock.instant()
        val matches = passwordEncoder.matches(password, account.passwordHash)
        if (account.lockedUntil?.isAfter(now) == true) throw BusinessException(failure)
        if (!matches) {
            users.recordFailedSignIn(account.id, now, MAX_ATTEMPTS, LOCK_DURATION)
            throw BusinessException(failure)
        }
    }

    private fun requireStrong(
        password: String,
        email: Email,
    ) {
        val isWeak = password.length !in PASSWORD_LENGTH || password.lowercase().contains(email.value)
        if (isWeak) throw BusinessException(AuthErrorCode.AUTH_PASSWORD_WEAK)
    }

    private fun encode(password: String): String = checkNotNull(passwordEncoder.encode(password))

    private companion object {
        const val MAX_ATTEMPTS = 5
        val LOCK_DURATION: Duration = Duration.ofMinutes(15)
        val PASSWORD_LENGTH = 8..64
    }
}
