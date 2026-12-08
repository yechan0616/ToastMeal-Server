package app.yechan.meal.global.neis

import org.slf4j.LoggerFactory
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import tools.jackson.core.JacksonException
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper

class NeisRestClient(
    private val restClient: RestClient,
    private val apiKey: String,
    jsonMapper: JsonMapper,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // NEIS rows carry dozens of fields; row DTOs declare only the ones they use.
    private val rowMapper = jsonMapper.rebuild().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build()

    fun <T : Any> fetch(
        service: String,
        query: Map<String, String>,
        rowType: Class<T>,
        page: Int = 1,
        size: Int = MAX_PAGE_SIZE,
    ): NeisPage<T> {
        require(service.matches(SERVICE_NAME)) { "Invalid NEIS service name: $service" }
        require(page >= 1) { "page must be at least 1" }
        require(size in 1..MAX_PAGE_SIZE) { "size must be between 1 and $MAX_PAGE_SIZE" }

        val root = request(service, query, page, size)
        root.get(RESULT)?.let { result ->
            val code = result.path(CODE).asString()
            if (code == NO_DATA) return NeisPage(0, emptyList())
            throw unavailable(service, code)
        }

        val sections = root.get(service)?.takeIf { it.isArray } ?: throw unavailable(service, "missing $service")
        val head = sections.firstNotNullOfOrNull { it.get("head") } ?: throw unavailable(service, "missing head")
        val code = head.firstNotNullOfOrNull { it.get(RESULT) }?.path(CODE)?.asString()
        if (code != SUCCESS) throw unavailable(service, code ?: "missing result code")
        val totalCount = head.firstNotNullOfOrNull { it.get("list_total_count") }?.asInt() ?: 0
        val rows = sections.firstNotNullOfOrNull { it.get("row") }?.toList().orEmpty()

        return try {
            NeisPage(totalCount, rows.map { rowMapper.treeToValue(it, rowType) })
        } catch (e: JacksonException) {
            throw unavailable(service, "unreadable row: ${e.javaClass.simpleName}")
        }
    }

    private fun request(
        service: String,
        query: Map<String, String>,
        page: Int,
        size: Int,
    ): JsonNode =
        try {
            restClient
                .get()
                .uri { builder ->
                    builder.path("/$service")
                    builder.queryParam("Type", "json").queryParam("pIndex", page).queryParam("pSize", size)
                    if (apiKey.isNotBlank()) builder.queryParam("KEY", apiKey)
                    query.forEach { (name, value) -> builder.queryParam(name, value) }
                    builder.build()
                }.retrieve()
                .body(JsonNode::class.java)
                ?: throw unavailable(service, "empty body")
        } catch (e: RestClientException) {
            // RestClient messages contain the request URL, which carries the API key.
            throw unavailable(service, e.javaClass.simpleName)
        }

    private fun unavailable(
        service: String,
        reason: String,
    ): NeisUnavailableException {
        log.warn("NEIS {} failed: {}", service, reason)
        return NeisUnavailableException(service, reason)
    }

    companion object {
        const val MAX_PAGE_SIZE = 1000
        private const val RESULT = "RESULT"
        private const val CODE = "CODE"
        private const val SUCCESS = "INFO-000"
        private const val NO_DATA = "INFO-200"
        private val SERVICE_NAME = Regex("^[A-Za-z]+$")
    }
}

data class NeisPage<T : Any>(
    val totalCount: Int,
    val rows: List<T>,
)

class NeisUnavailableException(
    val service: String,
    val reason: String,
) : RuntimeException("NEIS $service is unavailable: $reason")
