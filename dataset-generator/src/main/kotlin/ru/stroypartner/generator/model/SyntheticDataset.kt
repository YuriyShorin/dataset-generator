package ru.stroypartner.generator.model

import ru.stroypartner.generator.entity.Client
import ru.stroypartner.generator.entity.ClientAssignment
import ru.stroypartner.generator.entity.ClientTransfer
import ru.stroypartner.generator.entity.ContactTask
import ru.stroypartner.generator.entity.Deal
import ru.stroypartner.generator.entity.DealStageHistory
import ru.stroypartner.generator.entity.ImplementationProgress
import ru.stroypartner.generator.entity.ImplementationProject
import ru.stroypartner.generator.entity.ImplementationWorkPackage
import ru.stroypartner.generator.entity.Manager
import ru.stroypartner.generator.entity.Product
import ru.stroypartner.generator.entity.Sale
import java.time.LocalDate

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
    val implementationProjects = mutableListOf<ImplementationProject>()
    val implementationPackages = mutableListOf<ImplementationWorkPackage>()
    val implementationProgress = mutableListOf<ImplementationProgress>()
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
            "implementation_projects" to implementationProjects.size,
            "implementation_work_packages" to implementationPackages.size,
            "implementation_progress" to implementationProgress.size,
            "generator_runs" to 1,
            "generator_anomalies" to scenarios.size,
        )

    fun summary(): GenerationSummary =
        GenerationSummary(clients.size, managers.size, transfers.size, tasks.size, deals.size, sales.size, counts(), metrics)
}
