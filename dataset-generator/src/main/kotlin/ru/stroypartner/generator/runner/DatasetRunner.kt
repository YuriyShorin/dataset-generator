package ru.stroypartner.generator.runner

import org.springframework.boot.CommandLineRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.service.DatasetLoadService

@Component
@ConditionalOnProperty(prefix = "generator", name = ["enabled"], havingValue = "true")
class DatasetRunner(
    private val service: DatasetLoadService,
    private val properties: GeneratorProperties,
) : CommandLineRunner {
    override fun run(vararg args: String) {
        val summary = service.load(properties)
        println("Датасет ${properties.start}–${properties.end}, срез ${properties.cutoff}, seed=${properties.seed}")
        summary.counts.forEach { (table, count) -> println("$table: $count") }
        summary.metrics.forEach { (name, value) -> println("$name: $value") }
    }
}
