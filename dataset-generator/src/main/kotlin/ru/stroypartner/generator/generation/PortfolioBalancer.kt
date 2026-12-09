package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.atMorning
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.constants.TransferReasons
import ru.stroypartner.generator.model.SyntheticDataset
import kotlin.random.Random

internal object PortfolioBalancer {
    fun rebalance(
        data: SyntheticDataset,
        random: Random,
    ) {
        val portfolio =
            data.assignments
                .groupBy { it.client }
                .mapValues { (_, periods) ->
                    periods.minBy { it.validFrom }.manager
                }.toMutableMap()
        data.transfers.sortedBy { it.transferDate }.forEach { transfer ->
            val previous = data.assignments.single { it.client === transfer.client && it.validTo == transfer.transferDate }
            val following = data.assignments.single { it.client === transfer.client && it.validFrom == transfer.transferDate }
            transfer.oldManager = previous.manager
            val candidates = data.managers.filter { it !== previous.manager && it.terminationDate == null }
            val overload = data.scenarios.any { it.transfer === transfer && it.type == ScenarioTypes.OVERLOAD }
            val next =
                when {
                    overload && data.managers.first() !== previous.manager -> data.managers.first()
                    transfer.processVersion == "TO_BE" ->
                        candidates.minBy { manager ->
                            portfolio.count { (client, owner) ->
                                client !== transfer.client && owner === manager && client.startDate.atMorning() <= transfer.transferDate
                            }
                        }
                    else -> candidates[random.nextInt(candidates.size)]
                }
            transfer.newManager = next
            if (previous.manager.terminationDate == transfer.transferDate.toLocalDate()) {
                transfer.transferReason = TransferReasons.DISMISSAL
            } else if (transfer.transferReason == TransferReasons.DISMISSAL) {
                transfer.transferReason = TransferReasons.REDISTRIBUTION
            }
            following.manager = next
            portfolio[transfer.client] = next
            data.scenarios.filter { it.transfer === transfer }.forEach { it.manager = next }
        }
    }
}
