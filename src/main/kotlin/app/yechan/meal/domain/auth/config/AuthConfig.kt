package app.yechan.meal.domain.auth.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder
import org.springframework.security.crypto.password.DelegatingPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Duration

@Configuration(proxyBeanMethods = false)
class AuthConfig {
    @Bean
    fun passwordEncoder(): PasswordEncoder =
        DelegatingPasswordEncoder(ARGON2, mapOf(ARGON2 to Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()))

    private companion object {
        const val ARGON2 = "argon2"
    }
}

@ConfigurationProperties(prefix = "app.auth")
data class AuthProperties(
    val session: SessionPolicy,
) {
    data class SessionPolicy(
        val idleTimeout: Duration,
        val absoluteTimeout: Duration,
    ) {
        init {
            require(!idleTimeout.isNegative && !idleTimeout.isZero) { "Session idle timeout must be positive" }
            require(idleTimeout <= absoluteTimeout) { "Session idle timeout must not exceed the absolute timeout" }
        }
    }
}
