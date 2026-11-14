package ru.stroypartner.generator.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.LocalDate

val scenarioTypes =
    listOf(
        "late_contact",
        "incomplete",
        "overload",
        "missing_action",
        "decline_with_sla",
        "repeated_transfer",
        "stale_crm",
        "discount_margin",
        "failed_attempt",
    )

data class AnomalyRule(
    val frequency: Double = 0.12,
    val strength: Double = 1.0,
    val from: LocalDate = LocalDate.of(2024, 1, 1),
    val to: LocalDate = LocalDate.of(2025, 12, 31),
) {
    init {
        require(frequency in 0.0..1.0 && strength in 0.0..3.0 && from <= to)
    }
}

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
    val toBe: LocalDate = LocalDate.of(2025, 1, 1),
    val transferFrequency: Double = 0.65,
    val seasonality: Double = 0.30,
    val noise: Double = 0.12,
    val batchSize: Int = 250,
    val anomalies: Map<String, AnomalyRule> = scenarioTypes.associateWith { AnomalyRule() },
) {
    init {
        require(clients >= 30 && managers >= 3 && regions in 1..30 && products >= 3)
        require(start <= end && cutoff in start..end && toBe in start..end)
        require(start.year >= 2024 && end.year <= 2026) { "Проверенный календарь доступен только за 2024–2026 годы" }
        require(
            java.time.temporal.ChronoUnit.MONTHS
                .between(start, cutoff) >= 12,
        )
        require(transferFrequency in 0.0..1.0 && seasonality in 0.0..0.7 && noise in 0.0..0.5 && batchSize > 0)
        require(anomalies.keys.all { it in scenarioTypes })
    }
}
