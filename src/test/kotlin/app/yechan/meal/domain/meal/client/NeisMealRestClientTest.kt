package app.yechan.meal.domain.meal.client

import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.entity.MealType
import app.yechan.meal.global.neis.NeisRestClient
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.test.assertEquals

class NeisMealRestClientTest {
    private val builder = RestClient.builder().baseUrl("http://neis.test/hub")
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = NeisMealRestClient(NeisRestClient(builder.build(), "test-key", JsonMapper.builder().build()))

    @Test
    fun `학교와 기간으로 급식을 조회해 끼니별로 바꾼다`() {
        server
            .expect(requestTo(startsWith("http://neis.test/hub/mealServiceDietInfo")))
            .andExpect(queryParam("ATPT_OFCDC_SC_CODE", "Q10"))
            .andExpect(queryParam("SD_SCHUL_CODE", "7140161"))
            .andExpect(queryParam("MLSV_FROM_YMD", "20261130"))
            .andExpect(queryParam("MLSV_TO_YMD", "20261206"))
            .andRespond(withSuccess(fixture("meal-week.json"), MediaType.APPLICATION_JSON))

        val meals = client.fetch("Q10", "7140161", LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6))

        assertEquals(6, meals.size)
        val breakfast = meals.first { it.date == LocalDate.of(2026, 11, 30) && it.type == MealType.BREAKFAST }
        assertEquals(Dish("오징어초무침", listOf(17)), breakfast.dishes[2])
        assertEquals(BigDecimal("601.5"), breakfast.calories)
        assertEquals("탄수화물(g)", breakfast.nutrition.first().label)
        assertEquals("국내산(한우)", breakfast.origin.first().value)
        assertEquals(setOf(MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER), meals.map { it.type }.toSet())
        server.verify()
    }

    @Test
    fun `모르는 끼니 코드와 날짜는 버린다`() {
        server.expect(requestTo(startsWith("http://neis.test/hub/mealServiceDietInfo"))).andRespond(
            withSuccess(
                """
                {"mealServiceDietInfo":[{"head":[{"list_total_count":3},{"RESULT":{"CODE":"INFO-000"}}]},
                {"row":[{"MLSV_YMD":"20261130","MMEAL_SC_CODE":"4","DDISH_NM":"간식"},
                {"MLSV_YMD":"2026-11-30","MMEAL_SC_CODE":"2","DDISH_NM":"쌀밥"},
                {"MLSV_YMD":"20261130","MMEAL_SC_CODE":"2","DDISH_NM":"쌀밥","CAL_INFO":null}]}]}
                """.trimIndent(),
                MediaType.APPLICATION_JSON,
            ),
        )

        val meals = client.fetch("Q10", "7140161", LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6))

        assertEquals(listOf(MealType.LUNCH), meals.map { it.type })
    }

    private fun fixture(name: String) = ClassPathResource("fixtures/neis/$name").getContentAsString(Charsets.UTF_8)
}
