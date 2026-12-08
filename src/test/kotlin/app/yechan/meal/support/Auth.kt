package app.yechan.meal.support

import app.yechan.meal.global.security.AuthenticatedUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.request.RequestPostProcessor
import java.util.UUID

fun asUser(id: UUID): RequestPostProcessor = authentication(AuthenticatedUser(id, UUID.randomUUID()).toAuthentication())
