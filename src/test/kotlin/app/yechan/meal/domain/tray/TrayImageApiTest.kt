package app.yechan.meal.domain.tray

import app.yechan.meal.domain.tray.dto.GeneratedImage
import app.yechan.meal.domain.tray.exception.TrayErrorCode
import app.yechan.meal.domain.tray.service.TrayPrompt
import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.asUser
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.post
import java.time.LocalDate
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrayImageApiTest : IntegrationTest() {
    private val date = LocalDate.of(2026, 12, 1)

    @Test
    fun `급식의 요리 이름으로 원본 프롬프트를 만들고 data URL로 준다`() {
        val schoolId = createSchool("나주고등학교")
        val mealId =
            createMeal(
                schoolId,
                date,
                dishes = """[{"name":"쌀밥","allergens":[]},{"name":"된장국","allergens":[5,6]}]""",
            )

        generate(createUser(schoolId), mealId).andExpect {
            status { isOk() }
            jsonPath("$.model") { value("fake-image-model") }
            jsonPath("$.imageUrl") { value("data:image/png;base64,AQID") }
        }
        val prompt = fakeGemini.prompts.single()
        assertEquals(TrayPrompt.build(listOf("쌀밥", "된장국")), prompt)
        assertTrue(prompt.contains("**Menu Input:** ` Delicious 쌀밥, 된장국 served on a tray, realistic food photography`"))
        assertFalse(prompt.contains("\n"))
    }

    @Test
    fun `MIME이 없으면 원본처럼 PNG로, 이미지가 아니거나 비었으면 TRAY_IMAGE_REJECTED`() {
        val schoolId = createSchool("나주고등학교")
        val mealId = createMeal(schoolId, date)
        val userId = createUser(schoolId)

        fakeGemini.image = GeneratedImage(byteArrayOf(9), null, null)
        generate(userId, mealId).andExpect { jsonPath("$.imageUrl") { value("data:image/png;base64,CQ==") } }

        listOf(
            GeneratedImage(byteArrayOf(9), "text/plain", null),
            GeneratedImage(byteArrayOf(), "image/png", null),
        ).forEach {
            fakeGemini.image = it
            generate(userId, mealId).andExpect {
                status { isUnprocessableContent() }
                jsonPath("$.code") { value("TRAY_IMAGE_REJECTED") }
            }
        }
    }

    @Test
    fun `요리가 없는 급식은 Gemini를 부르지 않고 TRAY_IMAGE_NO_DISHES`() {
        val schoolId = createSchool("나주고등학교")
        val mealId = createMeal(schoolId, date, dishes = "[]")

        generate(createUser(schoolId), mealId).andExpect {
            status { isUnprocessableContent() }
            jsonPath("$.code") { value("TRAY_IMAGE_NO_DISHES") }
        }
        assertTrue(fakeGemini.prompts.isEmpty())
    }

    @Test
    fun `Gemini 오류 코드를 그대로 응답한다`() {
        val schoolId = createSchool("나주고등학교")
        val mealId = createMeal(schoolId, date)
        fakeGemini.failure = TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE

        generate(createUser(schoolId), mealId).andExpect {
            status { isServiceUnavailable() }
            jsonPath("$.code") { value("TRAY_IMAGE_PROVIDER_UNAVAILABLE") }
        }
    }

    @Test
    fun `없는 급식은 MEAL_NOT_FOUND, 토큰이 없으면 401`() {
        generate(createUser(), UUID.randomUUID()).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("MEAL_NOT_FOUND") }
        }
        mockMvc.post("/api/v1/me/meals/${UUID.randomUUID()}/tray-image").andExpect { status { isUnauthorized() } }
    }

    private fun generate(
        userId: UUID,
        mealId: UUID,
    ) = mockMvc.post("/api/v1/me/meals/$mealId/tray-image") { with(asUser(userId)) }
}
