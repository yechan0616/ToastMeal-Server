package app.yechan.meal.domain.auth

import app.yechan.meal.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuthApiTest : IntegrationTest() {
    @Test
    fun `가입하면 201과 세션을 주고 그 토큰으로 내 정보를 본다`() {
        val result =
            signUp(" Student@Example.COM ", PASSWORD, " 급식러 ").andExpect {
                status { isCreated() }
                header { string(HttpHeaders.LOCATION, "/api/v1/me") }
                header { string(HttpHeaders.CACHE_CONTROL, "no-store") }
                jsonPath("$.user.email") { value("student@example.com") }
                jsonPath("$.user.nickname") { value("급식러") }
                jsonPath("$.user.school") { value(null) }
                jsonPath("$.expiresAt") { exists() }
            }
        val token = token(result)

        assertTrue(token.startsWith("tm_"))
        me(token).andExpect {
            status { isOk() }
            jsonPath("$.email") { value("student@example.com") }
        }
    }

    @Test
    fun `비밀번호는 Argon2 해시로만 저장하고 토큰은 해시로만 저장한다`() {
        val token = token(signUp("student@example.com", PASSWORD, "급식러"))

        val hash = checkNotNull(jdbc.queryForObject("select password_hash from app_user", String::class.java))
        assertTrue(hash.startsWith("{argon2}"))
        assertEquals(
            1,
            jdbc.queryForObject(
                "select count(*) from user_session where token_hash = sha256(convert_to(?, 'UTF8'))",
                Int::class.java,
                token,
            ),
        )
        assertEquals(
            0,
            jdbc.queryForObject(
                "select count(*) from user_session where position(convert_to(?, 'UTF8') in token_hash) > 0",
                Int::class.java,
                token,
            ),
        )
    }

    @Test
    fun `이미 가입한 이메일은 대소문자와 상관없이 AUTH_EMAIL_TAKEN`() {
        signUp("student@example.com", PASSWORD, "급식러")

        signUp("STUDENT@example.com", PASSWORD, "다른사람").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("AUTH_EMAIL_TAKEN") }
        }
    }

    @Test
    fun `비밀번호가 8자 미만, 64자 초과, 이메일을 포함하면 AUTH_PASSWORD_WEAK`() {
        listOf("short7!", "a".repeat(65), "xx student@example.com xx").forEach { password ->
            signUp("student@example.com", password, "급식러").andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("AUTH_PASSWORD_WEAK") }
            }
        }
        signUp("student@example.com", "a".repeat(8), "급식러").andExpect { status { isCreated() } }
    }

    @Test
    fun `이메일 형식이 틀리면 AUTH_EMAIL_INVALID, 닉네임이 틀리면 USER_NICKNAME_INVALID`() {
        listOf("no-at-sign", "a@b", "a@@b.com", "a b@c.com").forEach { email ->
            signUp(email, PASSWORD, "급식러").andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("AUTH_EMAIL_INVALID") }
            }
        }
        listOf("   ", "가".repeat(21), "급식\u0000러").forEach { nickname ->
            signUp("student@example.com", PASSWORD, nickname).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("USER_NICKNAME_INVALID") }
            }
        }
        assertEquals(0, jdbc.queryForObject("select count(*) from app_user", Int::class.java))
    }

    @Test
    fun `필드가 없으면 INVALID_INPUT`() {
        mockMvc
            .post("/api/v1/auth/sign-up") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"email":"student@example.com"}"""
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
    }

    @Test
    fun `로그인은 이메일 대소문자를 무시하고 새 세션을 준다`() {
        signUp("student@example.com", PASSWORD, "급식러")

        val token =
            token(
                signIn(" STUDENT@example.com", PASSWORD).andExpect {
                    status { isOk() }
                    header { string(HttpHeaders.CACHE_CONTROL, "no-store") }
                    jsonPath("$.user.nickname") { value("급식러") }
                },
            )

        me(token).andExpect { status { isOk() } }
    }

    @Test
    fun `없는 이메일과 틀린 비밀번호는 같은 AUTH_SIGN_IN_FAILED`() {
        signUp("student@example.com", PASSWORD, "급식러")

        listOf("nobody@example.com" to PASSWORD, "student@example.com" to "wrong-password", "not-an-email" to PASSWORD)
            .forEach { (email, password) ->
                signIn(email, password).andExpect {
                    status { isUnauthorized() }
                    jsonPath("$.code") { value("AUTH_SIGN_IN_FAILED") }
                }
            }
    }

    @Test
    fun `5번 틀리면 15분 동안 맞는 비밀번호도 거부하고 지나면 다시 된다`() {
        signUp("student@example.com", PASSWORD, "급식러")

        repeat(5) { signIn("student@example.com", "wrong-password").andExpect { status { isUnauthorized() } } }
        signIn("student@example.com", PASSWORD).andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("AUTH_SIGN_IN_FAILED") }
        }

        clock.advance(Duration.ofMinutes(15))
        signIn("student@example.com", PASSWORD).andExpect { status { isOk() } }
        assertEquals(
            listOf(0 to null),
            jdbc.query("select failed_sign_ins, locked_until from app_user") { rs, _ ->
                rs.getInt(1) to
                    rs.getTimestamp(2)
            },
        )
    }

    @Test
    fun `성공하면 실패 횟수를 초기화한다`() {
        signUp("student@example.com", PASSWORD, "급식러")

        repeat(4) { signIn("student@example.com", "wrong-password") }
        signIn("student@example.com", PASSWORD).andExpect { status { isOk() } }
        repeat(4) { signIn("student@example.com", "wrong-password") }

        signIn("student@example.com", PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `로그아웃하면 그 토큰만 쓸 수 없다`() {
        val first = token(signUp("student@example.com", PASSWORD, "급식러"))
        val second = token(signIn("student@example.com", PASSWORD))

        mockMvc.post("/api/v1/auth/sign-out") { bearer(first) }.andExpect { status { isNoContent() } }

        me(first).andExpect { status { isUnauthorized() } }
        me(second).andExpect { status { isOk() } }
    }

    @Test
    fun `30일 동안 쓰지 않거나 180일이 지나면 세션이 만료된다`() {
        val idle = token(signUp("student@example.com", PASSWORD, "급식러"))
        val active = token(signIn("student@example.com", PASSWORD))

        repeat(6) {
            clock.advance(Duration.ofDays(29))
            me(active).andExpect { status { isOk() } }
        }
        me(idle).andExpect { status { isUnauthorized() } }

        clock.advance(Duration.ofDays(7))
        me(active).andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `마지막 사용 시각은 5분에 한 번만 갱신한다`() {
        val token = token(signUp("student@example.com", PASSWORD, "급식러"))
        val created = lastUsedAt()

        clock.advance(Duration.ofMinutes(4))
        me(token)
        assertEquals(created, lastUsedAt())

        clock.advance(Duration.ofMinutes(1))
        me(token)
        assertEquals(created.plus(Duration.ofMinutes(5)), lastUsedAt())
    }

    @Test
    fun `비밀번호를 바꾸면 다른 세션은 끊기고 지금 세션과 새 비밀번호만 쓸 수 있다`() {
        val current = token(signUp("student@example.com", PASSWORD, "급식러"))
        val other = token(signIn("student@example.com", PASSWORD))

        changePassword(current, PASSWORD, NEW_PASSWORD).andExpect { status { isNoContent() } }

        me(current).andExpect { status { isOk() } }
        me(other).andExpect { status { isUnauthorized() } }
        signIn("student@example.com", PASSWORD).andExpect { status { isUnauthorized() } }
        signIn("student@example.com", NEW_PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `현재 비밀번호가 틀리면 AUTH_PASSWORD_INVALID, 새 비밀번호가 약하면 AUTH_PASSWORD_WEAK`() {
        val token = token(signUp("student@example.com", PASSWORD, "급식러"))

        changePassword(token, "wrong-password", NEW_PASSWORD).andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("AUTH_PASSWORD_INVALID") }
        }
        changePassword(token, PASSWORD, "short").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("AUTH_PASSWORD_WEAK") }
        }
        signIn("student@example.com", PASSWORD).andExpect { status { isOk() } }
    }

    @Test
    fun `탈퇴하면 계정과 세션이 지워지고 같은 이메일로 다시 가입할 수 있다`() {
        val token = token(signUp("student@example.com", PASSWORD, "급식러"))

        deleteAccount(token, "wrong-password").andExpect {
            status { isUnauthorized() }
            jsonPath("$.code") { value("AUTH_PASSWORD_INVALID") }
        }
        deleteAccount(token, PASSWORD).andExpect { status { isNoContent() } }

        me(token).andExpect { status { isUnauthorized() } }
        assertEquals(0, jdbc.queryForObject("select count(*) from user_session", Int::class.java))
        signIn("student@example.com", PASSWORD).andExpect { status { isUnauthorized() } }
        signUp("student@example.com", PASSWORD, "급식러").andExpect { status { isCreated() } }
    }

    @Test
    fun `로그인이 필요한 auth 경로는 토큰 없이 401`() {
        mockMvc.post("/api/v1/auth/sign-out").andExpect { status { isUnauthorized() } }
        mockMvc
            .put("/api/v1/me/password") {
                contentType = MediaType.APPLICATION_JSON
                content = """{"currentPassword":"a","newPassword":"b"}"""
            }.andExpect { status { isUnauthorized() } }
    }

    // Asks for a code first, like the app does; a refused request (taken, too soon) reuses the last code.
    private fun signUp(
        email: String,
        password: String,
        nickname: String,
    ): ResultActionsDsl {
        sendCode(email)
        val normalized = email.trim().lowercase()
        val code = fakeMail.lastCode(normalized) ?: "000000"
        return mockMvc.post("/api/v1/auth/sign-up") {
            contentType = MediaType.APPLICATION_JSON
            content =
                json.writeValueAsString(
                    mapOf("email" to email, "password" to password, "nickname" to nickname, "code" to code),
                )
        }
    }

    private fun sendCode(email: String) =
        mockMvc.post("/api/v1/auth/email-codes") {
            contentType = MediaType.APPLICATION_JSON
            content = json.writeValueAsString(mapOf("email" to email, "purpose" to "sign-up"))
        }

    private fun signIn(
        email: String,
        password: String,
    ) = mockMvc.post("/api/v1/auth/sign-in") {
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("email" to email, "password" to password))
    }

    private fun changePassword(
        token: String,
        current: String,
        new: String,
    ) = mockMvc.put("/api/v1/me/password") {
        bearer(token)
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("currentPassword" to current, "newPassword" to new))
    }

    private fun deleteAccount(
        token: String,
        password: String,
    ) = mockMvc.delete("/api/v1/me") {
        bearer(token)
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(mapOf("password" to password))
    }

    private fun me(token: String) = mockMvc.get("/api/v1/me") { bearer(token) }

    private fun token(result: ResultActionsDsl): String =
        json.readTree(result.andReturn().response.contentAsString)["token"].asString()

    private fun lastUsedAt() =
        checkNotNull(
            jdbc.queryForObject("select last_used_at from user_session", java.sql.Timestamp::class.java),
        ).toInstant()

    private fun org.springframework.test.web.servlet.MockHttpServletRequestDsl.bearer(token: String) {
        header(HttpHeaders.AUTHORIZATION, "Bearer $token")
    }

    private companion object {
        const val PASSWORD = "correct-horse-battery"
        const val NEW_PASSWORD = "new-staple-password"
    }
}
