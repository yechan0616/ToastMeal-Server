package app.yechan.meal.domain.school.service

import app.yechan.meal.domain.school.client.NeisSchool
import app.yechan.meal.domain.school.client.NeisSchoolClient
import app.yechan.meal.domain.school.config.SchoolProperties
import app.yechan.meal.domain.school.dto.SchoolUpsert
import app.yechan.meal.domain.school.entity.SchoolKind
import app.yechan.meal.global.neis.NeisUnavailableException
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean

@Component
class SchoolSync(
    private val neis: NeisSchoolClient,
    private val schools: Schools,
    private val properties: SchoolProperties,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val running = AtomicBoolean(false)

    @EventListener(ApplicationReadyEvent::class)
    fun syncIfStale() {
        if (!properties.syncOnStartup || !isStale()) return
        Thread.ofVirtual().name("school-sync").start { sync() }
    }

    // Also catches a missed monthly run, and the single seeded school of a fresh local database.
    fun isStale(): Boolean {
        val last = schools.lastSyncedAt() ?: return true
        return Duration.between(last, clock.instant()) > STALE_AFTER
    }

    @Scheduled(cron = "0 0 4 1 * *", zone = "Asia/Seoul")
    fun monthly() {
        sync()
    }

    fun sync(): SchoolSyncResult? {
        if (!running.compareAndSet(false, true)) return null
        try {
            return run()
        } finally {
            running.set(false)
        }
    }

    private fun run(): SchoolSyncResult {
        val startedAt = clock.instant()
        log.info("School sync started")
        val seen = HashSet<String>()
        var fetched = 0
        var saved = 0
        var page = 1
        var isComplete = false
        try {
            while (true) {
                val result = neis.fetch(page)
                if (result.schools.isEmpty()) {
                    isComplete = true
                    break
                }
                fetched += result.schools.size
                val upserts = result.schools.mapNotNull { it.toUpsert() }.filter { seen.add(it.neisCode) }
                schools.upsert(upserts, startedAt)
                saved += upserts.size
                if (fetched >= result.totalCount) {
                    isComplete = true
                    break
                }
                page++
            }
        } catch (e: NeisUnavailableException) {
            log.warn("School sync stopped at page {}: {}", page, e.reason)
        }
        val result = SchoolSyncResult(fetched, saved, fetched - seen.size, isComplete)
        log.info(
            "School sync finished: fetched={}, saved={}, skipped={}, complete={}, took={}ms",
            result.fetched,
            result.saved,
            result.skipped,
            result.isComplete,
            Duration.between(startedAt, clock.instant()).toMillis(),
        )
        return result
    }

    private fun NeisSchool.toUpsert(): SchoolUpsert? {
        if (neisCode.isEmpty() || officeCode.isEmpty() || name.isEmpty()) return null
        return SchoolUpsert(
            neisCode = neisCode.take(10),
            officeCode = officeCode.take(10),
            name = name.take(100),
            kind = SchoolKind.fromNeis(kindName),
            region = region.orEmpty().take(30),
            address = address?.take(300),
        )
    }
}

private val STALE_AFTER: Duration = Duration.ofDays(31)

data class SchoolSyncResult(
    val fetched: Int,
    val saved: Int,
    val skipped: Int,
    val isComplete: Boolean,
)
