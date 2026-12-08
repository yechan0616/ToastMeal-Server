package app.yechan.meal.domain.school.entity

import com.fasterxml.jackson.annotation.JsonValue

enum class SchoolKind(
    @get:JsonValue val value: String,
) {
    ELEMENTARY("elementary"),
    MIDDLE("middle"),
    HIGH("high"),
    SPECIAL("special"),
    OTHER("other"),
    ;

    companion object {
        fun fromNeis(name: String?): SchoolKind =
            when (name?.trim()) {
                "초등학교" -> ELEMENTARY
                "중학교" -> MIDDLE
                "고등학교" -> HIGH
                "특수학교" -> SPECIAL
                else -> OTHER
            }

        fun fromValue(value: String): SchoolKind? = entries.firstOrNull { it.value == value }
    }
}
