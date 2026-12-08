package app.yechan.meal.domain.user.dto

@JvmInline
value class Email private constructor(
    val value: String,
) {
    companion object {
        const val MAX_LENGTH = 320

        fun parse(raw: String): Email? {
            val normalized = raw.trim().lowercase()
            if (normalized.length > MAX_LENGTH || normalized.any { it.isWhitespace() || it.isISOControl() }) return null
            val local = normalized.substringBefore('@', missingDelimiterValue = "")
            val domain = normalized.substringAfter('@', missingDelimiterValue = "")
            if (local.isEmpty() || domain.isEmpty() || '@' in domain) return null
            if ('.' !in domain || domain.startsWith('.') || domain.endsWith('.')) return null
            return Email(normalized)
        }
    }
}
