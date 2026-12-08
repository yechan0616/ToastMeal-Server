package app.yechan.meal.domain.school.entity

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SchoolKindTest {
    @Test
    fun `NEIS 학교 종류 이름을 다섯 가지로 나눈다`() {
        assertEquals(SchoolKind.ELEMENTARY, SchoolKind.fromNeis("초등학교"))
        assertEquals(SchoolKind.MIDDLE, SchoolKind.fromNeis("중학교"))
        assertEquals(SchoolKind.HIGH, SchoolKind.fromNeis(" 고등학교 "))
        assertEquals(SchoolKind.SPECIAL, SchoolKind.fromNeis("특수학교"))
        listOf("각종학교(고)", "방송통신고등학교", "평생학교(중)-2년6학기", "", null).forEach {
            assertEquals(SchoolKind.OTHER, SchoolKind.fromNeis(it))
        }
    }

    @Test
    fun `API 값은 소문자 이름만 받는다`() {
        assertEquals(SchoolKind.HIGH, SchoolKind.fromValue("high"))
        assertNull(SchoolKind.fromValue("HIGH"))
        assertNull(SchoolKind.fromValue("고등학교"))
    }
}
