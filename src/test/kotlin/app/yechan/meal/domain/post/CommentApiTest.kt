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

class CommentApiTest : IntegrationTest() {
    private lateinit var schoolId: UUID
    private lateinit var alice: UUID
    private lateinit var bob: UUID
    private lateinit var postId: UUID

    @BeforeEach
    fun setUp() {
        schoolId = createSchool("나주고등학교")
        alice = createUser(schoolId, nickname = "앨리스")
        bob = createUser(schoolId, nickname = "밥")
        val body =
            mockMvc
                .post("/api/v1/schools/$schoolId/posts") {
                    with(asUser(alice))
                    contentType = MediaType.APPLICATION_JSON
                    content = """{"title":"글","content":"내용"}"""
                }.andReturn()
                .response.contentAsString
        postId = UUID.fromString(json.readTree(body)["id"].asString())
    }

    @Test
    fun `같은 학교 사용자는 댓글을 달고 목록은 오래된 순이다`() {
        comment(bob, "첫 댓글").andExpect {
            status { isCreated() }
            header { exists(HttpHeaders.LOCATION) }
            jsonPath("$.author.nickname") { value("밥") }
            jsonPath("$.isMine") { value(true) }
        }
        clock.advance(Duration.ofMinutes(1))
        comment(alice, "  두 번째\n댓글  ")

        list(bob).andExpect {
            status { isOk() }
            jsonPath("$.items[*].content") { value(contains("첫 댓글", "두 번째\n댓글")) }
            jsonPath("$.items[*].isMine") { value(contains(true, false)) }
            jsonPath("$.totalItems") { value(2) }
        }
        mockMvc.get("/api/v1/posts/$postId") { with(asUser(alice)) }.andExpect {
            jsonPath("$.commentCount") { value(2) }
        }
    }

    @Test
    fun `다른 학교 사용자는 읽을 수 있지만 댓글은 POST_SCHOOL_MISMATCH`() {
        val carol = createUser(createSchool("광주고등학교"))
        comment(bob, "댓글")

        list(carol).andExpect { jsonPath("$.items[0].content") { value("댓글") } }
        comment(carol, "남의 학교").andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("POST_SCHOOL_MISMATCH") }
        }
    }

    @Test
    fun `댓글이 공백뿐이거나 500자를 넘으면 INVALID_INPUT`() {
        listOf(" \n ", "가".repeat(501)).forEach { content ->
            comment(bob, content).andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("INVALID_INPUT") }
            }
        }
        comment(bob, "가".repeat(500)).andExpect { status { isCreated() } }
    }

    @Test
    fun `없는 글에는 POST_NOT_FOUND`() {
        val missing = UUID.randomUUID()
        mockMvc
            .post("/api/v1/posts/$missing/comments") {
                with(asUser(bob))
                contentType = MediaType.APPLICATION_JSON
                content = """{"content":"댓글"}"""
            }.andExpect { jsonPath("$.code") { value("POST_NOT_FOUND") } }
        mockMvc.get("/api/v1/posts/$missing/comments") { with(asUser(bob)) }.andExpect {
            jsonPath("$.code") { value("POST_NOT_FOUND") }
        }
    }

    @Test
    fun `작성자만 댓글을 고치고 지울 수 있다`() {
        val commentId = id(comment(bob, "댓글"))

        edit(alice, commentId, "남의 댓글").andExpect {
            status { isForbidden() }
            jsonPath("$.code") { value("COMMENT_FORBIDDEN") }
        }
        mockMvc.delete("/api/v1/comments/$commentId") { with(asUser(alice)) }.andExpect {
            jsonPath("$.code") { value("COMMENT_FORBIDDEN") }
        }

        edit(bob, commentId, "고친 댓글").andExpect {
            status { isOk() }
            jsonPath("$.content") { value("고친 댓글") }
        }
        mockMvc.delete("/api/v1/comments/$commentId") { with(asUser(bob)) }.andExpect { status { isNoContent() } }
        list(bob).andExpect { jsonPath("$.totalItems") { value(0) } }
    }

    @Test
    fun `없는 댓글은 COMMENT_NOT_FOUND`() {
        edit(bob, UUID.randomUUID(), "댓글").andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value("COMMENT_NOT_FOUND") }
        }
    }

    private fun comment(
        userId: UUID,
        content: String,
    ) = mockMvc.post("/api/v1/posts/$postId/comments") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        this.content = json.writeValueAsString(mapOf("content" to content))
    }

    private fun edit(
        userId: UUID,
        commentId: UUID,
        content: String,
    ) = mockMvc.patch("/api/v1/comments/$commentId") {
        with(asUser(userId))
        contentType = MediaType.APPLICATION_JSON
        this.content = json.writeValueAsString(mapOf("content" to content))
    }

    private fun list(userId: UUID) = mockMvc.get("/api/v1/posts/$postId/comments") { with(asUser(userId)) }

    private fun id(result: ResultActionsDsl): UUID =
        UUID.fromString(json.readTree(result.andReturn().response.contentAsString)["id"].asString())
}
