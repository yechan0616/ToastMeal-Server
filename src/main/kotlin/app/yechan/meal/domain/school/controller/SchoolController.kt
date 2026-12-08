package app.yechan.meal.domain.school.controller

import app.yechan.meal.domain.school.dto.SchoolResponse
import app.yechan.meal.domain.school.service.Schools
import jakarta.validation.constraints.Size
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/public/schools")
class SchoolController(
    private val schools: Schools,
) {
    @GetMapping
    fun search(
        @RequestParam @Size(max = 100) query: String,
        @RequestParam(required = false) @Size(max = 20) kind: String?,
    ): List<SchoolResponse> = schools.search(query, kind)

    @GetMapping("/{id}")
    fun get(
        @PathVariable id: UUID,
    ): SchoolResponse = schools.get(id)
}
