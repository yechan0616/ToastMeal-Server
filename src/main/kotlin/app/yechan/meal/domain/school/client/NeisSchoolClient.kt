package app.yechan.meal.domain.school.client

import app.yechan.meal.global.neis.NeisRestClient
import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.stereotype.Component

interface NeisSchoolClient {
    fun fetch(
        page: Int,
        size: Int = NeisRestClient.MAX_PAGE_SIZE,
    ): NeisSchoolPage
}

data class NeisSchoolPage(
    val totalCount: Int,
    val schools: List<NeisSchool>,
)

data class NeisSchool(
    val neisCode: String,
    val officeCode: String,
    val name: String,
    val kindName: String?,
    val region: String?,
    val address: String?,
)

@Component
class NeisSchoolRestClient(
    private val neis: NeisRestClient,
) : NeisSchoolClient {
    override fun fetch(
        page: Int,
        size: Int,
    ): NeisSchoolPage {
        val result = neis.fetch(SERVICE, emptyMap(), SchoolInfoRow::class.java, page, size)
        return NeisSchoolPage(result.totalCount, result.rows.map { it.toSchool() })
    }

    data class SchoolInfoRow(
        @JsonProperty("SD_SCHUL_CODE") val schoolCode: String?,
        @JsonProperty("ATPT_OFCDC_SC_CODE") val officeCode: String?,
        @JsonProperty("SCHUL_NM") val name: String?,
        @JsonProperty("SCHUL_KND_SC_NM") val kindName: String?,
        @JsonProperty("LCTN_SC_NM") val region: String?,
        @JsonProperty("ORG_RDNMA") val address: String?,
    ) {
        fun toSchool() =
            NeisSchool(
                neisCode = schoolCode?.trim().orEmpty(),
                officeCode = officeCode?.trim().orEmpty(),
                name = name?.trim().orEmpty(),
                kindName = kindName,
                region = region?.trim(),
                address = address?.trim()?.ifEmpty { null },
            )
    }

    private companion object {
        const val SERVICE = "schoolInfo"
    }
}
