package app.yechan.meal.domain.tray.config

import app.yechan.meal.domain.tray.client.GeminiImageClient
import app.yechan.meal.domain.tray.client.GeminiImageRestClient
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.net.http.HttpClient
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class GeminiConfig {
    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    fun geminiImageClient(
        properties: TrayProperties,
        jsonMapper: JsonMapper,
    ): GeminiImageClient {
        if (properties.apiKey.isBlank()) log.warn("Gemini API key is not set; tray image generation is unavailable")
        val httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply { setReadTimeout(READ_TIMEOUT) }
        val restClient =
            RestClient
                .builder()
                .baseUrl(properties.baseUrl.toString())
                .requestFactory(requestFactory)
                .build()
        return GeminiImageRestClient(restClient, properties, jsonMapper)
    }

    private companion object {
        val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(3)
        val READ_TIMEOUT: Duration = Duration.ofSeconds(30)
    }
}
