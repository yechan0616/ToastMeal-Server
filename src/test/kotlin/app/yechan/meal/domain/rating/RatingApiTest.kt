package app.yechan.meal.domain.rating

import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.asUser
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.put
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals

class RatingApiTest : IntegrationTest() {
    private val today = LocalDate.of(2026, 12, 2)
    private lateinit var schoolId: UUID
    private lateinit var userId: UUID
    private lateinit var mealId: UUID

    @BeforeEach
    fun setUp() {
        schoolId = createSchool("나주고등학교")
        userId = createUser(schoolId)
        mealId = createMeal(schoolId, today.minusDays(1))
    }

    @Test
    fun `별점을 주고 다시 주면 점수를 바꾼다`() {
        rate(userId, mealId, 3).andExpect {
            status { isOk() }
            jsonPath("$.mealId") { value(mealId.toString()) }
            jsonPath("$.score") { value(3) }
        }
        rate(userId, mealId, 5).andExpect { jsonPath("$.score") { value(5) } }

        assertEquals(listOf(5), jdbc.queryForList("select score from rating", Int::class.java))
    }

    @Test
    fun `통계는 급식별 평균을 소수 첫째 자리로, 평가가 없는 급식은 빼고 준다`() {
        val unrated = createMeal(schoolId, today.minusDays(2))
        listOf(5, 4, 4).forEach { score -> rate(createUser(schoolId), mealId, score) }

        mockMvc.get("/api/v1/public/meals/stats") { param("ids", "$mealId,$unrated") }.andExpect {
            status { isOk() }
            jsonPath("$") { value(hasSize<Any>(1)) }
            jsonPath("$[0].mealId") { value(mealId.toString()) }
            jsonPath("$[0].average") { value(4.3) }
            jsonPath("$[0].count") { value(3) }
        }
    }

    @Test
    fun `내 점수는 내가 준 것만 준다`() {
        val other = createMeal(schoolId, today.minusDays(2))
        rate(userId, mealId, 2)
        rate(createUser(schoolId), other, 5)

        mockMvc
            .get("/api/v1/me/meals/ratings") {
                with(asUser(userId))
                param("ids", "$mealId,$other")
            }.andExpect {
                status { isOk() }
                jsonPath("$[*].mealId") { value(containsInAnyOrder(mealId.toString())) }
                jsonPath("$[0].score") { value(2) }
            }
    }

    @Test
    fun `취소하면 통계에서 빠지고, 없는 별점을 취소해도 204`() {
        rate(userId, mealId, 4)

        cancel(userId, mealId).andExpect { status { isNoContent() } }
        cancel(userId, mealId).andExpect { status { isNoContent() } }

        mockMvc.get("/api/v1/public/meals/stats") { param("ids", "$mealId") }.andExpect {
            jsonPath("$") { value(hasSize<Any>(0)) }
        }
    }

    @Test
    fun `오늘 급식은 평가할 수 있고 내일 급식은 RATING_NOT_SERVED_YET`() {
        val todayMeal = createMeal(schoolId, today)
        val tomorrowMeal = createMeal(schoolId, today.plusDays(1))

        rate(userId, todayMeal, 4).andExpect { status { isOk() } }
        rate(userId, tomorrowMeal, 4).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("RATING_NOT_SERVED_YET") }
        }
    }

    @Test
    fun `날짜는 한국 시간 기준이다`() {
        val tomorrowMeal = createMeal(schoolId, today.plusDays(1))

        clock.set(Instant.parse("2026-12-02T14:59:59Z"))
        rate(userId, tomorrowMeal, 4).andExpect { jsonPath("$.code") { value("RATING_NOT_SERVED_YET") } }

        clock.set(Instant.parse("2026-12-02T15:00:00Z"))
        rate(userId, tomorrowMeal, 4).andExpect { status { isOk() } }
    }

    @Test
    fun `다른 학교 급식은 RATING_SCHOOL_MISMATCH, 학교가 없으면 USER_SCHOOL_REQUIRED`() {
        val otherSchoolMeal = createMeal(createSchool("광주고등학교"), today.minusDays(1))

        rate(userId, otherSchoolMeal, 4).andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("RATING_SCHOOL_MISMATCH") }
        }
        rate(createUser(), mealId, 4).andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("USER_SCHOOL_REQUIRED") }
        }
    }

    @Test
    fun `없는 급식은 MEAL_NOT_FOUND`() {
        rate(userId, UUID.randomUUID(), 4).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("MEAL_NOT_FOUND") }
        }
    }

    @Test
    fun `점수가 1~5 정수가 아니면 INVALID_INPUT`() {
        listOf("""{"score":0}""", """{"score":6}""", """{}""", """{"score":"x"}""").forEach { body ->
            mockMvc
                .put("/api/v1/me/meals/$mealId/rating") {
                    with(asUser(userId))
                    contentType = MediaType.APPLICATION_JSON
                    content = body
                }.andExpect {
                    status { isBadRequest() }
                    jsonPath("$.code") { value("INVALID_INPUT") }
                }
        }
    }

    @Test
    fun `ids는 1~100개의 UUID여야 한다`() {
        val tooMany = List(101) { UUID.randomUUID() }.joinToString(",")

        listOf(tooMany, "not-a-uuid").forEach { ids ->
            mockMvc.get("/api/v1/public/meals/stats") { param("ids", ids) }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
        mockMvc.get("/api/v1/public/meals/stats").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `통계는 공개, 내 점수와 평가는 토큰이 필요하다`() {
        mockMvc.get("/api/v1/public/meals/stats") { param("ids", "$mealId") }.andExpect { status { isOk() } }
        mockMvc.get("/api/v1/me/meals/ratings") { param("ids", "$mealId") }.andExpect { status { isUnauthorized() } }
        mockMvc
            .put("/api/v1/me/meals/$mealId/rating") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"score":3}"""
            }.andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `탈퇴하면 별점도 지워진다`() {
        rate(userId, mealId, 4)

        jdbc.update("delete from app_user where id = ?", userId)

        assertEquals(0, jdbc.queryForObject("select count(*) from rating", Int::class.java))
    }

    private fun rate(
        userId: UUID,
        mealId: UUID,
        score: Int,
    ) = mockMvc.put("/api/v1/me/meals/$mealId/rating") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = """{"score":$score}"""
    }

    private fun cancel(
        userId: UUID,
        mealId: UUID,
    ) = mockMvc.delete("/api/v1/me/meals/$mealId/rating") { with(asUser(userId)) }
}
