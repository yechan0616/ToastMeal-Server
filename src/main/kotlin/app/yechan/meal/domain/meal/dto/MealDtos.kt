package app.yechan.meal.domain.meal.dto

import app.yechan.meal.domain.meal.entity.MealType
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

data class MealResponse(
    val id: UUID,
    val date: LocalDate,
    val type: MealType,
    val dishes: List<Dish>,
    val calories: BigDecimal?,
    val nutrition: List<MealFact>,
    val origin: List<MealFact>,
)

data class MealSummary(
    val id: UUID,
    val schoolId: UUID,
    val date: LocalDate,
)

data class Dish(
    val name: String,
    val allergens: List<Int>,
)

data class MealFact(
    val label: String,
    val value: String,
)
