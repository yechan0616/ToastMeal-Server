package app.yechan.meal.domain.meal.client

import app.yechan.meal.domain.meal.dto.Dish
import app.yechan.meal.domain.meal.dto.MealFact
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NeisMealParserTest {
    @Test
    fun `br로 나누고 끝의 알레르기 번호를 분리한다`() {
        val dishes = NeisMealParser.dishes("쌀밥 <br/>오징어초무침 (17)<br/>콘마요커리훈제오리 (1.2.5.6.15)<br/>")

        assertEquals(
            listOf(Dish("쌀밥", emptyList()), Dish("오징어초무침", listOf(17)), Dish("콘마요커리훈제오리", listOf(1, 2, 5, 6, 15))),
            dishes,
        )
    }

    @Test
    fun `끝 점, 괄호 안 공백, 중복 번호, 범위 밖 번호를 정리한다`() {
        assertEquals(listOf(Dish("된장국", listOf(5, 6, 13))), NeisMealParser.dishes("된장국 ( 13.5.6.5.60. )"))
    }

    @Test
    fun `앞뒤 표시 기호만 지우고 가운데 구분자는 둔다`() {
        val dishes =
            NeisMealParser.dishes(
                "-친환경귀리잡곡밥<br/>발아현미밥@<br/>*파스타샐러드 (2)<br/>계란후라이*도시락김 (1)<br/>양상추샐러드/키위소스. (1.2)",
            )

        assertEquals(
            listOf("친환경귀리잡곡밥", "발아현미밥", "파스타샐러드", "계란후라이*도시락김", "양상추샐러드/키위소스"),
            dishes.map { it.name },
        )
    }

    @Test
    fun `이름 안의 숫자 괄호는 알레르기로 보지 않는다`() {
        val dishes = NeisMealParser.dishes("조각사과(1/4)<br/>양념치킨+데리야끼치킨(5,6선택) (5.6.12)<br/>곱창돌김(4g)")

        assertEquals(
            listOf(
                Dish("조각사과(1/4)", emptyList()),
                Dish("양념치킨+데리야끼치킨(5,6선택)", listOf(5, 6, 12)),
                Dish("곱창돌김(4g)", emptyList()),
            ),
            dishes,
        )
    }

    @Test
    fun `br이 아닌 태그와 빈 줄은 지운다`() {
        assertEquals(listOf(Dish("우유", listOf(2))), NeisMealParser.dishes("<b>우유</b> (2)<BR>  <br />*"))
        assertEquals(emptyList(), NeisMealParser.dishes(null))
    }

    @Test
    fun `열량은 숫자만 소수 첫째 자리로 읽는다`() {
        assertEquals(BigDecimal("601.5"), NeisMealParser.calories("601.5 Kcal"))
        assertEquals(BigDecimal("1408.5"), NeisMealParser.calories("1408.5 Kcal"))
        assertEquals(BigDecimal("700.0"), NeisMealParser.calories("700 Kcal"))
        assertNull(NeisMealParser.calories("Kcal"))
        assertNull(NeisMealParser.calories(null))
    }

    @Test
    fun `영양·원산지 정보는 이름과 값으로 나눈다`() {
        val facts = NeisMealParser.facts("탄수화물(g) : 92.9<br/>쇠고기(종류) : 국내산(한우)<br/>잘못된 줄<br/>빈값 : ")

        assertEquals(listOf(MealFact("탄수화물(g)", "92.9"), MealFact("쇠고기(종류)", "국내산(한우)")), facts)
    }
}
