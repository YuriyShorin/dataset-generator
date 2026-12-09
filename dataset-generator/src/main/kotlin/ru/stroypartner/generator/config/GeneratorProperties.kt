package ru.stroypartner.generator.config

import org.springframework.boot.context.properties.ConfigurationProperties
import ru.stroypartner.generator.catalog.ProductCatalog
import ru.stroypartner.generator.constants.ScenarioTypes
import java.time.LocalDate

@ConfigurationProperties("generator")
data class GeneratorProperties(
    val enabled: Boolean = false,
    val clients: Int = 600,
    val managers: Int = 18,
    val regions: Int = 6,
    val products: Int = 40,
    val seed: Int = 42,
    val start: LocalDate = LocalDate.of(2024, 1, 1),
    val end: LocalDate = LocalDate.of(2025, 12, 31),
    val cutoff: LocalDate = LocalDate.of(2025, 12, 31),
    val implementationStart: LocalDate = LocalDate.of(2025, 1, 13),
    val transferFrequency: Double = 0.65,
    val seasonality: Double = 0.30,
    val noise: Double = 0.12,
    val batchSize: Int = 250,
    val anomalies: Map<String, AnomalyRule> = ScenarioTypes.ALL.associateWith { AnomalyRule() },
) {
    init {
        require(clients >= 30 && managers >= 3 && regions in 1..30)
        require(products in 3..ProductCatalog.capacity) { "Число товаров должно быть от 3 до ${ProductCatalog.capacity}" }
        require(start <= end && cutoff in start..end && implementationStart in start..end)
        require(implementationStart.dayOfWeek == java.time.DayOfWeek.MONDAY) { "Начало внедрения должно приходиться на понедельник" }
        require(implementationStart.plusWeeks(18).year <= 2026) { "Для внедрения нужен проверенный календарь" }
        require(start.year >= 2024 && end.year <= 2026) { "Проверенный календарь доступен только за 2024–2026 годы" }
        require(
            java.time.temporal.ChronoUnit.MONTHS
                .between(start, cutoff) >= 12,
        )
        require(transferFrequency in 0.0..1.0 && seasonality in 0.0..0.7 && noise in 0.0..0.5 && batchSize > 0)
        require(anomalies.keys.all { it in ScenarioTypes.ALL })
    }
}
