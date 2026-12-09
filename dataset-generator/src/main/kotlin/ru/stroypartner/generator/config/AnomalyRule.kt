package ru.stroypartner.generator.config

import java.time.LocalDate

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
