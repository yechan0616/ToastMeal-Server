package app.yechan.meal.support

import app.yechan.meal.TestcontainersConfiguration
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(
    TestcontainersConfiguration::class,
    FakeNeisConfiguration::class,
    FakeGeminiConfiguration::class,
    FakeEmailCodeSenderConfiguration::class,
    MutableClockConfiguration::class,
)
abstract class IntegrationTest {
    @Autowired
    protected lateinit var mockMvc: MockMvc

    @Autowired
    protected lateinit var json: JsonMapper

    @Autowired
    protected lateinit var jdbc: JdbcTemplate

    @Autowired
    protected lateinit var fakeNeisSchools: FakeNeisSchoolClient

    @Autowired
    protected lateinit var fakeNeisMeals: FakeNeisMealClient

    @Autowired
    protected lateinit var clock: MutableClock

    @Autowired
    protected lateinit var fakeGemini: FakeGeminiImageClient

    @Autowired
    protected lateinit var fakeMail: FakeEmailCodeSender

    @BeforeEach
    fun cleanDatabase() {
        val tables =
            jdbc.queryForList(
                """
                select quote_ident(tablename) from pg_tables
                where schemaname = current_schema() and tablename <> 'flyway_schema_history'
                """.trimIndent(),
                String::class.java,
            )
        if (tables.isNotEmpty()) jdbc.execute("truncate table ${tables.joinToString()} cascade")
        fakeNeisSchools.reset()
        fakeNeisMeals.reset()
        fakeGemini.reset()
        fakeMail.reset()
        clock.set(DEFAULT_NOW)
    }

    protected fun createUser(
        schoolId: UUID? = null,
        nickname: String = "급식러",
        email: String = "user-${UUID.randomUUID()}@example.com",
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into app_user (id, email, password_hash, nickname, school_id, failed_sign_ins, created_at, updated_at)
            values (?, ?, '{noop}unused', ?, ?, 0, now(), now())
            """.trimIndent(),
            id,
            email,
            nickname,
            schoolId,
        )
        return id
    }

    protected fun createMeal(
        schoolId: UUID,
        date: LocalDate,
        type: String = "LUNCH",
        dishes: String = """[{"name":"쌀밥","allergens":[]}]""",
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into meal (id, school_id, served_on, type, dishes, raw_menu, nutrition, origin, created_at, updated_at)
            values (?, ?, ?, ?, ?::jsonb, '', '[]', '[]', now(), now())
            """.trimIndent(),
            id,
            schoolId,
            date,
            type,
            dishes,
        )
        return id
    }

    protected fun createSchool(
        name: String,
        kind: String = "HIGH",
        neisCode: String = UUID.randomUUID().toString().take(7),
    ): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            """
            insert into school (id, neis_code, office_code, name, kind, region, address, synced_at, created_at, updated_at)
            values (?, ?, 'Q10', ?, ?, '전남광주통합특별시(전남)', '나주시', now(), now(), now())
            """.trimIndent(),
            id,
            neisCode,
            name,
            kind,
        )
        return id
    }

    companion object {
        val DEFAULT_NOW: Instant = Instant.parse("2026-12-02T01:00:00Z")
    }
}
