package app.yechan.meal.domain.rating.repository

import app.yechan.meal.domain.rating.entity.Rating
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

interface RatingRepository : JpaRepository<Rating, UUID> {
    @Modifying
    @Query(
        """
        insert into rating (id, user_id, meal_id, score, created_at, updated_at)
        values (:id, :userId, :mealId, :score, :at, :at)
        on conflict (user_id, meal_id) do update set score = excluded.score, updated_at = excluded.updated_at
        """,
        nativeQuery = true,
    )
    fun upsert(
        id: UUID,
        userId: UUID,
        mealId: UUID,
        score: Int,
        at: Instant,
    ): Int

    @Modifying
    @Query("delete from Rating r where r.userId = :userId and r.mealId = :mealId")
    fun deleteByUserIdAndMealId(
        userId: UUID,
        mealId: UUID,
    ): Int

    fun findByUserIdAndMealIdIn(
        userId: UUID,
        mealIds: Collection<UUID>,
    ): List<Rating>

    @Query(
        """
        select meal_id as mealId, round(avg(score), 1) as average, count(*) as count
        from rating where meal_id in (:mealIds) group by meal_id
        """,
        nativeQuery = true,
    )
    fun statsFor(mealIds: Collection<UUID>): List<MealRatingStats>
}

interface MealRatingStats {
    val mealId: UUID
    val average: BigDecimal
    val count: Long
}
