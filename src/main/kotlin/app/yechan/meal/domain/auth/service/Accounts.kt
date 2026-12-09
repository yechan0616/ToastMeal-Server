package app.yechan.meal.domain.auth.service

import app.yechan.meal.domain.auth.client.EmailCodeSender
import app.yechan.meal.domain.auth.dto.SessionResponse
import app.yechan.meal.domain.auth.entity.EmailCodePurpose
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
    private val emailCodes: EmailCodes,
    private val emailCodeSender: EmailCodeSender,
    private val passwordEncoder: PasswordEncoder,
    private val clock: Clock,
) {
    private val dummyHash: String by lazy { checkNotNull(passwordEncoder.encode("timing-equalizer-password")) }

    // Outside a transaction: the code is saved first, then sent.
    // A reset for an unknown email ends quietly so the endpoint does not reveal who is registered.
    fun sendEmailCode(
        email: String,
        purpose: EmailCodePurpose,
    ) {
        val parsed = parseEmail(email)
        when (purpose) {
            EmailCodePurpose.SIGN_UP -> requireAvailable(parsed)
            EmailCodePurpose.RESET_PASSWORD -> users.findAccount(parsed) ?: return
        }
        emailCodeSender.send(parsed, purpose, emailCodes.issue(parsed, purpose))
    }

    fun verifyEmailCode(
        email: String,
        purpose: EmailCodePurpose,
        code: String,
    ) {
        emailCodes.verify(parseEmail(email), purpose, code)
    }

    // Every other check runs before the code is used up, so a typo elsewhere does not cost the code.
    // Wrong codes must still be counted, hence no rollback for business failures.
    @Transactional(noRollbackFor = [BusinessException::class])
    fun signUp(
        email: String,
        password: String,
        nickname: String,
        code: String,
    ): SessionResponse {
        val parsed = parseEmail(email)
        requireStrong(password, parsed)
        users.requireValidNickname(nickname)
        requireAvailable(parsed)
        emailCodes.consume(parsed, EmailCodePurpose.SIGN_UP, code)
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

    // Proving the email also lifts a sign-in lock; every session is closed.
    @Transactional(noRollbackFor = [BusinessException::class])
    fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
    ) {
        val parsed = parseEmail(email)
        requireStrong(newPassword, parsed)
        emailCodes.consume(parsed, EmailCodePurpose.RESET_PASSWORD, code)
        val account = users.findAccount(parsed) ?: throw BusinessException(AuthErrorCode.AUTH_EMAIL_CODE_INVALID)
        users.changePassword(account.id, encode(newPassword))
        users.recordSignIn(account.id)
        sessions.closeAll(account.id)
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

    private fun parseEmail(email: String): Email =
        Email.parse(email) ?: throw BusinessException(AuthErrorCode.AUTH_EMAIL_INVALID)

    private fun requireAvailable(email: Email) {
        if (users.isEmailTaken(email)) throw BusinessException(AuthErrorCode.AUTH_EMAIL_TAKEN)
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
