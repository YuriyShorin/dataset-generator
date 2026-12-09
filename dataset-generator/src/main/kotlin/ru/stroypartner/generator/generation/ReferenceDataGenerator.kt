package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.catalog.PersonNames
import ru.stroypartner.generator.catalog.ProductCatalog
import ru.stroypartner.generator.catalog.SalesTerritories
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.model.SyntheticDataset
import kotlin.random.Random

internal object ReferenceDataGenerator {
    fun populate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
    ) {
        config.start.datesUntil(config.end.plusDays(1)).forEach { data.calendar[it] = WorkCalendar.isWorkday(it) }
        repeat(config.managers) { i ->
            val hired = config.start.minusYears(4).plusDays(random.nextLong(0, 600))
            val termination = if (i == config.managers - 1) WorkCalendar.onOrAfter(config.start.plusMonths(9)) else null
            data.managers += Manager(PersonNames.fullName(i), SalesTerritories.group(i, config.regions), hired, termination)
        }
        repeat(config.products) { i ->
            data.products += ProductCatalog.product(i)
        }
    }
}
