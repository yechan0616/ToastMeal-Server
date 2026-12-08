package app.yechan.meal.domain.school.client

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
import kotlin.test.assertEquals

class NeisSchoolRestClientTest {
    private val builder = RestClient.builder().baseUrl("http://neis.test/hub")
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client =
        NeisSchoolRestClient(NeisRestClient(builder.build(), "test-key", JsonMapper.builder().build()))

    @Test
    fun `schoolInfo 행을 NeisSchool로 바꾼다`() {
        server
            .expect(requestTo(startsWith("http://neis.test/hub/schoolInfo")))
            .andExpect(queryParam("pIndex", "3"))
            .andExpect(queryParam("pSize", "1000"))
            .andRespond(
                withSuccess(
                    ClassPathResource("fixtures/neis/school-info.json").getContentAsString(Charsets.UTF_8),
                    MediaType.APPLICATION_JSON,
                ),
            )

        val page = client.fetch(3)

        assertEquals(882, page.totalCount)
        assertEquals(
            NeisSchool(
                neisCode = "8722030",
                officeCode = "Q10",
                name = "가거도초등학교",
                kindName = "초등학교",
                region = "전남광주통합특별시(전남)",
                address = "전남광주통합특별시 신안군 흑산면 가거도길 18-31",
            ),
            page.schools.first(),
        )
        server.verify()
    }

    @Test
    fun `공백 코드와 빈 주소는 빈 값으로 정리한다`() {
        server.expect(requestTo(startsWith("http://neis.test/hub/schoolInfo"))).andRespond(
            withSuccess(
                """
                {"schoolInfo":[{"head":[{"list_total_count":1},{"RESULT":{"CODE":"INFO-000"}}]},
                {"row":[{"SD_SCHUL_CODE":"       ","ATPT_OFCDC_SC_CODE":"B10","SCHUL_NM":" (가칭)새초등학교 ",
                "SCHUL_KND_SC_NM":null,"LCTN_SC_NM":"서울특별시","ORG_RDNMA":" "}]}]}
                """.trimIndent(),
                MediaType.APPLICATION_JSON,
            ),
        )

        val school = client.fetch(1).schools.single()

        assertEquals(NeisSchool("", "B10", "(가칭)새초등학교", null, "서울특별시", null), school)
    }
}
