package app.yechan.meal.domain.auth.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class AuthErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    AUTH_EMAIL_INVALID(HttpStatus.BAD_REQUEST, "Email address is invalid."),
    AUTH_EMAIL_TAKEN(HttpStatus.CONFLICT, "Email address is already registered."),
    AUTH_PASSWORD_WEAK(HttpStatus.BAD_REQUEST, "Password must be 8 to 64 characters and must not contain the email."),
    AUTH_SIGN_IN_FAILED(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."),
    AUTH_PASSWORD_INVALID(HttpStatus.UNAUTHORIZED, "Current password is incorrect."),
    ;

    override val code: String get() = name
}
