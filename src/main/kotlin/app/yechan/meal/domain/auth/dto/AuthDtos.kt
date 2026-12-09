package app.yechan.meal.domain.auth.dto

import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import app.yechan.meal.domain.user.dto.UserResponse
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant

data class SignUpRequest(
    @field:NotBlank @field:Size(max = 320) val email: String,
    @field:NotNull @field:Size(max = 128) val password: String?,
    @field:NotNull @field:Size(max = 40) val nickname: String?,
    @field:NotNull @field:Size(max = 20) val code: String?,
) {
    override fun toString() = "SignUpRequest(email=***, nickname=$nickname)"
}

data class SendEmailCodeRequest(
    @field:NotBlank @field:Size(max = 320) val email: String,
    @field:NotNull val purpose: EmailCodePurpose?,
) {
    override fun toString() = "SendEmailCodeRequest(email=***, purpose=$purpose)"
}

data class VerifyEmailCodeRequest(
    @field:NotBlank @field:Size(max = 320) val email: String,
    @field:NotNull val purpose: EmailCodePurpose?,
    @field:NotNull @field:Size(max = 20) val code: String?,
) {
    override fun toString() = "VerifyEmailCodeRequest(***, purpose=$purpose)"
}

data class ResetPasswordRequest(
    @field:NotBlank @field:Size(max = 320) val email: String,
    @field:NotNull @field:Size(max = 20) val code: String?,
    @field:NotNull @field:Size(max = 128) val newPassword: String?,
) {
    override fun toString() = "ResetPasswordRequest(***)"
}

data class SignInRequest(
    @field:NotBlank @field:Size(max = 320) val email: String,
    @field:NotNull @field:Size(max = 128) val password: String?,
) {
    override fun toString() = "SignInRequest(***)"
}

data class ChangePasswordRequest(
    @field:NotNull @field:Size(max = 128) val currentPassword: String?,
    @field:NotNull @field:Size(max = 128) val newPassword: String?,
) {
    override fun toString() = "ChangePasswordRequest(***)"
}

data class DeleteAccountRequest(
    @field:NotNull @field:Size(max = 128) val password: String?,
) {
    override fun toString() = "DeleteAccountRequest(***)"
}

data class SessionResponse(
    val token: String,
    val expiresAt: Instant,
    val user: UserResponse,
)

class IssuedSession(
    val token: String,
    val expiresAt: Instant,
) {
    override fun toString() = "IssuedSession(expiresAt=$expiresAt)"
}
