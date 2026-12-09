package ru.stroypartner.generator.generation

import ru.stroypartner.generator.calendar.BusinessTime
import ru.stroypartner.generator.calendar.WorkCalendar
import ru.stroypartner.generator.catalog.BusinessTexts
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import ru.stroypartner.generator.constants.TaskStatuses
import ru.stroypartner.generator.constants.TaskTypes
import ru.stroypartner.generator.entity.ContactTask
import ru.stroypartner.generator.model.ClientBehaviour
import ru.stroypartner.generator.model.SyntheticDataset
import kotlin.random.Random

internal object ContactTaskGenerator {
    fun generate(
        data: SyntheticDataset,
        config: GeneratorProperties,
        random: Random,
        behaviour: ClientBehaviour,
    ) {
        data.transfers.filter { it.client === behaviour.client }.forEach { transfer ->
            if (transfer.nextActionSet != true) return@forEach
            val date = transfer.transferDate.toLocalDate()
            val active = data.scenarios.filter { it.transfer === transfer }.associateBy { it.type }
            val load =
                data.assignments.count {
                    it.manager === transfer.newManager && it.validFrom <= transfer.transferDate &&
                        (it.validTo == null || it.validTo!! > transfer.transferDate)
                }
            val overloaded = load > config.clients.toDouble() / config.managers * 1.6
            val late =
                ScenarioTypes.LATE_CONTACT in active || ScenarioTypes.REPEATED_TRANSFER in active ||
                    (
                        ScenarioTypes.DECLINE_WITH_SLA !in active &&
                            (overloaded || random.nextDouble() < if (transfer.processVersion == "TO_BE") 0.08 else 0.35)
                    )
            val strength =
                active[ScenarioTypes.LATE_CONTACT]?.strength ?: active[ScenarioTypes.OVERLOAD]?.strength
                    ?: active[ScenarioTypes.REPEATED_TRANSFER]?.strength
                    ?: 1.0
            val days =
                if (ScenarioTypes.DECLINE_WITH_SLA in
                    active
                ) {
                    1
                } else if (late) {
                    (random.nextInt(7, 15) * strength).toInt().coerceAtLeast(3)
                } else {
                    random.nextInt(1, 3)
                }
            val completed = BusinessTime.eventAt(WorkCalendar.add(date, days), random).plusMinutes(30)
            val nextTransfer =
                data.transfers
                    .firstOrNull { it.client === behaviour.client && it.transferDate > transfer.transferDate }
                    ?.transferDate
            val finished =
                completed.toLocalDate() <= config.cutoff && (nextTransfer == null || completed < nextTransfer) &&
                    (random.nextDouble() > 0.04 || ScenarioTypes.DECLINE_WITH_SLA in active)
            val failed = ScenarioTypes.FAILED_ATTEMPT in active
            val cancelled = !finished && nextTransfer != null && nextTransfer.toLocalDate() <= config.cutoff
            data.tasks +=
                ContactTask(
                    transfer,
                    behaviour.client,
                    transfer.newManager,
                    TaskTypes.FIRST_CONTACT,
                    transfer.transferDate,
                    BusinessTime.endOfDay(WorkCalendar.add(date, 2)),
                    if (finished) completed else null,
                    if (finished && !failed) completed.minusMinutes(10) else null,
                    if (finished) {
                        TaskStatuses.COMPLETED
                    } else if (cancelled) {
                        TaskStatuses.CANCELLED
                    } else {
                        TaskStatuses.OPEN
                    },
                    if (cancelled) {
                        "Задача отменена после следующей передачи клиента"
                    } else if (!finished) {
                        null
                    } else if (failed) {
                        BusinessTexts.failedContacts.random(random)
                    } else {
                        BusinessTexts.conversations.random(random)
                    },
                )
            val retryChance = (0.75 - 0.25 * (active[ScenarioTypes.FAILED_ATTEMPT]?.strength ?: 1.0)).coerceIn(0.0, 1.0)
            if (finished && failed && random.nextDouble() < retryChance) {
                val follow = BusinessTime.eventAt(WorkCalendar.add(completed.toLocalDate(), 2), random).plusMinutes(30)
                val done = follow.toLocalDate() <= config.cutoff && (nextTransfer == null || follow < nextTransfer)
                val followCancelled = !done && nextTransfer != null && nextTransfer.toLocalDate() <= config.cutoff
                data.tasks +=
                    ContactTask(
                        transfer,
                        behaviour.client,
                        transfer.newManager,
                        TaskTypes.FOLLOW_UP,
                        completed,
                        BusinessTime.endOfDay(follow.toLocalDate()),
                        if (done) follow else null,
                        if (done) follow else null,
                        if (done) {
                            TaskStatuses.COMPLETED
                        } else if (followCancelled) {
                            TaskStatuses.CANCELLED
                        } else {
                            TaskStatuses.OPEN
                        },
                        if (done) {
                            BusinessTexts.conversations.random(random)
                        } else if (followCancelled) {
                            "Повторный контакт отменён после следующей передачи клиента"
                        } else {
                            null
                        },
                    )
            }
        }
    }
}
