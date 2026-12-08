package app.yechan.meal.domain.rating.controller

import app.yechan.meal.domain.rating.dto.MealRatingStatsResponse
import app.yechan.meal.domain.rating.dto.MyRatingResponse
import app.yechan.meal.domain.rating.dto.RateMealRequest
import app.yechan.meal.domain.rating.service.MealRatings
import app.yechan.meal.global.security.AuthenticatedUser
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
class RatingController(
    private val ratings: MealRatings,
) {
    @GetMapping("/api/v1/public/meals/stats")
    fun stats(
        @RequestParam @Size(min = 1, max = MAX_IDS) ids: List<UUID>,
    ): List<MealRatingStatsResponse> = ratings.stats(ids)

    @GetMapping("/api/v1/me/meals/ratings")
    fun mine(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @RequestParam @Size(min = 1, max = MAX_IDS) ids: List<UUID>,
    ): List<MyRatingResponse> = ratings.mine(user.id, ids)

    @PutMapping("/api/v1/me/meals/{mealId}/rating")
    fun rate(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable mealId: UUID,
        @Valid @RequestBody request: RateMealRequest,
    ): MyRatingResponse = ratings.rate(user.id, mealId, checkNotNull(request.score))

    @DeleteMapping("/api/v1/me/meals/{mealId}/rating")
    fun cancel(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable mealId: UUID,
    ): ResponseEntity<Unit> {
        ratings.cancel(user.id, mealId)
        return ResponseEntity.noContent().build()
    }

    private companion object {
        const val MAX_IDS = 100
    }
}
