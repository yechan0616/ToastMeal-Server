package app.yechan.meal.domain.meal.controller

import app.yechan.meal.domain.meal.dto.MealResponse
import app.yechan.meal.domain.meal.service.Meals
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate
import java.util.UUID

@RestController
class MealController(
    private val meals: Meals,
) {
    @GetMapping("/api/v1/public/schools/{schoolId}/meals")
    fun forSchool(
        @PathVariable schoolId: UUID,
        @RequestParam from: LocalDate,
        @RequestParam to: LocalDate,
    ): List<MealResponse> = meals.forSchool(schoolId, from, to)
}
