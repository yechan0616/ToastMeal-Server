package app.yechan.meal.global.neis

import org.junit.jupiter.api.Test
import java.net.URI
import kotlin.test.assertFailsWith

class NeisPropertiesTest {
    @Test
    fun `http가 아닌 주소와 공백이 있는 키는 기동 시 거부한다`() {
        assertFailsWith<IllegalArgumentException> { NeisProperties(URI("ftp://open.neis.go.kr/hub")) }
        assertFailsWith<IllegalArgumentException> { NeisProperties(URI("https://open.neis.go.kr/hub"), "a b") }
    }

    @Test
    fun `키는 비어 있어도 된다`() {
        NeisProperties(URI("https://open.neis.go.kr/hub"))
    }
}
