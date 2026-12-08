package app.yechan.meal.domain.post.dto

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant
import java.util.UUID

data class WritePostRequest(
    @field:NotNull @field:Size(max = 100) val title: String?,
    @field:NotNull @field:Size(max = 4000) val content: String?,
)

data class EditPostRequest(
    @field:Size(max = 100) val title: String? = null,
    @field:Size(max = 4000) val content: String? = null,
)

data class WriteCommentRequest(
    @field:NotNull @field:Size(max = 1000) val content: String?,
)

data class AuthorResponse(
    val id: UUID,
    val nickname: String,
)

data class PostSummaryResponse(
    val id: UUID,
    val title: String,
    val author: AuthorResponse,
    val viewCount: Int,
    val commentCount: Long,
    val createdAt: Instant,
)

data class PostResponse(
    val id: UUID,
    val schoolId: UUID,
    val title: String,
    val content: String,
    val author: AuthorResponse,
    val viewCount: Int,
    val commentCount: Long,
    val isMine: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)

data class CommentResponse(
    val id: UUID,
    val postId: UUID,
    val content: String,
    val author: AuthorResponse,
    val isMine: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
)
