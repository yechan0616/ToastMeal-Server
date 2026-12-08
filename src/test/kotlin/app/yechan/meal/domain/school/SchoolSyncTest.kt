package app.yechan.meal.domain.school

import app.yechan.meal.domain.school.service.SchoolSync
import app.yechan.meal.domain.school.service.SchoolSyncResult
import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.neisSchool
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.sql.Timestamp
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SchoolSyncTest(
    @Autowired private val sync: SchoolSync,
) : IntegrationTest() {
    @Test
    fun `모든 페이지를 가져와 학교를 저장한다`() {
        fakeNeisSchools.pages += listOf(neisSchool("1000001", "나주고등학교"), neisSchool("1000002", "나주중학교", "중학교"))
        fakeNeisSchools.pages += listOf(neisSchool("1000003", "나주초등학교", "초등학교"))

        val result = sync.sync()

        assertEquals(SchoolSyncResult(fetched = 3, saved = 3, skipped = 0, isComplete = true), result)
        assertEquals(listOf(1, 2), fakeNeisSchools.requestedPages)
        assertEquals(
            listOf("1000001" to "HIGH", "1000002" to "MIDDLE", "1000003" to "ELEMENTARY"),
            rows().map { it.first to it.third },
        )
    }

    @Test
    fun `코드가 비었거나 이미 나온 코드인 행은 건너뛴다`() {
        fakeNeisSchools.pages +=
            listOf(
                neisSchool("", "(가칭)새초등학교", "초등학교"),
                neisSchool("7531360", "고양송암고등학교", "평생학교(고)-3년6학기"),
                neisSchool("7531360", "고양송암고등학교(2년제)", "평생학교(고)-2년6학기"),
            )

        val result = sync.sync()

        assertEquals(SchoolSyncResult(fetched = 3, saved = 1, skipped = 2, isComplete = true), result)
        assertEquals(listOf(Triple("7531360", "고양송암고등학교", "OTHER")), rows())
    }

    @Test
    fun `다시 동기화하면 같은 코드의 학교를 고치고 id는 유지한다`() {
        val id = createSchool("옛이름고등학교", neisCode = "1000001")
        fakeNeisSchools.pages += listOf(neisSchool("1000001", "새이름고등학교"))

        sync.sync()

        assertEquals(
            id to "새이름고등학교",
            jdbc.queryForObject("select id, name from school") { rs, _ ->
                rs.getObject("id", UUID::class.java) to rs.getString("name")
            },
        )
    }

    @Test
    fun `NEIS가 중간에 실패하면 그때까지 저장하고 미완료로 끝난다`() {
        fakeNeisSchools.pages += listOf(neisSchool("1000001", "나주고등학교"))
        fakeNeisSchools.pages += listOf(neisSchool("1000002", "나주중학교"))
        fakeNeisSchools.failAtPage = 2

        val result = sync.sync()

        assertEquals(SchoolSyncResult(fetched = 1, saved = 1, skipped = 0, isComplete = false), result)
        assertEquals(listOf("1000001"), rows().map { it.first })
    }

    @Test
    fun `NEIS에 학교가 없으면 아무것도 저장하지 않고 끝난다`() {
        val result = sync.sync()

        assertEquals(SchoolSyncResult(fetched = 0, saved = 0, skipped = 0, isComplete = true), result)
    }

    @Test
    fun `학교가 없거나 마지막 동기화가 31일보다 오래됐으면 다시 동기화할 때다`() {
        assertTrue(sync.isStale())

        val id = createSchool("나주고등학교")
        assertFalse(sync.isStale())

        jdbc.update(
            "update school set synced_at = ? where id = ?",
            Timestamp.from(clock.instant().minus(Duration.ofDays(32))),
            id,
        )
        assertTrue(sync.isStale())
    }

    private fun rows(): List<Triple<String, String, String>> =
        jdbc.query("select neis_code, name, kind from school order by neis_code") { rs, _ ->
            Triple(rs.getString(1), rs.getString(2), rs.getString(3))
        }
}
