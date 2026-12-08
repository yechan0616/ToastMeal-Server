package app.yechan.meal.domain.user

import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.asUser
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.put
import java.util.UUID

class MeApiTest : IntegrationTest() {
    @Test
    fun `내 정보는 학교가 없으면 null, 있으면 학교 정보를 준다`() {
        val schoolId = createSchool("나주고등학교")
        val noSchool = createUser(nickname = "새내기", email = "new@example.com")
        val withSchool = createUser(schoolId = schoolId)

        mockMvc.get("/api/v1/me") { with(asUser(noSchool)) }.andExpect {
            status { isOk() }
            jsonPath("$.nickname") { value("새내기") }
            jsonPath("$.email") { value("new@example.com") }
            jsonPath("$.school") { value(null) }
            jsonPath("$.passwordHash") { doesNotExist() }
        }
        mockMvc.get("/api/v1/me") { with(asUser(withSchool)) }.andExpect {
            jsonPath("$.school.id") { value(schoolId.toString()) }
            jsonPath("$.school.name") { value("나주고등학교") }
            jsonPath("$.school.kind") { value("high") }
        }
    }

    @Test
    fun `닉네임은 앞뒤 공백을 빼고 바꾼다`() {
        val userId = createUser()

        rename(userId, "  점심러  ").andExpect {
            status { isOk() }
            jsonPath("$.nickname") { value("점심러") }
        }
    }

    @Test
    fun `닉네임이 비었거나 20자를 넘거나 제어 문자가 있으면 USER_NICKNAME_INVALID`() {
        val userId = createUser()

        listOf(" ", "가".repeat(21), "점심\n러").forEach { nickname ->
            rename(userId, nickname).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("USER_NICKNAME_INVALID") }
            }
        }
    }

    @Test
    fun `내 학교를 고르고 바꿀 수 있다`() {
        val first = createSchool("나주고등학교")
        val second = createSchool("나주중학교", kind = "MIDDLE")
        val userId = createUser()

        chooseSchool(userId, first.toString()).andExpect {
            status { isOk() }
            jsonPath("$.school.name") { value("나주고등학교") }
        }
        chooseSchool(userId, second.toString()).andExpect {
            jsonPath("$.school.name") { value("나주중학교") }
        }
    }

    @Test
    fun `없는 학교는 SCHOOL_NOT_FOUND, 빠진 값은 INVALID_INPUT`() {
        val userId = createUser()

        chooseSchool(userId, UUID.randomUUID().toString()).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("SCHOOL_NOT_FOUND") }
        }
        mockMvc
            .put("/api/v1/me/school") {
                with(asUser(userId))
                contentType = MediaType.APPLICATION_JSON
                content = "{}"
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
    }

    @Test
    fun `principal의 사용자가 없으면 USER_NOT_FOUND`() {
        mockMvc.get("/api/v1/me") { with(asUser(UUID.randomUUID())) }.andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("USER_NOT_FOUND") }
        }
    }

    @Test
    fun `토큰 없이 내 정보 경로는 401`() {
        mockMvc.get("/api/v1/me").andExpect { status { isUnauthorized() } }
        mockMvc
            .put("/api/v1/me/school") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"schoolId":"${UUID.randomUUID()}"}"""
            }.andExpect { status { isUnauthorized() } }
    }

    private fun rename(
        userId: UUID,
        nickname: String,
    ) = mockMvc.patch("/api/v1/me") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("nickname" to nickname))
    }

    private fun chooseSchool(
        userId: UUID,
        schoolId: String,
    ) = mockMvc.put("/api/v1/me/school") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("schoolId" to schoolId))
    }
}
