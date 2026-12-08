package app.yechan.meal.domain.tray.client

import app.yechan.meal.domain.tray.config.TrayProperties
import app.yechan.meal.domain.tray.dto.GeneratedImage
import app.yechan.meal.domain.tray.exception.TrayErrorCode
import app.yechan.meal.global.error.BusinessException
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import tools.jackson.core.JacksonException
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.Base64

interface GeminiImageClient {
    val model: String

    fun generate(prompt: String): GeneratedImage
}

// Ported from the original GeminiImageService; only the transport changed (RestClient, key in a header).
class GeminiImageRestClient(
    private val restClient: RestClient,
    private val properties: TrayProperties,
    private val jsonMapper: JsonMapper,
) : GeminiImageClient {
    private val log = LoggerFactory.getLogger(javaClass)

    override val model: String get() = properties.model

    override fun generate(prompt: String): GeneratedImage {
        require(prompt.isNotBlank()) { "prompt must not be blank" }
        if (properties.apiKey.isBlank()) throw BusinessException(TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE)

        // No generationConfig.response_mime_type: v1beta rejects image types there, yet still returns inlineData.
        val body = mapOf("contents" to listOf(mapOf("role" to "user", "parts" to listOf(mapOf("text" to prompt)))))
        return try {
            restClient
                .post()
                .uri("/v1beta/models/{model}:generateContent", properties.model)
                .header(API_KEY_HEADER, properties.apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange { _, response ->
                    val status = response.statusCode
                    if (status.isError) {
                        log.warn("Gemini responded with {}", status.value())
                        val code =
                            if (status.is4xxClientError) {
                                TrayErrorCode.TRAY_IMAGE_REJECTED
                            } else {
                                TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE
                            }
                        throw BusinessException(code)
                    }
                    val contentType = response.headers.contentType
                    if (contentType?.type == "image") {
                        GeneratedImage(response.body.readAllBytes(), contentType.toString(), null)
                    } else {
                        parse(jsonMapper.readTree(response.body))
                    }
                }
        } catch (e: RestClientException) {
            log.warn("Gemini request failed: {}", e.javaClass.simpleName)
            throw BusinessException(TrayErrorCode.TRAY_IMAGE_PROVIDER_UNAVAILABLE)
        } catch (e: JacksonException) {
            log.warn("Gemini response was unreadable: {}", e.javaClass.simpleName)
            throw BusinessException(TrayErrorCode.TRAY_IMAGE_REJECTED)
        }
    }

    private fun parse(response: JsonNode): GeneratedImage {
        val parts =
            response
                .path("candidates")
                .path(0)
                .path("content")
                .path("parts")
        var imageBytes: ByteArray? = null
        var mimeType: String? = null
        var firstText: String? = null
        for (part in parts) {
            if (firstText == null) {
                part
                    .get("text")
                    ?.asString()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { firstText = it }
            }
            if (imageBytes == null) {
                val inlineData = part.get("inlineData") ?: part.get("inline_data")
                if (inlineData != null) {
                    val data = (inlineData.get("data") ?: inlineData.get("bytesBase64"))?.asString()
                    if (!data.isNullOrBlank()) {
                        imageBytes =
                            try {
                                Base64.getDecoder().decode(data)
                            } catch (_: IllegalArgumentException) {
                                null
                            }
                    }
                    mimeType = (inlineData.get("mimeType") ?: inlineData.get("mime_type"))?.asString() ?: mimeType
                }
            }
            if (imageBytes != null && firstText != null) break
        }
        val bytes = imageBytes ?: throw BusinessException(TrayErrorCode.TRAY_IMAGE_REJECTED)
        return GeneratedImage(bytes, mimeType, firstText)
    }

    private companion object {
        const val API_KEY_HEADER = "x-goog-api-key"
    }
}
