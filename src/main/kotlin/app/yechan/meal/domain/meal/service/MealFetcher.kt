package app.yechan.meal.domain.meal.service

import app.yechan.meal.domain.meal.client.NeisMealClient
import app.yechan.meal.domain.meal.exception.MealErrorCode
import app.yechan.meal.domain.school.dto.SchoolCodes
import app.yechan.meal.global.common.time.todayInSeoul
import app.yechan.meal.global.common.time.weekStart
import app.yechan.meal.global.error.BusinessException
import app.yechan.meal.global.neis.NeisUnavailableException
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.time.LocalDate

@Component
class MealFetcher(
    private val neis: NeisMealClient,
    private val records: MealRecords,
    private val clock: Clock,
) {
    fun ensure(
        school: SchoolCodes,
        weekStarts: List<LocalDate>,
    ) {
        val fetchedAt = records.fetchedAt(school.id, weekStarts)
        val now = clock.instant()
        val settledBefore = clock.todayInSeoul().weekStart().minusWeeks(1)
        val stale =
            weekStarts.filter { week ->
                val at = fetchedAt[week] ?: return@filter true
                !week.isBefore(settledBefore) && Duration.between(at, now) >= REFRESH_AFTER
            }
        if (stale.isEmpty()) return

        val from = stale.min()
        val to = stale.max().plusDays(6)
        val meals =
            try {
                neis.fetch(school.officeCode, school.neisCode, from, to)
            } catch (_: NeisUnavailableException) {
                if (stale.any { it !in fetchedAt }) throw BusinessException(MealErrorCode.MEAL_PROVIDER_UNAVAILABLE)
                return
            }
        val fetchedWeeks = generateSequence(from) { it.plusWeeks(1) }.takeWhile { !it.isAfter(stale.max()) }.toList()
        records.save(school.id, meals.filter { it.date in from..to }, fetchedWeeks, now)
    }

    private companion object {
        val REFRESH_AFTER: Duration = Duration.ofHours(6)
    }
}
