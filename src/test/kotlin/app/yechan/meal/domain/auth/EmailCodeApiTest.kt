package app.yechan.meal.domain.auth

import app.yechan.meal.domain.auth.entity.EmailCodePurpose
import app.yechan.meal.support.IntegrationTest
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EmailCodeApiTest : IntegrationTest() {
    @Test
    fun `가입 인증코드는 6자리로 보내고 DB에는 해시만 남긴다`() {
        sendCode(" Student@Example.COM ", "sign-up").andExpect { status { isNoContent() } }

        val sent = fakeMail.sent.single()
        assertEquals("student@example.com", sent.email)
        assertEquals(EmailCodePurpose.SIGN_UP, sent.purpose)
        assertTrue(sent.code.matches(Regex("\\d{6}")))
        assertEquals(
            listOf("student@example.com" to "SIGN_UP"),
            jdbc.query("select email, purpose from email_code") { rs, _ -> rs.getString(1) to rs.getString(2) },
        )
        assertEquals(
            0,
            jdbc.queryForObject(
                "select count(*) from email_code where position(convert_to(?, 'UTF8') in code_hash) > 0",
                Int::class.java,
                sent.code,
            ),
        )
    }

    @Test
    fun `가입 인증코드 요청에서 이미 가입한 이메일과 틀린 형식을 바로 알려준다`() {
        signUp("student@example.com")
        fakeMail.reset()

        sendCode("STUDENT@example.com", "sign-up").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("AUTH_EMAIL_TAKEN") }
        }
        sendCode("no-at-sign", "sign-up").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("AUTH_EMAIL_INVALID") }
        }
        sendCode("other@example.com", "login").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_INPUT") }
        }
        assertTrue(fakeMail.sent.isEmpty())
    }

    @Test
    fun `30초 안에 다시 요청하면 AUTH_EMAIL_CODE_TOO_SOON, 지나면 새 코드가 이전 코드를 대신한다`() {
        sendCode(EMAIL, "sign-up")
        val first = code()

        clock.advance(Duration.ofSeconds(29))
        sendCode(EMAIL, "sign-up").andExpect {
            status { isTooManyRequests() }
            jsonPath("$.code") { value("AUTH_EMAIL_CODE_TOO_SOON") }
        }

        clock.advance(Duration.ofSeconds(1))
        sendCode(EMAIL, "sign-up").andExpect { status { isNoContent() } }
        val second = code()

        if (first != second) verify(first).andExpect { jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") } }
        verify(second).andExpect { status { isNoContent() } }
    }

    @Test
    fun `맞는 코드는 204, 틀린 코드는 AUTH_EMAIL_CODE_INVALID, 5번 틀리면 코드가 사라진다`() {
        sendCode(EMAIL, "sign-up")
        val code = code()
        val wrong = wrongCode(code)

        verify(code).andExpect { status { isNoContent() } }
        repeat(5) {
            verify(wrong).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") }
            }
        }

        verify(code).andExpect { jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") } }
        assertEquals(0, jdbc.queryForObject("select count(*) from email_code", Int::class.java))
    }

    @Test
    fun `코드는 30분 뒤 만료되고 목적이 다르면 쓸 수 없다`() {
        sendCode(EMAIL, "sign-up")
        val code = code()

        verify(code, purpose = "reset-password").andExpect { jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") } }

        clock.advance(Duration.ofMinutes(29))
        verify(code).andExpect { status { isNoContent() } }
        clock.advance(Duration.ofMinutes(1))
        verify(code).andExpect { jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") } }
    }

    @Test
    fun `가입은 맞는 코드가 있어야 하고 코드는 한 번만 쓴다`() {
        sendCode(EMAIL, "sign-up")
        val code = code()

        signUpWith(EMAIL, PASSWORD, wrongCode(code)).andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") }
        }
        signUpWith(EMAIL, PASSWORD, code).andExpect { status { isCreated() } }

        assertEquals(0, jdbc.queryForObject("select count(*) from email_code", Int::class.java))
        assertEquals(1, jdbc.queryForObject("select count(*) from app_user", Int::class.java))
    }

    @Test
    fun `비밀번호나 닉네임이 틀려 가입이 실패해도 코드는 남는다`() {
        sendCode(EMAIL, "sign-up")
        val code = code()

        signUpWith(EMAIL, "short", code).andExpect { jsonPath("$.code") { value("AUTH_PASSWORD_WEAK") } }
        signUpWith(EMAIL, PASSWORD, code, nickname = "  ").andExpect {
            jsonPath("$.code") { value("USER_NICKNAME_INVALID") }
        }

        signUpWith(EMAIL, PASSWORD, code).andExpect { status { isCreated() } }
    }

    @Test
    fun `가입하지 않은 이메일로 재설정을 요청해도 204이고 아무것도 보내지 않는다`() {
        sendCode("nobody@example.com", "reset-password").andExpect { status { isNoContent() } }

        assertTrue(fakeMail.sent.isEmpty())
        assertEquals(0, jdbc.queryForObject("select count(*) from email_code", Int::class.java))
    }

    @Test
    fun `재설정하면 새 비밀번호로만 로그인되고 모든 세션이 끊기며 잠금도 풀린다`() {
        val token = token(signUp(EMAIL))
        repeat(5) { signIn(PASSWORD.reversed()) }
        signIn(PASSWORD).andExpect { status { isUnauthorized() } }

        sendCode(EMAIL, "reset-password").andExpect { status { isNoContent() } }
        val code = code()
        verify(code, purpose = "reset-password").andExpect { status { isNoContent() } }
        reset(code, NEW_PASSWORD).andExpect { status { isNoContent() } }

        mockMvc.get("/api/v1/me") { header(HttpHeaders.AUTHORIZATION, "Bearer $token") }.andExpect {
            status { isUnauthorized() }
        }
        signIn(PASSWORD).andExpect { status { isUnauthorized() } }
        signIn(NEW_PASSWORD).andExpect { status { isOk() } }
        reset(code, "another-password").andExpect { jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") } }
    }

    @Test
    fun `재설정 비밀번호가 약하면 AUTH_PASSWORD_WEAK이고 코드는 남는다, 가입 코드로는 재설정할 수 없다`() {
        signUp(EMAIL)
        sendCode(EMAIL, "reset-password")
        val code = code()

        reset(code, "short").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("AUTH_PASSWORD_WEAK") }
        }
        reset(code, NEW_PASSWORD).andExpect { status { isNoContent() } }

        sendCode("second@example.com", "sign-up")
        val signUpCode = checkNotNull(fakeMail.lastCode("second@example.com"))
        reset(signUpCode, NEW_PASSWORD, email = "second@example.com").andExpect {
            jsonPath("$.code") { value("AUTH_EMAIL_CODE_INVALID") }
        }
    }

    @Test
    fun `인증코드와 재설정 경로는 토큰 없이 들어온다`() {
        sendCode(EMAIL, "sign-up").andExpect { status { isNoContent() } }
        verify("000000").andExpect { status { isBadRequest() } }
        reset("000000", NEW_PASSWORD).andExpect { status { isBadRequest() } }
    }

    private fun code(): String = checkNotNull(fakeMail.lastCode(EMAIL))

    private fun wrongCode(code: String) = if (code == "000000") "111111" else "000000"

    private fun sendCode(
        email: String,
        purpose: String,
    ) = post("/api/v1/auth/email-codes", mapOf("email" to email, "purpose" to purpose))

    private fun verify(
        code: String,
        purpose: String = "sign-up",
    ) = post("/api/v1/auth/email-codes/verify", mapOf("email" to EMAIL, "purpose" to purpose, "code" to code))

    private fun reset(
        code: String,
        newPassword: String,
        email: String = EMAIL,
    ) = post("/api/v1/auth/password-reset", mapOf("email" to email, "code" to code, "newPassword" to newPassword))

    private fun signUp(email: String): ResultActionsDsl {
        sendCode(email, "sign-up")
        return signUpWith(email, PASSWORD, checkNotNull(fakeMail.lastCode(email))).andExpect {
            status { isCreated() }
        }
    }

    private fun signUpWith(
        email: String,
        password: String,
        code: String,
        nickname: String = "급식러",
    ) = post(
        "/api/v1/auth/sign-up",
        mapOf("email" to email, "password" to password, "nickname" to nickname, "code" to code),
    )

    private fun signIn(password: String) = post("/api/v1/auth/sign-in", mapOf("email" to EMAIL, "password" to password))

    private fun post(
        path: String,
        body: Map<String, String>,
    ) = mockMvc.post(path) {
        contentType = MediaType.APPLICATION_JSON
        content = json.writeValueAsString(body)
    }

    private fun token(result: ResultActionsDsl): String =
        json.readTree(result.andReturn().response.contentAsString)["token"].asString()

    private companion object {
        const val EMAIL = "student@example.com"
        const val PASSWORD = "correct-horse-battery"
        const val NEW_PASSWORD = "new-staple-password"
    }
}
