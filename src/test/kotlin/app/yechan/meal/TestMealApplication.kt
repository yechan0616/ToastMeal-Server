package app.yechan.meal

import org.springframework.boot.fromApplication
import org.springframework.boot.with

fun main(args: Array<String>) {
    fromApplication<MealApplication>().with(TestcontainersConfiguration::class).run(*args)
}
