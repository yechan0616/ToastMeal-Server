package app.yechan.meal.domain.meal.client

import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.dto.MealFact
import app.yechan.meal.domain.meal.entity.MealType
import app.yechan.meal.global.neis.NeisRestClient
import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.stereotype.Component
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

interface NeisMealClient {
    fun fetch(
        officeCode: String,
        schoolCode: String,
        from: LocalDate,
        to: LocalDate,
    ): List<NeisMeal>
}

data class NeisMeal(
    val date: LocalDate,
    val type: MealType,
    val rawMenu: String,
    val dishes: List<Dish>,
    val calories: BigDecimal?,
    val nutrition: List<MealFact>,
    val origin: List<MealFact>,
)

@Component
class NeisMealRestClient(
    private val neis: NeisRestClient,
) : NeisMealClient {
    override fun fetch(
        officeCode: String,
        schoolCode: String,
        from: LocalDate,
        to: LocalDate,
    ): List<NeisMeal> {
        val query =
            mapOf(
                "ATPT_OFCDC_SC_CODE" to officeCode,
                "SD_SCHUL_CODE" to schoolCode,
                "MLSV_FROM_YMD" to from.format(NEIS_DATE),
                "MLSV_TO_YMD" to to.format(NEIS_DATE),
            )
        return neis.fetch(SERVICE, query, MealRow::class.java).rows.mapNotNull { it.toMeal() }
    }

    data class MealRow(
        @JsonProperty("MLSV_YMD") val date: String?,
        @JsonProperty("MMEAL_SC_CODE") val typeCode: String?,
        @JsonProperty("DDISH_NM") val menu: String?,
        @JsonProperty("CAL_INFO") val calories: String?,
        @JsonProperty("NTR_INFO") val nutrition: String?,
        @JsonProperty("ORPLC_INFO") val origin: String?,
    ) {
        fun toMeal(): NeisMeal? {
            val type = MealType.fromNeis(typeCode) ?: return null
            val servedOn = date?.let { parseDate(it) } ?: return null
            return NeisMeal(
                date = servedOn,
                type = type,
                rawMenu = menu.orEmpty(),
                dishes = NeisMealParser.dishes(menu),
                calories = NeisMealParser.calories(calories),
                nutrition = NeisMealParser.facts(nutrition),
                origin = NeisMealParser.facts(origin),
            )
        }

        private fun parseDate(value: String): LocalDate? =
            try {
                LocalDate.parse(value.trim(), NEIS_DATE)
            } catch (_: DateTimeParseException) {
                null
            }
    }

    private companion object {
        const val SERVICE = "mealServiceDietInfo"
        val NEIS_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
    }
}
