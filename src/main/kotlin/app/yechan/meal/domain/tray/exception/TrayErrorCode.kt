package app.yechan.meal.domain.tray.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class TrayErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    TRAY_IMAGE_NO_DISHES(HttpStatus.UNPROCESSABLE_CONTENT, "This meal has no dishes to draw."),
    TRAY_IMAGE_REJECTED(HttpStatus.UNPROCESSABLE_CONTENT, "The image model returned no image for this meal."),
    TRAY_IMAGE_PROVIDER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Image generation is temporarily unavailable."),
    ;

    override val code: String get() = name
}
