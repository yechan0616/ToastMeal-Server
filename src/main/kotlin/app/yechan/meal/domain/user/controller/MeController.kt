package app.yechan.meal.domain.user.controller

import app.yechan.meal.domain.user.dto.ChooseSchoolRequest
import app.yechan.meal.domain.user.dto.UpdateMeRequest
import app.yechan.meal.domain.user.dto.UserResponse
import app.yechan.meal.domain.user.service.Users
import app.yechan.meal.global.security.AuthenticatedUser
import jakarta.validation.Valid
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/me")
class MeController(
    private val users: Users,
) {
    @GetMapping
    fun get(
        @AuthenticationPrincipal user: AuthenticatedUser,
    ): UserResponse = users.get(user.id)

    @PatchMapping
    fun update(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: UpdateMeRequest,
    ): UserResponse = users.rename(user.id, checkNotNull(request.nickname))

    @PutMapping("/school")
    fun chooseSchool(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @Valid @RequestBody request: ChooseSchoolRequest,
    ): UserResponse = users.chooseSchool(user.id, checkNotNull(request.schoolId))
}
