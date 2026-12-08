package app.yechan.meal.domain.rating.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class RatingErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    RATING_SCHOOL_MISMATCH(HttpStatus.FORBIDDEN, "Only meals of your school can be rated."),
    RATING_NOT_SERVED_YET(HttpStatus.CONFLICT, "Meals can be rated from the day they are served."),
    ;

    override val code: String get() = name
}
