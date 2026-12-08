package app.yechan.meal.global.neis

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

@ConfigurationProperties("app.neis")
data class NeisProperties(
    val baseUrl: URI,
    val apiKey: String = "",
) {
    init {
        require(baseUrl.scheme == "http" || baseUrl.scheme == "https") { "app.neis.base-url must be an http(s) URL" }
        require(apiKey.none { it.isWhitespace() }) { "app.neis.api-key must not contain whitespace" }
    }
}
