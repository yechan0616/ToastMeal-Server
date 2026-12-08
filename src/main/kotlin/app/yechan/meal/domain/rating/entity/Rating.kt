package app.yechan.meal.domain.rating.entity

import app.yechan.meal.global.common.entity.BaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "rating")
class Rating(
    @Column(nullable = false, updatable = false)
    val userId: UUID,
    @Column(nullable = false, updatable = false)
    val mealId: UUID,
    score: Int,
) : BaseEntity() {
    @Column(nullable = false)
    var score: Int = score
        protected set

    init {
        require(score in SCORES) { "Score must be between 1 and 5" }
    }

    companion object {
        val SCORES = 1..5
    }
}
