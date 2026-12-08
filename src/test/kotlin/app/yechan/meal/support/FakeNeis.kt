package app.yechan.meal.support

import app.yechan.meal.domain.meal.client.NeisMeal
import app.yechan.meal.domain.meal.client.NeisMealClient
import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.entity.MealType
import app.yechan.meal.domain.school.client.NeisSchool
import app.yechan.meal.domain.school.client.NeisSchoolClient
import app.yechan.meal.domain.school.client.NeisSchoolPage
import app.yechan.meal.global.neis.NeisUnavailableException
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import java.time.LocalDate

@TestConfiguration(proxyBeanMethods = false)
class FakeNeisConfiguration {
    @Bean
    @Primary
    fun fakeNeisSchoolClient() = FakeNeisSchoolClient()

    @Bean
    @Primary
    fun fakeNeisMealClient() = FakeNeisMealClient()
}

class FakeNeisMealClient : NeisMealClient {
    val meals = mutableListOf<NeisMeal>()
    val calls = mutableListOf<Pair<LocalDate, LocalDate>>()
    var isFailing = false

    fun reset() {
        meals.clear()
        calls.clear()
        isFailing = false
    }

    override fun fetch(
        officeCode: String,
        schoolCode: String,
        from: LocalDate,
        to: LocalDate,
    ): List<NeisMeal> {
        calls += from to to
        if (isFailing) throw NeisUnavailableException("mealServiceDietInfo", "test failure")
        return meals.filter { it.date in from..to }
    }
}

class FakeNeisSchoolClient : NeisSchoolClient {
    val pages = mutableListOf<List<NeisSchool>>()
    val requestedPages = mutableListOf<Int>()
    var failAtPage: Int? = null

    fun reset() {
        pages.clear()
        requestedPages.clear()
        failAtPage = null
    }

    override fun fetch(
        page: Int,
        size: Int,
    ): NeisSchoolPage {
        requestedPages += page
        if (page == failAtPage) throw NeisUnavailableException("schoolInfo", "test failure")
        return NeisSchoolPage(pages.sumOf { it.size }, pages.getOrNull(page - 1).orEmpty())
    }
}

fun neisSchool(
    neisCode: String,
    name: String,
    kindName: String? = "고등학교",
    officeCode: String = "Q10",
    region: String? = "전남광주통합특별시(전남)",
    address: String? = "나주시 어딘가",
) = NeisSchool(neisCode, officeCode, name, kindName, region, address)

fun neisMeal(
    date: LocalDate,
    type: MealType = MealType.LUNCH,
    vararg dishes: String = arrayOf("쌀밥"),
) = NeisMeal(
    date = date,
    type = type,
    rawMenu = dishes.joinToString("<br/>"),
    dishes = dishes.map { Dish(it, emptyList()) },
    calories = null,
    nutrition = emptyList(),
    origin = emptyList(),
)
