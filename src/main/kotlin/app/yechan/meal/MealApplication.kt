package app.yechan.meal

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class MealApplication

fun main(args: Array<String>) {
    runApplication<MealApplication>(*args)
}
