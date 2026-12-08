package app.yechan.meal.domain.post.service

import app.yechan.meal.domain.post.dto.AuthorResponse
import app.yechan.meal.domain.post.dto.CommentResponse
import app.yechan.meal.domain.post.entity.Comment
import app.yechan.meal.domain.post.exception.PostErrorCode
import app.yechan.meal.domain.post.repository.CommentRepository
import app.yechan.meal.domain.user.service.Users
import app.yechan.meal.global.common.response.PageResponse
import app.yechan.meal.global.error.BusinessException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class Comments(
    private val comments: CommentRepository,
    private val posts: Posts,
    private val users: Users,
) {
    @Transactional(readOnly = true)
    fun list(
        userId: UUID,
        postId: UUID,
        page: Int,
        size: Int,
    ): PageResponse<CommentResponse> {
        posts.requirePost(postId)
        val found = comments.findByPostId(postId, PageRequest.of(page, size, OLDEST))
        val nicknames = users.nicknames(found.content.map { it.authorId })
        return PageResponse.of(found) { it.toResponse(userId, nicknames) }
    }

    @Transactional
    fun write(
        userId: UUID,
        postId: UUID,
        content: String,
    ): CommentResponse {
        val post = posts.requirePost(postId)
        if (users.requireSchoolId(userId) != post.schoolId) throw BusinessException(PostErrorCode.POST_SCHOOL_MISMATCH)
        val comment =
            comments.saveAndFlush(
                Comment(postId, userId, PostText.body("content", content, Comment.CONTENT_MAX)),
            )
        return comment.toResponse(userId)
    }

    @Transactional
    fun edit(
        userId: UUID,
        id: UUID,
        content: String,
    ): CommentResponse {
        val comment = requireOwn(userId, id)
        comment.edit(PostText.body("content", content, Comment.CONTENT_MAX))
        return comments.saveAndFlush(comment).toResponse(userId)
    }

    @Transactional
    fun delete(
        userId: UUID,
        id: UUID,
    ) {
        comments.delete(requireOwn(userId, id))
    }

    private fun requireOwn(
        userId: UUID,
        id: UUID,
    ): Comment {
        val comment = comments.findById(id).orElse(null) ?: throw BusinessException(PostErrorCode.COMMENT_NOT_FOUND)
        if (!comment.isWrittenBy(userId)) throw BusinessException(PostErrorCode.COMMENT_FORBIDDEN)
        return comment
    }

    private fun Comment.toResponse(
        userId: UUID,
        nicknames: Map<UUID, String> = users.nicknames(listOf(authorId)),
    ) = CommentResponse(
        id = id,
        postId = postId,
        content = content,
        author = AuthorResponse(authorId, nicknames.getValue(authorId)),
        isMine = isWrittenBy(userId),
        createdAt = checkNotNull(createdAt),
        updatedAt = checkNotNull(updatedAt),
    )

    private companion object {
        val OLDEST: Sort = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
    }
}
