package ru.stroypartner.generator.generation

import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import java.time.LocalDate
import kotlin.random.Random

internal object ScenarioSelector {
    fun select(
        config: GeneratorProperties,
        random: Random,
        index: Int,
        startDate: LocalDate,
    ): Set<String> {
        val scenarios =
            ScenarioTypes.ALL
                .filter { name ->
                    val rule = config.anomalies[name]
                    rule != null && rule.frequency > 0 && rule.strength > 0 &&
                        rule.from <= config.cutoff && rule.to >= startDate &&
                        index % 5 != 4 && random.nextDouble() < rule.frequency
                }.toMutableSet()
        // An on-time conversation and absence of any first-contact task are mutually exclusive.
        if (ScenarioTypes.DECLINE_WITH_SLA in
            scenarios
        ) {
            scenarios.removeAll(setOf(ScenarioTypes.MISSING_ACTION, ScenarioTypes.LATE_CONTACT, ScenarioTypes.FAILED_ATTEMPT))
        }
        // Keep the discount experiment interpretable: demand collapse from stale CRM is a separate cohort.
        if (ScenarioTypes.DISCOUNT_MARGIN in scenarios) scenarios.remove(ScenarioTypes.STALE_CRM)
        return scenarios
    }
}
