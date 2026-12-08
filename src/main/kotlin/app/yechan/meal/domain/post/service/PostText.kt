package app.yechan.meal.domain.post.service

import app.yechan.meal.global.error.BusinessException
import app.yechan.meal.global.error.CommonErrorCode
import app.yechan.meal.global.error.FieldViolation

internal object PostText {
    fun line(
        field: String,
        raw: String,
        max: Int,
    ): String = checked(field, raw.filterNot { it.isISOControl() }.trim(), max)

    fun body(
        field: String,
        raw: String,
        max: Int,
    ): String {
        val cleaned =
            raw
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .filter { !it.isISOControl() || it == '\n' || it == '\t' }
                .trim()
        return checked(field, cleaned, max)
    }

    private fun checked(
        field: String,
        value: String,
        max: Int,
    ): String {
        if (value.isEmpty() || value.length > max) {
            throw BusinessException(
                CommonErrorCode.INVALID_INPUT,
                violations = listOf(FieldViolation(field, "must be 1 to $max characters")),
            )
        }
        return value
    }
}
