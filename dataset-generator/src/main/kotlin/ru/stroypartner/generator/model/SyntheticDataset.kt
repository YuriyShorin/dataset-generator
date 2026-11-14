package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.ClientAssignment
import ru.stroypartner.generator.entity.ClientTransfer
import ru.stroypartner.generator.entity.ContactTask
import ru.stroypartner.generator.entity.Deal
import ru.stroypartner.generator.entity.DealStageHistory
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.entity.Product
import ru.stroypartner.generator.entity.Sale
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

data class AbcRow(
    val client: Client,
    val date: LocalDate,
    val revenue: BigDecimal,
    val abc: String,
)

data class CrmRow(
    val client: Client,
    val recordedAt: OffsetDateTime,
    val abc: String,
)

data class Scenario(
    val type: String,
    val client: Client,
    val transfer: ClientTransfer?,
    var manager: Manager?,
    val from: LocalDate,
    val to: LocalDate,
    val strength: Double,
    val parameters: String,
    var observed: String = "",
)

class SyntheticDataset {
    val managers = mutableListOf<Manager>()
    val products = mutableListOf<Product>()
    val clients = mutableListOf<Client>()
    val assignments = mutableListOf<ClientAssignment>()
    val transfers = mutableListOf<ClientTransfer>()
    val tasks = mutableListOf<ContactTask>()
    val deals = mutableListOf<Deal>()
    val stages = mutableListOf<DealStageHistory>()
    val sales = mutableListOf<Sale>()
    val abc = mutableListOf<AbcRow>()
    val crm = mutableListOf<CrmRow>()
    val calendar = linkedMapOf<LocalDate, Boolean>()
    val scenarios = mutableListOf<Scenario>()
    var metrics: Map<String, String> = emptyMap()

    fun counts(): Map<String, Int> =
        linkedMapOf(
            "clients" to clients.size,
            "managers" to managers.size,
            "products" to products.size,
            "client_assignments" to assignments.size,
            "client_transfers" to transfers.size,
            "contact_tasks" to tasks.size,
            "deals" to deals.size,
            "deal_stage_history" to stages.size,
            "sales" to sales.size,
            "client_abc_history" to abc.size,
            "client_crm_abc_history" to crm.size,
            "calendar" to calendar.size,
            "generator_runs" to 1,
            "generator_anomalies" to scenarios.size,
        )

    fun summary(): GenerationSummary =
        GenerationSummary(clients.size, managers.size, transfers.size, tasks.size, deals.size, sales.size, counts(), metrics)
}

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
