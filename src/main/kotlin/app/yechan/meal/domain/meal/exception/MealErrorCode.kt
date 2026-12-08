package app.yechan.meal.domain.meal.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class MealErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    MEAL_NOT_FOUND(HttpStatus.NOT_FOUND, "Meal was not found."),
    MEAL_RANGE_INVALID(HttpStatus.BAD_REQUEST, "Query range must not end before it starts."),
    MEAL_RANGE_TOO_LONG(HttpStatus.BAD_REQUEST, "Query range must be at most 31 days."),
    MEAL_PROVIDER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Meal data is temporarily unavailable."),
    ;

    override val code: String get() = name
}
