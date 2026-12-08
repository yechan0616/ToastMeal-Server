package app.yechan.meal.domain.tray.service

import app.yechan.meal.domain.meal.service.Meals
import app.yechan.meal.domain.tray.client.GeminiImageClient
import app.yechan.meal.domain.tray.dto.TrayImageResponse
import app.yechan.meal.domain.tray.exception.TrayErrorCode
import app.yechan.meal.global.error.BusinessException
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import java.util.Base64
import java.util.UUID

// Not transactional: the Gemini call can take up to 30 seconds.
@Service
class TrayImages(
    private val meals: Meals,
    private val gemini: GeminiImageClient,
) {
    fun generate(mealId: UUID): TrayImageResponse {
        val dishes = meals.dishNames(mealId)
        if (dishes.isEmpty()) throw BusinessException(TrayErrorCode.TRAY_IMAGE_NO_DISHES)

        val image = gemini.generate(TrayPrompt.build(dishes))
        val mimeType = image.mimeType ?: MediaType.IMAGE_PNG_VALUE
        val isImage = mimeType.startsWith("image/") && image.bytes.isNotEmpty()
        if (!isImage) throw BusinessException(TrayErrorCode.TRAY_IMAGE_REJECTED)
        return TrayImageResponse(
            gemini.model,
            "data:$mimeType;base64,${Base64.getEncoder().encodeToString(image.bytes)}",
        )
    }
}
