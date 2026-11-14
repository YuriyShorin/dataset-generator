package ru.stroypartner.generator

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class GeneratorApplication

fun main(args: Array<String>) {
    runApplication<GeneratorApplication>(*args).close()
}
