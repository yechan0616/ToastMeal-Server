package app.yechan.meal.domain.post.repository

import app.yechan.meal.domain.post.entity.Comment
import app.yechan.meal.domain.post.entity.Post
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface PostRepository : JpaRepository<Post, UUID> {
    fun findBySchoolId(
        schoolId: UUID,
        pageable: Pageable,
    ): Page<Post>

    @Modifying
    @Query("update post set view_count = view_count + 1 where id = :id", nativeQuery = true)
    fun incrementViewCount(id: UUID): Int
}

interface CommentRepository : JpaRepository<Comment, UUID> {
    fun findByPostId(
        postId: UUID,
        pageable: Pageable,
    ): Page<Comment>

    fun countByPostId(postId: UUID): Long

    @Query("select c.postId as postId, count(c) as count from Comment c where c.postId in :postIds group by c.postId")
    fun countByPostIds(postIds: Collection<UUID>): List<CommentCount>
}

interface CommentCount {
    val postId: UUID
    val count: Long
}
