package app.yechan.meal.domain.rating.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import java.util.UUID

data class RateMealRequest(
    @field:NotNull @field:Min(1) @field:Max(5) val score: Int?,
)

data class MyRatingResponse(
    val mealId: UUID,
    val score: Int,
)

data class MealRatingStatsResponse(
    val mealId: UUID,
    val average: BigDecimal,
    val count: Long,
)
