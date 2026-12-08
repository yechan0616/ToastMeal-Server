package app.yechan.meal.global.common.time

import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")

fun Clock.todayInSeoul(): LocalDate = LocalDate.now(withZone(SEOUL))

fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
