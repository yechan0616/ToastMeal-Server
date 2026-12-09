package app.yechan.meal.domain.user.service

import app.yechan.meal.domain.school.service.Schools
import app.yechan.meal.domain.user.dto.Account
import app.yechan.meal.domain.user.dto.Email
import app.yechan.meal.domain.user.dto.UserResponse
import app.yechan.meal.domain.user.entity.AppUser
import app.yechan.meal.domain.user.entity.Nickname
import app.yechan.meal.domain.user.exception.UserErrorCode
import app.yechan.meal.domain.user.repository.AppUserRepository
import app.yechan.meal.global.error.BusinessException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
class Users(
    private val users: AppUserRepository,
    private val schools: Schools,
) {
    @Transactional(readOnly = true)
    fun isEmailTaken(email: Email): Boolean = users.existsByEmail(email.value)

    fun requireValidNickname(nickname: String) {
        Nickname.parse(nickname) ?: throw BusinessException(UserErrorCode.USER_NICKNAME_INVALID)
    }

    @Transactional
    fun register(
        email: Email,
        passwordHash: String,
        nickname: String,
    ): UserResponse {
        val parsed = Nickname.parse(nickname) ?: throw BusinessException(UserErrorCode.USER_NICKNAME_INVALID)
        return users.saveAndFlush(AppUser(email, passwordHash, parsed)).toResponse()
    }

    @Transactional(readOnly = true)
    fun findAccount(email: Email): Account? = users.findByEmail(email.value)?.toAccount()

    @Transactional(readOnly = true)
    fun account(id: UUID): Account = require(id).toAccount()

    @Transactional
    fun recordFailedSignIn(
        id: UUID,
        now: Instant,
        maxAttempts: Int,
        lockFor: Duration,
    ) {
        require(id).recordFailedSignIn(now, maxAttempts, lockFor)
    }

    @Transactional
    fun recordSignIn(id: UUID) {
        require(id).recordSignIn()
    }

    @Transactional
    fun changePassword(
        id: UUID,
        passwordHash: String,
    ) {
        require(id).changePassword(passwordHash)
    }

    @Transactional(readOnly = true)
    fun get(id: UUID): UserResponse = require(id).toResponse()

    @Transactional(readOnly = true)
    fun nicknames(ids: Collection<UUID>): Map<UUID, String> =
        if (ids.isEmpty()) emptyMap() else users.findAllById(ids.toSet()).associate { it.id to it.nickname }

    @Transactional(readOnly = true)
    fun requireSchoolId(id: UUID): UUID =
        require(id).schoolId ?: throw BusinessException(UserErrorCode.USER_SCHOOL_REQUIRED)

    @Transactional
    fun rename(
        id: UUID,
        nickname: String,
    ): UserResponse {
        val user = require(id)
        user.rename(Nickname.parse(nickname) ?: throw BusinessException(UserErrorCode.USER_NICKNAME_INVALID))
        return user.toResponse()
    }

    @Transactional
    fun chooseSchool(
        id: UUID,
        schoolId: UUID,
    ): UserResponse {
        val user = require(id)
        val school = schools.get(schoolId)
        user.chooseSchool(school.id)
        return user.toResponse()
    }

    // Sessions go with the row (on delete cascade).
    @Transactional
    fun delete(id: UUID) {
        users.delete(require(id))
    }

    private fun require(id: UUID): AppUser =
        users.findById(id).orElse(null) ?: throw BusinessException(UserErrorCode.USER_NOT_FOUND)

    private fun AppUser.toAccount() = Account(id, email, passwordHash, lockedUntil)

    private fun AppUser.toResponse() = UserResponse(id, email, nickname, schoolId?.let { schools.get(it) })
}
