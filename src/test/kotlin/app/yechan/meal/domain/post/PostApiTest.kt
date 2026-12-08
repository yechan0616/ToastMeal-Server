package app.yechan.meal.domain.post

import app.yechan.meal.support.IntegrationTest
import app.yechan.meal.support.asUser
import org.hamcrest.Matchers.contains
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import java.time.Duration
import java.util.UUID
import kotlin.test.assertEquals

class PostApiTest : IntegrationTest() {
    private lateinit var schoolId: UUID
    private lateinit var otherSchoolId: UUID
    private lateinit var alice: UUID
    private lateinit var bob: UUID
    private lateinit var carol: UUID

    @BeforeEach
    fun setUp() {
        schoolId = createSchool("나주고등학교")
        otherSchoolId = createSchool("광주고등학교")
        alice = createUser(schoolId, nickname = "앨리스")
        bob = createUser(schoolId, nickname = "밥")
        carol = createUser(otherSchoolId, nickname = "캐럴")
    }

    @Test
    fun `내 학교 게시판에 글을 쓰면 201과 Location을 준다`() {
        write(alice, schoolId, "  오늘 급식 맛있다  ", "  돈까스 최고\r\n내일도 나왔으면  ").andExpect {
            status { isCreated() }
            header { exists(HttpHeaders.LOCATION) }
            jsonPath("$.title") { value("오늘 급식 맛있다") }
            jsonPath("$.content") { value("돈까스 최고\n내일도 나왔으면") }
            jsonPath("$.author.nickname") { value("앨리스") }
            jsonPath("$.author.email") { doesNotExist() }
            jsonPath("$.schoolId") { value(schoolId.toString()) }
            jsonPath("$.viewCount") { value(0) }
            jsonPath("$.commentCount") { value(0) }
            jsonPath("$.isMine") { value(true) }
        }
    }

    @Test
    fun `다른 학교 게시판에는 POST_SCHOOL_MISMATCH, 학교가 없으면 USER_SCHOOL_REQUIRED`() {
        write(carol, schoolId, "제목", "내용").andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("POST_SCHOOL_MISMATCH") }
        }
        write(createUser(), schoolId, "제목", "내용").andExpect {
            status { isConflict() }
            jsonPath("$.code") { value("USER_SCHOOL_REQUIRED") }
        }
        write(alice, UUID.randomUUID(), "제목", "내용").andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("SCHOOL_NOT_FOUND") }
        }
    }

    @Test
    fun `제목·본문이 공백뿐이거나 길이를 넘으면 INVALID_INPUT`() {
        listOf(
            "   " to "내용",
            "제목" to "\n\t ",
            "가".repeat(61) to "내용",
            "제목" to "가".repeat(2001),
        ).forEach { (title, content) ->
            write(alice, schoolId, title, content).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
        write(alice, schoolId, "가".repeat(60), "가".repeat(2000)).andExpect { status { isCreated() } }
    }

    @Test
    fun `제목의 줄바꿈과 제어 문자는 지우고 본문은 줄바꿈·탭만 남긴다`() {
        write(alice, schoolId, "제\n목\u0007", "본\u0000문\n\t끝").andExpect {
            jsonPath("$.title") { value("제목") }
            jsonPath("$.content") { value("본문\n\t끝") }
        }
    }

    @Test
    fun `목록은 최신순 페이지네이션이고 다른 학교 사용자도 읽을 수 있다`() {
        repeat(3) { index ->
            write(alice, schoolId, "글 $index", "내용")
            clock.advance(Duration.ofMinutes(1))
        }
        write(carol, otherSchoolId, "다른 학교 글", "내용")

        list(carol, schoolId, page = 0, size = 2).andExpect {
            status { isOk() }
            jsonPath("$.items[*].title") { value(contains("글 2", "글 1")) }
            jsonPath("$.items[0].author.nickname") { value("앨리스") }
            jsonPath("$.items[0].content") { doesNotExist() }
            jsonPath("$.totalItems") { value(3) }
            jsonPath("$.totalPages") { value(2) }
        }
        list(alice, schoolId, page = 1, size = 2).andExpect {
            jsonPath("$.items[*].title") { value(contains("글 0")) }
        }
    }

    @Test
    fun `목록의 댓글 수는 실제 댓글 수다`() {
        val postId = id(write(alice, schoolId, "글", "내용"))
        repeat(2) { comment(bob, postId, "댓글") }

        list(alice, schoolId).andExpect { jsonPath("$.items[0].commentCount") { value(2) } }

        jdbc.update("delete from app_user where id = ?", bob)
        list(alice, schoolId).andExpect { jsonPath("$.items[0].commentCount") { value(0) } }
    }

    @Test
    fun `목록 페이지 값이 범위를 벗어나면 INVALID_INPUT, 없는 학교는 SCHOOL_NOT_FOUND`() {
        list(alice, schoolId, page = -1).andExpect { jsonPath("$.code") { value("INVALID_INPUT") } }
        list(alice, schoolId, size = 51).andExpect { jsonPath("$.code") { value("INVALID_INPUT") } }
        list(alice, UUID.randomUUID()).andExpect { jsonPath("$.code") { value("SCHOOL_NOT_FOUND") } }
    }

    @Test
    fun `상세를 볼 때마다 조회 수가 오르고 수정 시각은 바뀌지 않는다`() {
        val postId = id(write(alice, schoolId, "글", "내용"))
        clock.advance(Duration.ofMinutes(10))

        read(bob, postId).andExpect {
            jsonPath("$.viewCount") { value(1) }
            jsonPath("$.isMine") { value(false) }
        }
        read(alice, postId).andExpect {
            jsonPath("$.viewCount") { value(2) }
            jsonPath("$.isMine") { value(true) }
        }
        val (created, updated) =
            jdbc.queryForObject("select created_at, updated_at from post") { rs, _ ->
                rs.getTimestamp(1) to
                    rs.getTimestamp(2)
            }
        assertEquals(created, updated)
    }

    @Test
    fun `없는 글은 POST_NOT_FOUND`() {
        read(alice, UUID.randomUUID()).andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("POST_NOT_FOUND") }
        }
    }

    @Test
    fun `작성자는 제목이나 본문만 골라 고칠 수 있고 조회 수는 유지된다`() {
        val postId = id(write(alice, schoolId, "글", "내용"))
        read(bob, postId)
        clock.advance(Duration.ofMinutes(1))

        edit(alice, postId, """{"title":"고친 글"}""").andExpect {
            status { isOk() }
            jsonPath("$.title") { value("고친 글") }
            jsonPath("$.content") { value("내용") }
            jsonPath("$.viewCount") { value(1) }
        }
        edit(alice, postId, """{"content":"고친 내용"}""").andExpect {
            jsonPath("$.title") { value("고친 글") }
            jsonPath("$.content") { value("고친 내용") }
        }
        edit(alice, postId, "{}").andExpect {
            status { isBadRequest() }
            jsonPath("$.code") { value("INVALID_INPUT") }
        }
    }

    @Test
    fun `남의 글은 고치거나 지울 수 없다 - POST_FORBIDDEN`() {
        val postId = id(write(alice, schoolId, "글", "내용"))

        edit(bob, postId, """{"title":"남의 글"}""").andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("POST_FORBIDDEN") }
        }
        mockMvc.delete("/api/v1/posts/$postId") { with(asUser(bob)) }.andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("POST_FORBIDDEN") }
        }
    }

    @Test
    fun `글을 지우면 댓글도 지워진다`() {
        val postId = id(write(alice, schoolId, "글", "내용"))
        comment(bob, postId, "댓글")

        mockMvc.delete("/api/v1/posts/$postId") { with(asUser(alice)) }.andExpect { status { isNoContent() } }

        read(alice, postId).andExpect { jsonPath("$.code") { value("POST_NOT_FOUND") } }
        assertEquals(0, jdbc.queryForObject("select count(*) from comment", Int::class.java))
    }

    @Test
    fun `탈퇴하면 그 사람의 글이 지워진다`() {
        write(alice, schoolId, "글", "내용")

        jdbc.update("delete from app_user where id = ?", alice)

        assertEquals(0, jdbc.queryForObject("select count(*) from post", Int::class.java))
    }

    @Test
    fun `게시판은 토큰이 있어야 한다`() {
        mockMvc.get("/api/v1/schools/$schoolId/posts").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/posts/${UUID.randomUUID()}").andExpect { status { isUnauthorized() } }
    }

    private fun write(
        userId: UUID,
        schoolId: UUID,
        title: String,
        content: String,
    ) = mockMvc.post("/api/v1/schools/$schoolId/posts") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        this.content = json.writeValueAsString(mapOf("title" to title, "content" to content))
    }

    private fun list(
        userId: UUID,
        schoolId: UUID,
        page: Int = 0,
        size: Int = 20,
    ) = mockMvc.get("/api/v1/schools/$schoolId/posts") {
        with(asUser(userId))
        param("page", page.toString())
        param("size", size.toString())
    }

    private fun read(
        userId: UUID,
        postId: UUID,
    ) = mockMvc.get("/api/v1/posts/$postId") { with(asUser(userId)) }

    private fun edit(
        userId: UUID,
        postId: UUID,
        body: String,
    ) = mockMvc.patch("/api/v1/posts/$postId") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        content = body
    }

    private fun comment(
        userId: UUID,
        postId: UUID,
        content: String,
    ) = mockMvc.post("/api/v1/posts/$postId/comments") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        this.content = json.writeValueAsString(mapOf("content" to content))
    }

    private fun id(result: ResultActionsDsl): UUID =
        UUID.fromString(json.readTree(result.andReturn().response.contentAsString)["id"].asString())
}
