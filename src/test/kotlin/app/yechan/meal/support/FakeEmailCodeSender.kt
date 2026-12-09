package app.yechan.meal.support

import app.yechan.meal.domain.auth.client.EmailCodeSender
import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import app.yechan.meal.domain.user.dto.Email
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration(proxyBeanMethods = false)
class FakeEmailCodeSenderConfiguration {
    @Bean
    @Primary
    fun fakeEmailCodeSender() = FakeEmailCodeSender()
}

class FakeEmailCodeSender : EmailCodeSender {
    data class Sent(
        val email: String,
        val purpose: EmailCodePurpose,
        val code: String,
    )

    val sent = mutableListOf<Sent>()

    fun reset() {
        sent.clear()
    }

    fun lastCode(email: String): String? = sent.lastOrNull { it.email == email }?.code

    override fun send(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    ) {
        sent += Sent(email.value, purpose, code)
    }
}
