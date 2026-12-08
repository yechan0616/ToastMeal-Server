package app.yechan.meal.domain.school.repository

import app.yechan.meal.domain.school.dto.SchoolUpsert
import app.yechan.meal.domain.school.entity.School
import app.yechan.meal.domain.school.entity.SchoolKind
import org.hibernate.id.uuid.UuidVersion7Strategy
import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

interface SchoolRepository : JpaRepository<School, UUID> {
    @Query(
        """
        select s from School s
        where s.name ilike :pattern escape '\'
          and (:kind is null or s.kind = :kind)
        order by length(s.name), s.name
        """,
    )
    fun search(
        pattern: String,
        kind: SchoolKind?,
        limit: Limit,
    ): List<School>

    @Query("select max(s.syncedAt) from School s")
    fun lastSyncedAt(): Instant?
}

@Repository
class SchoolBatchRepository(
    private val jdbc: JdbcTemplate,
) {
    fun upsert(
        schools: List<SchoolUpsert>,
        syncedAt: Instant,
    ) {
        if (schools.isEmpty()) return
        val at = Timestamp.from(syncedAt)
        jdbc.batchUpdate(UPSERT, schools, schools.size) { statement, school ->
            statement.setObject(1, UuidVersion7Strategy.INSTANCE.generateUuid(null))
            statement.setString(2, school.neisCode)
            statement.setString(3, school.officeCode)
            statement.setString(4, school.name)
            statement.setString(5, school.kind.name)
            statement.setString(6, school.region)
            statement.setString(7, school.address)
            statement.setTimestamp(8, at)
        }
    }

    private companion object {
        val UPSERT =
            """
            insert into school (id, neis_code, office_code, name, kind, region, address, synced_at, created_at, updated_at)
            values (?, ?, ?, ?, ?, ?, ?, ?, now(), now())
            on conflict (neis_code) do update set
                office_code = excluded.office_code,
                name = excluded.name,
                kind = excluded.kind,
                region = excluded.region,
                address = excluded.address,
                synced_at = excluded.synced_at,
                updated_at = now()
            """.trimIndent()
    }
}
