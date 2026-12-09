package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.model.CrmRow
import ru.stroypartner.generator.model.SyntheticDataset
import java.time.LocalDate

internal object CrmHistoryGenerator {
    fun populate(
        data: SyntheticDataset,
        config: GeneratorProperties,
    ) {
        data.clients.forEach { client ->
            val scheduled = sortedMapOf<LocalDate, String>()
            scheduled[maxOf(client.startDate, config.start)] = "N"
            data.abc.filter { it.client === client }.forEach { row ->
                val stale =
                    data.scenarios.firstOrNull {
                        it.client === client && it.type == ScenarioTypes.STALE_CRM &&
                            row.date in it.from..it.to
                    }
                val delay = if (stale == null) 1L else (12 * stale.strength).toLong().coerceAtLeast(2)
                val recorded = row.date.plusMonths(delay)
                if (recorded <= config.cutoff) scheduled[recorded] = row.abc
            }
            var previous: String? = null
            scheduled.forEach { (recorded, abc) ->
                if (abc != previous) data.crm += CrmRow(client, recorded.atMorning(), abc)
                previous = abc
            }
        }
    }
}
