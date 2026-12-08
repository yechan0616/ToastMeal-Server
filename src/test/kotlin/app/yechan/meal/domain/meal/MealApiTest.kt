package app.yechan.meal.domain.meal

import app.yechan.meal.domain.meal.client.NeisMeal
import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.dto.MealFact
import app.yechan.meal.domain.meal.entity.MealType
import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.neisMeal
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import java.math.BigDecimal
import java.time.Duration
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals

class MealApiTest : IntegrationTest() {
    private val monday = LocalDate.of(2026, 11, 30)
    private val friday = monday.plusDays(4)

    @Test
    fun `처음 조회하면 그 주 월~일을 NEIS에서 가져와 날짜·끼니 순으로 준다`() {
        val schoolId = createSchool("나주고등학교")
        fakeNeisMeals.meals +=
            listOf(
                neisMeal(monday.plusDays(1), MealType.DINNER, "순대국"),
                neisMeal(monday, MealType.LUNCH, "친환경현미밥"),
                neisMeal(monday, MealType.BREAKFAST, "쌀밥"),
                neisMeal(monday.plusDays(1), MealType.LUNCH, "보리밥"),
            )

        meals(schoolId, monday, friday).andExpect {
            status { isOk() }
            jsonPath("$[*].date") { value(contains("2026-11-30", "2026-11-30", "2026-12-01", "2026-12-01")) }
            jsonPath("$[*].type") { value(contains("breakfast", "lunch", "lunch", "dinner")) }
        }
        assertEquals(listOf(monday to monday.plusDays(6)), fakeNeisMeals.calls)
    }

    @Test
    fun `요리·알레르기·열량·영양·원산지를 응답한다`() {
        val schoolId = createSchool("나주고등학교")
        fakeNeisMeals.meals +=
            NeisMeal(
                date = monday,
                type = MealType.LUNCH,
                rawMenu = "쌀밥<br/>된장국 (5.6)",
                dishes = listOf(Dish("쌀밥", emptyList()), Dish("된장국", listOf(5, 6))),
                calories = BigDecimal("650.3"),
                nutrition = listOf(MealFact("탄수화물(g)", "92.9")),
                origin = listOf(MealFact("쌀", "국내산")),
            )

        meals(schoolId, monday, monday).andExpect {
            status { isOk() }
            jsonPath("$[0].id") { exists() }
            jsonPath("$[0].dishes[1].name") { value("된장국") }
            jsonPath("$[0].dishes[1].allergens") { value(contains(5, 6)) }
            jsonPath("$[0].calories") { value(650.3) }
            jsonPath("$[0].nutrition[0].label") { value("탄수화물(g)") }
            jsonPath("$[0].origin[0].value") { value("국내산") }
            jsonPath("$[0].rawMenu") { doesNotExist() }
        }
    }

    @Test
    fun `요청 기간 안의 급식만 준다`() {
        val schoolId = createSchool("나주고등학교")
        fakeNeisMeals.meals += listOf(neisMeal(monday), neisMeal(monday.plusDays(2)), neisMeal(friday))

        meals(schoolId, monday.plusDays(1), monday.plusDays(3)).andExpect {
            jsonPath("$[*].date") { value(contains("2026-12-02")) }
        }
    }

    @Test
    fun `6시간 안에 다시 조회하면 NEIS를 부르지 않고, 지나면 다시 가져와 id를 유지한다`() {
        val schoolId = createSchool("나주고등학교")
        fakeNeisMeals.meals += neisMeal(monday, MealType.LUNCH, "쌀밥")
        val id = firstId(schoolId)

        clock.advance(Duration.ofHours(5))
        meals(schoolId, monday, friday)
        assertEquals(1, fakeNeisMeals.calls.size)

        fakeNeisMeals.meals.clear()
        fakeNeisMeals.meals += neisMeal(monday, MealType.LUNCH, "잡곡밥")
        clock.advance(Duration.ofHours(1))
        meals(schoolId, monday, friday).andExpect {
            jsonPath("$[0].id") { value(id) }
            jsonPath("$[0].dishes[0].name") { value("잡곡밥") }
        }
        assertEquals(2, fakeNeisMeals.calls.size)
    }

    @Test
    fun `지난주보다 전의 주는 한 번 가져오면 다시 부르지 않는다`() {
        val schoolId = createSchool("나주고등학교")
        val twoWeeksAgo = monday.minusWeeks(2)
        val lastWeek = monday.minusWeeks(1)

        meals(schoolId, twoWeeksAgo, twoWeeksAgo.plusDays(4))
        meals(schoolId, lastWeek, lastWeek.plusDays(4))
        clock.advance(Duration.ofHours(7))
        meals(schoolId, twoWeeksAgo, twoWeeksAgo.plusDays(4))
        meals(schoolId, lastWeek, lastWeek.plusDays(4))

        assertEquals(
            listOf(
                twoWeeksAgo to twoWeeksAgo.plusDays(6),
                lastWeek to lastWeek.plusDays(6),
                lastWeek to lastWeek.plusDays(6),
            ),
            fakeNeisMeals.calls,
        )
    }

    @Test
    fun `급식이 없는 주도 가져온 것으로 기록한다`() {
        val schoolId = createSchool("나주고등학교")

        meals(schoolId, monday, friday).andExpect { jsonPath("$") { value(hasSize<Any>(0)) } }
        meals(schoolId, monday, friday)

        assertEquals(1, fakeNeisMeals.calls.size)
    }

    @Test
    fun `여러 주에 걸친 기간은 필요한 주를 한 번에 가져온다`() {
        val schoolId = createSchool("나주고등학교")

        meals(schoolId, monday.plusDays(3), monday.plusDays(10))

        assertEquals(listOf(monday to monday.plusDays(13)), fakeNeisMeals.calls)
    }

    @Test
    fun `NEIS가 실패해도 저장된 급식이 있으면 그대로 준다`() {
        val schoolId = createSchool("나주고등학교")
        fakeNeisMeals.meals += neisMeal(monday, MealType.LUNCH, "쌀밥")
        meals(schoolId, monday, friday)
        clock.advance(Duration.ofHours(7))
        fakeNeisMeals.isFailing = true

        meals(schoolId, monday, friday).andExpect {
            status { isOk() }
            jsonPath("$[0].dishes[0].name") { value("쌀밥") }
        }
        assertEquals(2, fakeNeisMeals.calls.size)
    }

    @Test
    fun `NEIS가 실패하고 한 번도 가져온 적 없는 주가 있으면 MEAL_PROVIDER_UNAVAILABLE`() {
        val schoolId = createSchool("나주고등학교")
        meals(schoolId, monday, friday)
        fakeNeisMeals.isFailing = true

        meals(schoolId, monday, monday.plusDays(7)).andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("MEAL_PROVIDER_UNAVAILABLE") }
        }
    }

    @Test
    fun `기간이 거꾸로면 MEAL_RANGE_INVALID, 31일을 넘으면 MEAL_RANGE_TOO_LONG`() {
        val schoolId = createSchool("나주고등학교")

        meals(schoolId, friday, monday).andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("MEAL_RANGE_INVALID") }
        }
        meals(schoolId, monday, monday.plusDays(30)).andExpect { status { isOk() } }
        meals(schoolId, monday, monday.plusDays(31)).andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("MEAL_RANGE_TOO_LONG") }
        }
    }

    @Test
    fun `없는 학교는 NEIS를 부르지 않고 SCHOOL_NOT_FOUND`() {
        meals(UUID.randomUUID(), monday, friday).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("SCHOOL_NOT_FOUND") }
        }
        assertEquals(0, fakeNeisMeals.calls.size)
    }

    @Test
    fun `날짜가 없거나 형식이 틀리면 INVALID_INPUT`() {
        val schoolId = createSchool("나주고등학교")

        mockMvc.get("/api/v1/public/schools/$schoolId/meals") { param("from", "2026-11-30") }.andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_INPUT") }
        }
        mockMvc
            .get("/api/v1/public/schools/$schoolId/meals") {
                param("from", "20261130")
                param("to", "20261204")
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
    }

    private fun meals(
        schoolId: UUID,
        from: LocalDate,
        to: LocalDate,
    ): ResultActionsDsl =
        mockMvc.get("/api/v1/public/schools/$schoolId/meals") {
            param("from", from.toString())
            param("to", to.toString())
        }

    private fun firstId(schoolId: UUID): String {
        val body = meals(schoolId, monday, friday).andReturn().response.contentAsString
        return json.readTree(body)[0]["id"].asString()
    }
}
