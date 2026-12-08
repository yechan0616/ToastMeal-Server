package app.yechan.meal.global.neis

import com.fasterxml.jackson.annotation.JsonProperty
import org.junit.jupiter.api.Test
import org.springframework.core.io.ClassPathResource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount.once
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam
import org.springframework.test.web.client.match.MockRestRequestMatchers.queryParamCount
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class NeisRestClientTest {
    private val builder = RestClient.builder().baseUrl(BASE_URL)
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val jsonMapper = JsonMapper.builder().build()

    @Test
    fun `성공 응답의 행과 전체 개수를 읽고 공통 파라미터와 키를 보낸다`() {
        server
            .expect(once(), requestTo(org.hamcrest.Matchers.startsWith("$BASE_URL/schoolInfo")))
            .andExpect(method(HttpMethod.GET))
            .andExpect(queryParam("Type", "json"))
            .andExpect(queryParam("pIndex", "2"))
            .andExpect(queryParam("pSize", "100"))
            .andExpect(queryParam("KEY", KEY))
            .andExpect(queryParam("ATPT_OFCDC_SC_CODE", "Q10"))
            .andRespond(withSuccess(fixture("school-info.json"), MediaType.APPLICATION_JSON))

        val page = client().fetch("schoolInfo", mapOf("ATPT_OFCDC_SC_CODE" to "Q10"), SchoolRow::class.java, 2, 100)

        assertEquals(882, page.totalCount)
        assertEquals(listOf(SchoolRow("8722030", "가거도초등학교")), page.rows.take(1))
        assertEquals(2, page.rows.size)
        server.verify()
    }

    @Test
    fun `데이터가 없다는 INFO-200은 빈 페이지가 된다`() {
        server
            .expect(requestTo(org.hamcrest.Matchers.startsWith("$BASE_URL/mealServiceDietInfo")))
            .andRespond(withSuccess(fixture("no-data.json"), MediaType.APPLICATION_JSON))

        val page = client().fetch("mealServiceDietInfo", emptyMap(), SchoolRow::class.java)

        assertEquals(NeisPage<SchoolRow>(0, emptyList()), page)
    }

    @Test
    fun `INFO-200이 아닌 오류 코드는 NeisUnavailableException이고 메시지에 키가 없다`() {
        server.expect(requestTo(org.hamcrest.Matchers.anything())).andRespond(
            withSuccess(fixture("invalid-key.json"), MediaType.APPLICATION_JSON),
        )

        val ex =
            assertFailsWith<NeisUnavailableException> {
                client().fetch(
                    "schoolInfo",
                    emptyMap(),
                    SchoolRow::class.java,
                )
            }

        assertEquals("ERROR-290", ex.reason)
        assertFalse(ex.message.orEmpty().contains(KEY))
    }

    @Test
    fun `HTTP 오류는 원인 메시지 없이 NeisUnavailableException이 된다`() {
        server.expect(requestTo(org.hamcrest.Matchers.anything())).andRespond(withStatus(HttpStatus.BAD_GATEWAY))

        val ex =
            assertFailsWith<NeisUnavailableException> {
                client().fetch(
                    "schoolInfo",
                    emptyMap(),
                    SchoolRow::class.java,
                )
            }

        assertFalse(ex.message.orEmpty().contains(KEY))
        assertEquals(null, ex.cause)
    }

    @Test
    fun `서비스 이름 항목이 없는 응답은 NeisUnavailableException이다`() {
        server.expect(requestTo(org.hamcrest.Matchers.anything())).andRespond(
            withSuccess("""{"other":[]}""", MediaType.APPLICATION_JSON),
        )

        assertFailsWith<NeisUnavailableException> { client().fetch("schoolInfo", emptyMap(), SchoolRow::class.java) }
    }

    @Test
    fun `키가 비어 있으면 KEY 파라미터를 보내지 않는다`() {
        server
            .expect(requestTo(org.hamcrest.Matchers.anything()))
            .andExpect(queryParamCount(3))
            .andRespond(withSuccess(fixture("no-data.json"), MediaType.APPLICATION_JSON))

        client(apiKey = "").fetch("schoolInfo", emptyMap(), SchoolRow::class.java)

        server.verify()
    }

    @Test
    fun `페이지 크기는 1에서 1000 사이여야 한다`() {
        listOf(0, 1001).forEach { size ->
            assertFailsWith<IllegalArgumentException> {
                client().fetch("schoolInfo", emptyMap(), SchoolRow::class.java, size = size)
            }
        }
    }

    private fun client(apiKey: String = KEY) = NeisRestClient(builder.build(), apiKey, jsonMapper)

    private fun fixture(name: String): String =
        ClassPathResource("fixtures/neis/$name").getContentAsString(Charsets.UTF_8)

    data class SchoolRow(
        @JsonProperty("SD_SCHUL_CODE") val code: String,
        @JsonProperty("SCHUL_NM") val name: String,
    )

    private companion object {
        const val BASE_URL = "http://neis.test/hub"
        const val KEY = "test-key"
    }
}
