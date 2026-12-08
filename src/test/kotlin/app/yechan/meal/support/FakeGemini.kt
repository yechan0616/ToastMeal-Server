package app.yechan.meal.support

import app.yechan.meal.domain.tray.client.GeminiImageClient
import app.yechan.meal.domain.tray.dto.GeneratedImage
import app.yechan.meal.domain.tray.exception.TrayErrorCode
import app.yechan.meal.global.error.BusinessException
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration(proxyBeanMethods = false)
class FakeGeminiConfiguration {
    @Bean
    @Primary
    fun fakeGeminiImageClient() = FakeGeminiImageClient()
}

class FakeGeminiImageClient : GeminiImageClient {
    override val model = "fake-image-model"
    val prompts = mutableListOf<String>()
    var image = GeneratedImage(byteArrayOf(1, 2, 3), "image/png", null)
    var failure: TrayErrorCode? = null

    fun reset() {
        prompts.clear()
        image = GeneratedImage(byteArrayOf(1, 2, 3), "image/png", null)
        failure = null
    }

    override fun generate(prompt: String): GeneratedImage {
        prompts += prompt
        failure?.let { throw BusinessException(it) }
        return image
    }
}
