package app.yechan.meal.global.neis

import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.net.http.HttpClient
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class NeisConfig {
    private val log = LoggerFactory.getLogger(javaClass)

    @Bean
    fun neisRestClient(
        properties: NeisProperties,
        jsonMapper: JsonMapper,
    ): NeisRestClient {
        if (properties.apiKey.isBlank()) log.warn("NEIS API key is not set; NEIS returns sample data only")
        val httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build()
        val requestFactory = JdkClientHttpRequestFactory(httpClient).apply { setReadTimeout(READ_TIMEOUT) }
        val restClient =
            RestClient
                .builder()
                .baseUrl(properties.baseUrl.toString())
                .requestFactory(requestFactory)
                .build()
        return NeisRestClient(restClient, properties.apiKey, jsonMapper)
    }

    private companion object {
        val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(3)
        val READ_TIMEOUT: Duration = Duration.ofSeconds(5)
    }
}
