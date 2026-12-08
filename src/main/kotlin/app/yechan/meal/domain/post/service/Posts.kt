package app.yechan.meal.domain.post.service

import app.yechan.meal.domain.post.dto.AuthorResponse
import app.yechan.meal.domain.post.dto.PostResponse
import app.yechan.meal.domain.post.dto.PostSummaryResponse
import app.yechan.meal.domain.post.entity.Post
import app.yechan.meal.domain.post.exception.PostErrorCode
import app.yechan.meal.domain.post.repository.CommentRepository
import app.yechan.meal.domain.post.repository.PostRepository
import app.yechan.meal.domain.school.service.Schools
import app.yechan.meal.domain.user.service.Users
import app.yechan.meal.global.common.response.PageResponse
import app.yechan.meal.global.error.BusinessException
import app.yechan.meal.global.error.CommonErrorCode
import app.yechan.meal.global.error.FieldViolation
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class Posts(
    private val posts: PostRepository,
    private val comments: CommentRepository,
    private val schools: Schools,
    private val users: Users,
) {
    @Transactional(readOnly = true)
    fun list(
        schoolId: UUID,
        page: Int,
        size: Int,
    ): PageResponse<PostSummaryResponse> {
        schools.get(schoolId)
        val found = posts.findBySchoolId(schoolId, PageRequest.of(page, size, NEWEST))
        val ids = found.content.map { it.id }
        val commentCounts =
            if (ids.isEmpty()) {
                emptyMap()
            } else {
                comments.countByPostIds(ids).associate {
                    it.postId to
                        it.count
                }
            }
        val nicknames = users.nicknames(found.content.map { it.authorId })
        return PageResponse.of(found) { post ->
            PostSummaryResponse(
                id = post.id,
                title = post.title,
                author = AuthorResponse(post.authorId, nicknames.getValue(post.authorId)),
                viewCount = post.viewCount,
                commentCount = commentCounts[post.id] ?: 0,
                createdAt = checkNotNull(post.createdAt),
            )
        }
    }

    @Transactional
    fun write(
        userId: UUID,
        schoolId: UUID,
        title: String,
        content: String,
    ): PostResponse {
        schools.get(schoolId)
        if (users.requireSchoolId(userId) != schoolId) throw BusinessException(PostErrorCode.POST_SCHOOL_MISMATCH)
        val post =
            posts.saveAndFlush(
                Post(
                    schoolId = schoolId,
                    authorId = userId,
                    title = PostText.line("title", title, Post.TITLE_MAX),
                    content = PostText.body("content", content, Post.CONTENT_MAX),
                ),
            )
        return post.toResponse(userId)
    }

    @Transactional
    fun read(
        userId: UUID,
        id: UUID,
    ): PostResponse {
        if (posts.incrementViewCount(id) == 0) throw BusinessException(PostErrorCode.POST_NOT_FOUND)
        return requirePost(id).toResponse(userId)
    }

    @Transactional
    fun edit(
        userId: UUID,
        id: UUID,
        title: String?,
        content: String?,
    ): PostResponse {
        if (title == null && content == null) {
            throw BusinessException(
                CommonErrorCode.INVALID_INPUT,
                violations = listOf(FieldViolation("title", "title or content is required")),
            )
        }
        val post = requireOwn(userId, id)
        post.edit(
            title = title?.let { PostText.line("title", it, Post.TITLE_MAX) } ?: post.title,
            content = content?.let { PostText.body("content", it, Post.CONTENT_MAX) } ?: post.content,
        )
        return posts.saveAndFlush(post).toResponse(userId)
    }

    @Transactional
    fun delete(
        userId: UUID,
        id: UUID,
    ) {
        posts.delete(requireOwn(userId, id))
    }

    fun requirePost(id: UUID): Post =
        posts.findById(id).orElse(null) ?: throw BusinessException(PostErrorCode.POST_NOT_FOUND)

    private fun requireOwn(
        userId: UUID,
        id: UUID,
    ): Post {
        val post = requirePost(id)
        if (!post.isWrittenBy(userId)) throw BusinessException(PostErrorCode.POST_FORBIDDEN)
        return post
    }

    private fun Post.toResponse(userId: UUID) =
        PostResponse(
            id = id,
            schoolId = schoolId,
            title = title,
            content = content,
            author = AuthorResponse(authorId, users.nicknames(listOf(authorId)).getValue(authorId)),
            viewCount = viewCount,
            commentCount = comments.countByPostId(id),
            isMine = isWrittenBy(userId),
            createdAt = checkNotNull(createdAt),
            updatedAt = checkNotNull(updatedAt),
        )

    private companion object {
        val NEWEST: Sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
    }
}
