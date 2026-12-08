package app.yechan.meal.domain.meal.service

import app.yechan.meal.domain.meal.dto.MealResponse
import app.yechan.meal.domain.meal.dto.MealSummary
import app.yechan.meal.domain.meal.exception.MealErrorCode
import app.yechan.meal.domain.school.service.Schools
import app.yechan.meal.global.common.time.weekStart
import app.yechan.meal.global.error.BusinessException
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

// Not transactional: NEIS is called between the read of fetch records and the save.
@Service
class Meals(
    private val schools: Schools,
    private val fetcher: MealFetcher,
    private val records: MealRecords,
) {
    fun forSchool(
        schoolId: UUID,
        from: LocalDate,
        to: LocalDate,
    ): List<MealResponse> {
        if (to.isBefore(from)) throw BusinessException(MealErrorCode.MEAL_RANGE_INVALID)
        val days = ChronoUnit.DAYS.between(from, to) + 1
        if (days > MAX_RANGE_DAYS) throw BusinessException(MealErrorCode.MEAL_RANGE_TOO_LONG)
        val school = schools.codes(schoolId)
        val weekStarts = generateSequence(from.weekStart()) { it.plusWeeks(1) }.takeWhile { !it.isAfter(to) }.toList()
        fetcher.ensure(school, weekStarts)
        return records.find(schoolId, from, to)
    }

    fun summary(id: UUID): MealSummary = records.summary(id)

    fun dishNames(id: UUID): List<String> = records.dishNames(id)

    private companion object {
        const val MAX_RANGE_DAYS = 31L
    }
}
