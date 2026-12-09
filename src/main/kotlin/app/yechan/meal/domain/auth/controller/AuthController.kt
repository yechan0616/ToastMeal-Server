package app.yechan.meal.domain.auth.controller

import app.yechan.meal.domain.auth.dto.ChangePasswordRequest
import app.yechan.meal.domain.auth.dto.DeleteAccountRequest
import app.yechan.meal.domain.auth.dto.ResetPasswordRequest
import app.yechan.meal.domain.auth.dto.SendEmailCodeRequest
import app.yechan.meal.domain.auth.dto.SessionResponse
import app.yechan.meal.domain.auth.dto.SignInRequest
import app.yechan.meal.domain.auth.dto.SignUpRequest
import app.yechan.meal.domain.auth.dto.VerifyEmailCodeRequest
import app.yechan.meal.domain.auth.service.Accounts
import app.yechan.meal.domain.auth.service.UserSessions
import app.yechan.meal.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import java.net.URI

@RestController
class AuthController(
    private val accounts: Accounts,
    private val sessions: UserSessions,
) {
    @PostMapping("/api/v1/auth/email-codes")
    fun sendEmailCode(
        @Valid @RequestBody request: SendEmailCodeRequest,
    ): ResponseEntity<Unit> {
        accounts.sendEmailCode(request.email, checkNotNull(request.purpose))
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/api/v1/auth/email-codes/verify")
    fun verifyEmailCode(
        @Valid @RequestBody request: VerifyEmailCodeRequest,
    ): ResponseEntity<Unit> {
        accounts.verifyEmailCode(request.email, checkNotNull(request.purpose), checkNotNull(request.code))
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/api/v1/auth/password-reset")
    fun resetPassword(
        @Valid @RequestBody request: ResetPasswordRequest,
    ): ResponseEntity<Unit> {
        accounts.resetPassword(request.email, checkNotNull(request.code), checkNotNull(request.newPassword))
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/api/v1/auth/sign-up")
    fun signUp(
        @Valid @RequestBody request: SignUpRequest,
    ): ResponseEntity<SessionResponse> =
        ResponseEntity
            .created(URI.create("/api/v1/me"))
            .cacheControl(CacheControl.noStore())
            .body(
                accounts.signUp(
                    request.email,
                    checkNotNull(request.password),
                    checkNotNull(request.nickname),
                    checkNotNull(request.code),
                ),
            )

    @PostMapping("/api/v1/auth/sign-in")
    fun signIn(
        @Valid @RequestBody request: SignInRequest,
    ): ResponseEntity<SessionResponse> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(accounts.signIn(request.email, checkNotNull(request.password)))

    @PostMapping("/api/v1/auth/sign-out")
    fun signOut(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): ResponseEntity<Unit> {
        sessions.close(user.sessionId)
        return ResponseEntity.noContent().build()
    }

    @PutMapping("/api/v1/me/password")
    fun changePassword(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: ChangePasswordRequest,
    ): ResponseEntity<Unit> {
        accounts.changePassword(
            user.id,
            user.sessionId,
            checkNotNull(request.currentPassword),
            checkNotNull(request.newPassword),
        )
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/api/v1/me")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: DeleteAccountRequest,
    ): ResponseEntity<Unit> {
        accounts.delete(user.id, checkNotNull(request.password))
        return ResponseEntity.noContent().build()
    }
}
