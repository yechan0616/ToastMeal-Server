package app.yechan.meal.domain.tray.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

@ConfigurationProperties("app.tray")
data class TrayProperties(
    val baseUrl: URI = URI("https://generativelanguage.googleapis.com"),
    val apiKey: String = "",
    val model: String = "gemini-3-pro-image-preview",
) {
    init {
        require(baseUrl.scheme == "http" || baseUrl.scheme == "https") { "app.tray.base-url must be an http(s) URL" }
        require(model.matches(Regex("^[A-Za-z0-9.-]+$"))) { "app.tray.model must be a plain model name" }
        require(apiKey.none { it.isWhitespace() }) { "app.tray.api-key must not contain whitespace" }
    }

    override fun toString() = "TrayProperties(baseUrl=$baseUrl, model=$model)"
}
