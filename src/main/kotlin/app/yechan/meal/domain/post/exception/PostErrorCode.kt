package app.yechan.meal.domain.post.exception

import app.yechan.meal.global.error.ErrorCode
import org.springframework.http.HttpStatus

enum class PostErrorCode(
    override val status: HttpStatus,
    override val message: String,
) : ErrorCode {
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "Post was not found."),
    POST_FORBIDDEN(HttpStatus.FORBIDDEN, "Only the author can change this post."),
    POST_SCHOOL_MISMATCH(HttpStatus.FORBIDDEN, "Only members of this school can write here."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "Comment was not found."),
    COMMENT_FORBIDDEN(HttpStatus.FORBIDDEN, "Only the author can change this comment."),
    ;

    override val code: String get() = name
}
