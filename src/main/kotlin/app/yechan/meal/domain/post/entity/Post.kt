package app.yechan.meal.domain.post.entity

import app.yechan.meal.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "post")
class Post(
    @Column(nullable = false, updatable = false)
    val schoolId: UUID,
    @Column(nullable = false, updatable = false)
    val authorId: UUID,
    title: String,
    content: String,
) : BaseEntity() {
    @Column(nullable = false, length = TITLE_MAX)
    var title: String = title
        protected set

    @Column(nullable = false, length = CONTENT_MAX)
    var content: String = content
        protected set

    // Incremented with a bulk update; never written back from a stale entity.
    @Column(nullable = false, updatable = false)
    val viewCount: Int = 0

    fun edit(
        title: String,
        content: String,
    ) {
        this.title = title
        this.content = content
    }

    fun isWrittenBy(userId: UUID): Boolean = authorId == userId

    companion object {
        const val TITLE_MAX = 60
        const val CONTENT_MAX = 2000
    }
}

@Entity
@Table(name = "comment")
class Comment(
    @Column(nullable = false, updatable = false)
    val postId: UUID,
    @Column(nullable = false, updatable = false)
    val authorId: UUID,
    content: String,
) : BaseEntity() {
    @Column(nullable = false, length = CONTENT_MAX)
    var content: String = content
        protected set

    fun edit(content: String) {
        this.content = content
    }

    fun isWrittenBy(userId: UUID): Boolean = authorId == userId

    companion object {
        const val CONTENT_MAX = 500
    }
}
