package app.yechan.meal.domain.meal.service

import app.yechan.meal.domain.meal.client.NeisMeal
import app.yechan.meal.domain.meal.dto.MealResponse
import app.yechan.meal.domain.meal.dto.MealSummary
import app.yechan.meal.domain.meal.exception.MealErrorCode
import app.yechan.meal.domain.meal.repository.MealRepository
import app.yechan.meal.global.error.BusinessException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Service
class MealRecords(
    private val meals: MealRepository,
) {
    @Transactional(readOnly = true)
    fun fetchedAt(
        schoolId: UUID,
        weekStarts: List<LocalDate>,
    ): Map<LocalDate, Instant> = meals.fetchedAt(schoolId, weekStarts.min(), weekStarts.max())

    @Transactional
    fun save(
        schoolId: UUID,
        fetched: List<NeisMeal>,
        weekStarts: List<LocalDate>,
        at: Instant,
    ) {
        meals.upsert(schoolId, fetched.associateBy { it.date to it.type }.values, at)
        meals.markFetched(schoolId, weekStarts, at)
    }

    @Transactional(readOnly = true)
    fun dishNames(id: UUID): List<String> =
        meals.findDishes(id)?.map { it.name } ?: throw BusinessException(MealErrorCode.MEAL_NOT_FOUND)

    @Transactional(readOnly = true)
    fun summary(id: UUID): MealSummary = meals.findSummary(id) ?: throw BusinessException(MealErrorCode.MEAL_NOT_FOUND)

    @Transactional(readOnly = true)
    fun find(
        schoolId: UUID,
        from: LocalDate,
        to: LocalDate,
    ): List<MealResponse> =
        meals.findBetween(schoolId, from, to).sortedWith(compareBy({ it.date }, { it.type.ordinal }))
}
