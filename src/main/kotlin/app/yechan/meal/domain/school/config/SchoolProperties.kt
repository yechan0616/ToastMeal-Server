package app.yechan.meal.domain.school.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("app.school")
data class SchoolProperties(
    val syncOnStartup: Boolean = true,
)
