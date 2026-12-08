package app.yechan.meal.domain.user.dto

import app.yechan.meal.domain.school.dto.SchoolResponse
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class UserResponse(
    val id: UUID,
    val email: String,
    val nickname: String,
    val school: SchoolResponse?,
)

data class UpdateMeRequest(
    @field:NotNull @field:Size(max = 40) val nickname: String?,
)

data class ChooseSchoolRequest(
    @field:NotNull val schoolId: UUID?,
)

class Account(
    val id: UUID,
    val email: String,
    val passwordHash: String,
    val lockedUntil: Instant?,
) {
    override fun toString() = "Account(id=$id)"
}
