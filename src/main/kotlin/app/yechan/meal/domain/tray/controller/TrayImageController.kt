package app.yechan.meal.domain.tray.controller

import app.yechan.meal.domain.tray.dto.TrayImageResponse
import app.yechan.meal.domain.tray.service.TrayImages
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class TrayImageController(
    private val trayImages: TrayImages,
) {
    @PostMapping("/api/v1/me/meals/{mealId}/tray-image")
    fun generate(
        @PathVariable mealId: UUID,
    ): TrayImageResponse = trayImages.generate(mealId)
}
