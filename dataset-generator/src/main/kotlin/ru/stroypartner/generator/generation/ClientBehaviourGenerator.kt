package ru.stroypartner.generator.generation

import ru.stroypartner.generator.catalog.ClientNames
import ru.stroypartner.generator.catalog.SalesTerritories
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ClientTypes
import ru.stroypartner.generator.constants.SalesChannels
import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.model.ClientBehaviour
import ru.stroypartner.generator.model.ClientLifecycle
import ru.stroypartner.generator.model.SyntheticDataset
import java.time.temporal.ChronoUnit
import kotlin.random.Random

internal object ClientBehaviourGenerator {
    fun generate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
    ): List<ClientBehaviour> =
        (0 until config.clients).map { i ->
            val lifecycle =
                when (i % 10) {
                    0 -> ClientLifecycle.NEW
                    1 -> ClientLifecycle.STOPPED
                    2 -> ClientLifecycle.IRREGULAR
                    else -> ClientLifecycle.REGULAR
                }
            val clientStart =
                if (lifecycle == ClientLifecycle.NEW) {
                    val span = ChronoUnit.DAYS.between(config.start, config.cutoff.minusDays(30))
                    config.start.plusDays(random.nextLong(1, span + 1))
                } else {
                    config.start.minusDays(random.nextLong(1, 731))
                }
            val type =
                when (random.nextDouble()) {
                    in 0.0..<0.15 -> ClientTypes.FEDERAL_CHAIN
                    in 0.15..<0.40 -> ClientTypes.REGIONAL_CHAIN
                    in 0.40..<0.75 -> ClientTypes.STORE
                    else -> ClientTypes.DEALER
                }
            val channel = if (type == ClientTypes.DEALER) SalesChannels.DEALER else SalesChannels.DIRECT
            val region = SalesTerritories.regions[random.nextInt(config.regions)]
            val client = Client(ClientNames.legalName(i, type), type, channel, region, clientStart)
            data.clients += client
            val scenarios = ScenarioSelector.select(config, random, i, clientStart)
            val chain = type in setOf(ClientTypes.FEDERAL_CHAIN, ClientTypes.REGIONAL_CHAIN)
            val size = (if (chain) 300.0 else 130.0) * random.nextDouble(0.5, 2.0)
            ClientBehaviour(
                client,
                size,
                if (lifecycle == ClientLifecycle.IRREGULAR) 0.40 else random.nextDouble(0.78, 0.98),
                lifecycle,
                data.products.shuffled(random).take(random.nextInt(2, minOf(7, config.products) + 1)),
                scenarios,
            )
        }
}
