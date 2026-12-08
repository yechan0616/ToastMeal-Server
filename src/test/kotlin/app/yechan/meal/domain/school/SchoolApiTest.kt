package app.yechan.meal.domain.school

import app.yechan.meal.support.IntegrationTest
import org.hamcrest.Matchers.contains
import org.hamcrest.Matchers.hasSize
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.get
import java.util.UUID

class SchoolApiTest : IntegrationTest() {
    @Test
    fun `이름 일부로 검색하면 짧은 이름 순으로 준다`() {
        createSchool("나주공업고등학교")
        createSchool("나주고등학교")
        createSchool("광주고등학교")

        mockMvc.get("/api/v1/public/schools") { param("query", "나주") }.andExpect {
            status { isOk() }
            jsonPath("$[*].name") { value(contains("나주고등학교", "나주공업고등학교")) }
        }
    }

    @Test
    fun `응답에 NEIS 코드는 없고 종류는 소문자다`() {
        val id = createSchool("나주중학교", kind = "MIDDLE")

        mockMvc.get("/api/v1/public/schools") { param("query", "나주중") }.andExpect {
            status { isOk() }
            jsonPath("$[0].id") { value(id.toString()) }
            jsonPath("$[0].kind") { value("middle") }
            jsonPath("$[0].region") { value("전남광주통합특별시(전남)") }
            jsonPath("$[0].neisCode") { doesNotExist() }
            jsonPath("$[0].officeCode") { doesNotExist() }
        }
    }

    @Test
    fun `종류로 거를 수 있다`() {
        createSchool("나주중학교", kind = "MIDDLE")
        createSchool("나주고등학교", kind = "HIGH")

        mockMvc
            .get("/api/v1/public/schools") {
                param("query", "나주")
                param("kind", "high")
            }.andExpect {
                status { isOk() }
                jsonPath("$[*].name") { value(contains("나주고등학교")) }
            }
    }

    @Test
    fun `결과는 최대 20개다`() {
        repeat(25) { createSchool("나주${it}초등학교", kind = "ELEMENTARY") }

        mockMvc.get("/api/v1/public/schools") { param("query", "나주") }.andExpect {
            status { isOk() }
            jsonPath("$") { value(hasSize<Any>(20)) }
        }
    }

    @Test
    fun `LIKE 특수문자는 글자 그대로 찾는다`() {
        createSchool("나주고등학교")

        listOf("%%", "__").forEach { query ->
            mockMvc.get("/api/v1/public/schools") { param("query", query) }.andExpect {
                status { isOk() }
                jsonPath("$") { value(hasSize<Any>(0)) }
            }
        }
    }

    @Test
    fun `검색어가 공백 제외 2자 미만이거나 30자를 넘으면 SCHOOL_QUERY_INVALID`() {
        listOf("나", " 나 ", "가".repeat(31)).forEach { query ->
            mockMvc.get("/api/v1/public/schools") { param("query", query) }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("SCHOOL_QUERY_INVALID") }
            }
        }
    }

    @Test
    fun `모르는 종류는 SCHOOL_QUERY_INVALID`() {
        mockMvc
            .get("/api/v1/public/schools") {
                param("query", "나주")
                param("kind", "HIGH")
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("SCHOOL_QUERY_INVALID") }
            }
    }

    @Test
    fun `검색어가 없으면 INVALID_INPUT`() {
        mockMvc.get("/api/v1/public/schools").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_INPUT") }
        }
    }

    @Test
    fun `학교 하나를 id로 조회한다`() {
        val id = createSchool("나주고등학교")

        mockMvc.get("/api/v1/public/schools/$id").andExpect {
            status { isOk() }
            jsonPath("$.name") { value("나주고등학교") }
            jsonPath("$.kind") { value("high") }
            jsonPath("$.address") { value("나주시") }
        }
    }

    @Test
    fun `없는 학교는 SCHOOL_NOT_FOUND, 잘못된 id는 INVALID_INPUT`() {
        mockMvc.get("/api/v1/public/schools/${UUID.randomUUID()}").andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("SCHOOL_NOT_FOUND") }
        }
        mockMvc.get("/api/v1/public/schools/not-a-uuid").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_INPUT") }
        }
    }
}
