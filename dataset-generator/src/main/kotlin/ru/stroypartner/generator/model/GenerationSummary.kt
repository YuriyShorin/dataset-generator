package ru.stroypartner.generator.model

data class GenerationSummary(
    val clients: Int,
    val managers: Int,
    val transfers: Int,
    val tasks: Int,
    val deals: Int,
    val sales: Int,
    val counts: Map<String, Int>,
    val metrics: Map<String, String>,
)
