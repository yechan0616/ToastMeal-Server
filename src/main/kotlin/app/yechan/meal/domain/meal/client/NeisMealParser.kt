package app.yechan.meal.domain.meal.client

import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.dto.MealFact
import java.math.BigDecimal
import java.math.RoundingMode

object NeisMealParser {
    private val LINE_BREAK = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val TAG = Regex("<[^>]*>")
    private val ALLERGENS = Regex("""\s*\(\s*(\d+(?:\.\d+)*)\.?\s*\)\s*$""")
    private val CALORIES = Regex("""^\s*(\d{1,5}(?:\.\d+)?)""")
    private val ALLERGEN_NUMBERS = 1..19
    private const val MARKERS = "*-@#."

    fun dishes(raw: String?): List<Dish> = lines(raw).mapNotNull(::dish)

    fun calories(raw: String?): BigDecimal? =
        raw
            ?.let { CALORIES.find(it) }
            ?.groupValues
            ?.get(1)
            ?.toBigDecimal()
            ?.setScale(1, RoundingMode.HALF_UP)

    fun facts(raw: String?): List<MealFact> =
        lines(raw).mapNotNull { line ->
            val label = line.substringBefore(':', missingDelimiterValue = "").trim()
            val value = line.substringAfter(':', missingDelimiterValue = "").trim()
            if (label.isEmpty() || value.isEmpty()) null else MealFact(label, value)
        }

    fun clean(raw: String?): String = lines(raw).joinToString("\n")

    private fun dish(line: String): Dish? {
        val match = ALLERGENS.find(line)
        val allergens =
            match
                ?.groupValues
                ?.get(1)
                ?.split('.')
                ?.mapNotNull { it.toIntOrNull() }
                ?.filter { it in ALLERGEN_NUMBERS }
                ?.distinct()
                ?.sorted()
                .orEmpty()
        val name = (match?.let { line.removeRange(it.range) } ?: line).trim { it.isWhitespace() || it in MARKERS }
        return if (name.isEmpty()) null else Dish(name, allergens)
    }

    private fun lines(raw: String?): List<String> =
        raw
            .orEmpty()
            .split(LINE_BREAK)
            .map { TAG.replace(it, "").trim() }
            .filter { it.isNotEmpty() }
}
