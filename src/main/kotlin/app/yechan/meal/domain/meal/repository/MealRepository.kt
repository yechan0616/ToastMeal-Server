package app.yechan.meal.domain.meal.repository

import app.yechan.meal.domain.meal.client.NeisMeal
import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.dto.MealResponse
import app.yechan.meal.domain.meal.dto.MealSummary
import app.yechan.meal.domain.meal.entity.MealType
import org.hibernate.id.uuid.UuidVersion7Strategy
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// JdbcTemplate instead of JPA: rows are only upserted from NEIS and read back with jsonb columns.
@Repository
class MealRepository(
    private val jdbc: JdbcTemplate,
    private val json: JsonMapper,
) {
    fun upsert(
        schoolId: UUID,
        meals: Collection<NeisMeal>,
        at: Instant,
    ) {
        if (meals.isEmpty()) return
        val timestamp = Timestamp.from(at)
        jdbc.batchUpdate(UPSERT_MEAL, meals, meals.size) { statement, meal ->
            statement.setObject(1, newId())
            statement.setObject(2, schoolId)
            statement.setObject(3, meal.date)
            statement.setString(4, meal.type.name)
            statement.setString(5, json.writeValueAsString(meal.dishes))
            statement.setString(6, meal.rawMenu)
            statement.setBigDecimal(7, meal.calories)
            statement.setString(8, json.writeValueAsString(meal.nutrition))
            statement.setString(9, json.writeValueAsString(meal.origin))
            statement.setTimestamp(10, timestamp)
            statement.setTimestamp(11, timestamp)
        }
    }

    fun markFetched(
        schoolId: UUID,
        weekStarts: Collection<LocalDate>,
        at: Instant,
    ) {
        if (weekStarts.isEmpty()) return
        val timestamp = Timestamp.from(at)
        jdbc.batchUpdate(UPSERT_FETCH, weekStarts, weekStarts.size) { statement, weekStart ->
            statement.setObject(1, newId())
            statement.setObject(2, schoolId)
            statement.setObject(3, weekStart)
            statement.setTimestamp(4, timestamp)
            statement.setTimestamp(5, timestamp)
            statement.setTimestamp(6, timestamp)
        }
    }

    fun fetchedAt(
        schoolId: UUID,
        fromWeek: LocalDate,
        toWeek: LocalDate,
    ): Map<LocalDate, Instant> =
        jdbc
            .query(
                "select week_start, fetched_at from meal_fetch where school_id = ? and week_start between ? and ?",
                { rs, _ ->
                    rs.getObject("week_start", LocalDate::class.java) to
                        rs.getTimestamp("fetched_at").toInstant()
                },
                schoolId,
                fromWeek,
                toWeek,
            ).toMap()

    fun findBetween(
        schoolId: UUID,
        from: LocalDate,
        to: LocalDate,
    ): List<MealResponse> =
        jdbc.query(
            """
            select id, served_on, type, dishes, calories, nutrition, origin from meal
            where school_id = ? and served_on between ? and ?
            """.trimIndent(),
            { rs, _ ->
                MealResponse(
                    id = rs.getObject("id", UUID::class.java),
                    date = rs.getObject("served_on", LocalDate::class.java),
                    type = MealType.valueOf(rs.getString("type")),
                    dishes = json.readValue(rs.getString("dishes")),
                    calories = rs.getBigDecimal("calories"),
                    nutrition = json.readValue(rs.getString("nutrition")),
                    origin = json.readValue(rs.getString("origin")),
                )
            },
            schoolId,
            from,
            to,
        )

    fun findSummary(id: UUID): MealSummary? =
        jdbc
            .query(
                "select id, school_id, served_on from meal where id = ?",
                { rs, _ ->
                    MealSummary(
                        id = rs.getObject("id", UUID::class.java),
                        schoolId = rs.getObject("school_id", UUID::class.java),
                        date = rs.getObject("served_on", LocalDate::class.java),
                    )
                },
                id,
            ).firstOrNull()

    fun findDishes(id: UUID): List<Dish>? =
        jdbc
            .query(
                "select dishes from meal where id = ?",
                { rs, _ -> json.readValue<List<Dish>>(rs.getString("dishes")) },
                id,
            ).firstOrNull()

    private fun newId(): UUID = UuidVersion7Strategy.INSTANCE.generateUuid(null)

    private companion object {
        val UPSERT_MEAL =
            """
            insert into meal (id, school_id, served_on, type, dishes, raw_menu, calories, nutrition, origin, created_at, updated_at)
            values (?, ?, ?, ?, ?::jsonb, ?, ?, ?::jsonb, ?::jsonb, ?, ?)
            on conflict (school_id, served_on, type) do update set
                dishes = excluded.dishes,
                raw_menu = excluded.raw_menu,
                calories = excluded.calories,
                nutrition = excluded.nutrition,
                origin = excluded.origin,
                updated_at = excluded.updated_at
            """.trimIndent()

        val UPSERT_FETCH =
            """
            insert into meal_fetch (id, school_id, week_start, fetched_at, created_at, updated_at)
            values (?, ?, ?, ?, ?, ?)
            on conflict (school_id, week_start) do update set
                fetched_at = excluded.fetched_at,
                updated_at = excluded.updated_at
            """.trimIndent()
    }
}
