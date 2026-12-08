package app.yechan.meal.domain.rating.service

import app.yechan.meal.domain.meal.service.Meals
import app.yechan.meal.domain.rating.dto.MealRatingStatsResponse
import app.yechan.meal.domain.rating.dto.MyRatingResponse
import app.yechan.meal.domain.rating.entity.Rating
import app.yechan.meal.domain.rating.exception.RatingErrorCode
import app.yechan.meal.domain.rating.repository.RatingRepository
import app.yechan.meal.domain.user.service.Users
import app.yechan.meal.global.common.time.todayInSeoul
import app.yechan.meal.global.error.BusinessException
import org.hibernate.id.uuid.UuidVersion7Strategy
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.util.UUID

@Service
class MealRatings(
    private val ratings: RatingRepository,
    private val meals: Meals,
    private val users: Users,
    private val clock: Clock,
) {
    @Transactional
    fun rate(
        userId: UUID,
        mealId: UUID,
        score: Int,
    ): MyRatingResponse {
        require(score in Rating.SCORES) { "Score must be between 1 and 5" }
        val meal = meals.summary(mealId)
        if (meal.schoolId !=
            users.requireSchoolId(userId)
        ) {
            throw BusinessException(RatingErrorCode.RATING_SCHOOL_MISMATCH)
        }
        if (meal.date.isAfter(clock.todayInSeoul())) throw BusinessException(RatingErrorCode.RATING_NOT_SERVED_YET)
        ratings.upsert(UuidVersion7Strategy.INSTANCE.generateUuid(null), userId, mealId, score, clock.instant())
        return MyRatingResponse(mealId, score)
    }

    @Transactional
    fun cancel(
        userId: UUID,
        mealId: UUID,
    ) {
        ratings.deleteByUserIdAndMealId(userId, mealId)
    }

    @Transactional(readOnly = true)
    fun mine(
        userId: UUID,
        mealIds: Collection<UUID>,
    ): List<MyRatingResponse> =
        ratings.findByUserIdAndMealIdIn(userId, mealIds.toSet()).map { MyRatingResponse(it.mealId, it.score) }

    @Transactional(readOnly = true)
    fun stats(mealIds: Collection<UUID>): List<MealRatingStatsResponse> =
        ratings.statsFor(mealIds.toSet()).map { MealRatingStatsResponse(it.mealId, it.average, it.count) }
}
