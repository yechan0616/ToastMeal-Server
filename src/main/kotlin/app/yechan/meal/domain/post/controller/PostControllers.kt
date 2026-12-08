package app.yechan.meal.domain.post.controller

import app.yechan.meal.domain.post.dto.CommentResponse
import app.yechan.meal.domain.post.dto.EditPostRequest
import app.yechan.meal.domain.post.dto.PostResponse
import app.yechan.meal.domain.post.dto.PostSummaryResponse
import app.yechan.meal.domain.post.dto.WriteCommentRequest
import app.yechan.meal.domain.post.dto.WritePostRequest
import app.yechan.meal.domain.post.service.Comments
import app.yechan.meal.domain.post.service.Posts
import app.yechan.meal.global.common.response.PageResponse
import app.yechan.meal.global.security.AuthenticatedUser
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.net.URI
import java.util.UUID

@RestController
class PostController(
    private val posts: Posts,
) {
    @GetMapping("/api/v1/schools/{schoolId}/posts")
    fun list(
        @PathVariable schoolId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) size: Int,
    ): PageResponse<PostSummaryResponse> = posts.list(schoolId, page, size)

    @PostMapping("/api/v1/schools/{schoolId}/posts")
    fun write(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable schoolId: UUID,
        @Valid @RequestBody request: WritePostRequest,
    ): ResponseEntity<PostResponse> {
        val post = posts.write(user.id, schoolId, checkNotNull(request.title), checkNotNull(request.content))
        return ResponseEntity.created(URI.create("/api/v1/posts/${post.id}")).body(post)
    }

    @GetMapping("/api/v1/posts/{id}")
    fun read(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): PostResponse = posts.read(user.id, id)

    @PatchMapping("/api/v1/posts/{id}")
    fun edit(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: EditPostRequest,
    ): PostResponse = posts.edit(user.id, id, request.title, request.content)

    @DeleteMapping("/api/v1/posts/{id}")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        posts.delete(user.id, id)
        return ResponseEntity.noContent().build()
    }
}

@RestController
class CommentController(
    private val comments: Comments,
) {
    @GetMapping("/api/v1/posts/{postId}/comments")
    fun list(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable postId: UUID,
        @RequestParam(defaultValue = "0") @Min(0) page: Int,
        @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) size: Int,
    ): PageResponse<CommentResponse> = comments.list(user.id, postId, page, size)

    @PostMapping("/api/v1/posts/{postId}/comments")
    fun write(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable postId: UUID,
        @Valid @RequestBody request: WriteCommentRequest,
    ): ResponseEntity<CommentResponse> {
        val comment = comments.write(user.id, postId, checkNotNull(request.content))
        return ResponseEntity.created(URI.create("/api/v1/comments/${comment.id}")).body(comment)
    }

    @PatchMapping("/api/v1/comments/{id}")
    fun edit(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
        @Valid @RequestBody request: WriteCommentRequest,
    ): CommentResponse = comments.edit(user.id, id, checkNotNull(request.content))

    @DeleteMapping("/api/v1/comments/{id}")
    fun delete(
        @AuthenticationPrincipal user: AuthenticatedUser,
        @PathVariable id: UUID,
    ): ResponseEntity<Unit> {
        comments.delete(user.id, id)
        return ResponseEntity.noContent().build()
    }
}

private const val MAX_PAGE_SIZE = 50L
