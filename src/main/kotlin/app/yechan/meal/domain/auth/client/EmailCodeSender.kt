package app.yechan.meal.domain.auth.client

import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import app.yechan.meal.domain.user.dto.Email
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

interface EmailCodeSender {
    fun send(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    )
}

// The project is local-only and has no mail server, so the code goes to the server log instead.
// A real deployment replaces this bean with an SMTP or mail-API sender.
@Component
class LoggingEmailCodeSender : EmailCodeSender {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun send(
        email: Email,
        purpose: EmailCodePurpose,
        code: String,
    ) {
        log.info("Email code for {}: {}", purpose.value, code)
    }
}
