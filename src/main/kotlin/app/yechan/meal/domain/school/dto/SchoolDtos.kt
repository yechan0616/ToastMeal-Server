package app.yechan.meal.domain.school.dto

import app.yechan.meal.domain.school.entity.SchoolKind
import java.util.UUID

data class SchoolResponse(
    val id: UUID,
    val name: String,
    val kind: SchoolKind,
    val region: String,
    val address: String?,
)

data class SchoolCodes(
    val id: UUID,
    val officeCode: String,
    val neisCode: String,
)

data class SchoolUpsert(
    val neisCode: String,
    val officeCode: String,
    val name: String,
    val kind: SchoolKind,
    val region: String,
    val address: String?,
)
