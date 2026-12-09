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
    AUTH_EMAIL_CODE_INVALID(HttpStatus.BAD_REQUEST, "Email code is wrong or expired."),
    AUTH_EMAIL_CODE_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "Wait before requesting another email code."),
    ;

    override val code: String get() = name
}
