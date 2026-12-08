package app.yechan.meal.support

import app.yechan.meal.domain.school.client.NeisSchool
import app.yechan.meal.domain.school.client.NeisSchoolClient
import app.yechan.meal.domain.school.client.NeisSchoolPage
import app.yechan.meal.global.neis.NeisUnavailableException
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration(proxyBeanMethods = false)
class FakeNeisConfiguration {
    @Bean
    @Primary
    fun fakeNeisSchoolClient() = FakeNeisSchoolClient()
}

class FakeNeisSchoolClient : NeisSchoolClient {
    val pages = mutableListOf<List<NeisSchool>>()
    val requestedPages = mutableListOf<Int>()
    var failAtPage: Int? = null

    fun reset() {
        pages.clear()
        requestedPages.clear()
        failAtPage = null
    }

    override fun fetch(
        page: Int,
        size: Int,
    ): NeisSchoolPage {
        requestedPages += page
        if (page == failAtPage) throw NeisUnavailableException("schoolInfo", "test failure")
        return NeisSchoolPage(pages.sumOf { it.size }, pages.getOrNull(page - 1).orEmpty())
    }
}

fun neisSchool(
    neisCode: String,
    name: String,
    kindName: String? = "고등학교",
    officeCode: String = "Q10",
    region: String? = "전남광주통합특별시(전남)",
    address: String? = "나주시 어딘가",
) = NeisSchool(neisCode, officeCode, name, kindName, region, address)
