package app.yechan.meal.domain.meal.entity

import com.fasterxml.jackson.annotation.JsonValue

enum class MealType(
    @get:JsonValue val value: String,
    val neisCode: String,
) {
    BREAKFAST("breakfast", "1"),
    LUNCH("lunch", "2"),
    DINNER("dinner", "3"),
    ;

    companion object {
        fun fromNeis(code: String?): MealType? = entries.firstOrNull { it.neisCode == code?.trim() }
    }
}
