package app.yechan.meal.domain.school.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class SchoolErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    SCHOOL_NOT_FOUND(HttpStatus.NOT_FOUND, "School was not found."),
    SCHOOL_QUERY_INVALID(HttpStatus.BAD_REQUEST, "Query must be 2 to 30 characters and kind must be a known value."),
    ;

    override val code: String get() = name
}
