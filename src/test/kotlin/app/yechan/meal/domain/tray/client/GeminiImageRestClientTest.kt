package app.yechan.meal.domain.tray.client

import app.yechan.meal.domain.tray.config.TrayProperties
import app.yechan.meal.domain.tray.exception.TrayErrorCode
import app.yechan.meal.global.error.BusinessException
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount.never
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.anything
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.io.IOException
import java.net.URI
import java.util.Base64
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GeminiImageRestClientTest {
    private val builder = RestClient.builder().baseUrl(BASE_URL)
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val png = byteArrayOf(-119, 80, 78, 71)
    private val pngBase64 = Base64.getEncoder().encodeToString(png)

    @Test
    fun `원본과 같은 본문을 보내고 키는 쿼리가 아니라 헤더로 보낸다`() {
        server
            .expect(requestTo("$BASE_URL/v1beta/models/gemini-3-pro-image-preview:generateContent"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("x-goog-api-key", KEY))
            .andExpect(jsonPath("$.contents[0].role").value("user"))
            .andExpect(jsonPath("$.contents[0].parts[0].text").value("급식판 프롬프트"))
            .andExpect(jsonPath("$.generationConfig").doesNotExist())
            .andExpect(content().string(not(containsString(KEY))))
            .andRespond(withSuccess(inlineData("inlineData", "mimeType"), MediaType.APPLICATION_JSON))

        val image = client().generate("급식판 프롬프트")

        assertContentEquals(png, image.bytes)
        assertEquals("image/png", image.mimeType)
        assertEquals("설명", image.text)
        server.verify()
    }

    @Test
    fun `snake_case 응답과 이미지를 바로 주는 응답도 읽는다`() {
        server
            .expect(
                anything(),
            ).andRespond(withSuccess(inlineData("inline_data", "mime_type"), MediaType.APPLICATION_JSON))
        assertContentEquals(png, client().generate("p").bytes)

        server.reset()
        server.expect(anything()).andRespond(withSuccess(png, MediaType.IMAGE_JPEG))
        val direct = client().generate("p")
        assertContentEquals(png, direct.bytes)
        assertEquals("image/jpeg", direct.mimeType)
    }

    @Test
    fun `이미지가 없는 응답과 4xx는 TRAY_IMAGE_REJECTED`() {
        server.expect(anything()).andRespond(
            withSuccess("""{"candidates":[{"content":{"parts":[{"text":"no image"}]}}]}""", MediaType.APPLICATION_JSON),
        )
        assertCode(TrayErrorCode.TRAY_IMAGE_REJECTED) { client().generate("p") }

        server.reset()
        server.expect(anything()).andRespond(withStatus(HttpStatus.BAD_REQUEST).body("""{"error":"$KEY"}"""))
        assertCode(TrayErrorCode.TRAY_IMAGE_REJECTED) { client().generate("p") }
    }

    @Test
    fun `5xx와 네트워크 오류는 TRAY_IMAGE_PROVIDER_UNAVAILABLE`() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE))
        assertCode(TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE) { client().generate("p") }

        server.reset()
        server.expect(anything()).andRespond(withException(IOException("timeout")))
        assertCode(TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE) { client().generate("p") }
    }

    @Test
    fun `키가 없으면 Gemini를 부르지 않고 TRAY_IMAGE_PROVIDER_UNAVAILABLE`() {
        server.expect(never(), anything())

        assertCode(TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE) { client(apiKey = "").generate("p") }
        server.verify()
    }

    @Test
    fun `모델 이름은 경로에 들어가므로 영문·숫자·점·하이픈만 허용한다`() {
        assertFailsWith<IllegalArgumentException> { TrayProperties(model = "../admin?x=") }
    }

    private fun client(apiKey: String = KEY) =
        GeminiImageRestClient(builder.build(), TrayProperties(URI(BASE_URL), apiKey), JsonMapper.builder().build())

    private fun inlineData(
        field: String,
        mimeField: String,
    ) = """
        {"candidates":[{"content":{"parts":[
          {"text":"설명"},
          {"$field":{"$mimeField":"image/png","data":"$pngBase64"}}
        ]}}]}
        """.trimIndent()

    private fun assertCode(
        code: TrayErrorCode,
        block: () -> Unit,
    ) {
        assertEquals(code, assertFailsWith<BusinessException> { block() }.errorCode)
    }

    private companion object {
        const val BASE_URL = "http://gemini.test"
        const val KEY = "test-gemini-key"
    }
}
