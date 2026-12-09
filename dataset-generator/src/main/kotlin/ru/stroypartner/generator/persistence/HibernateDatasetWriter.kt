package ru.stroypartner.generator.persistence

import jakarta.persistence.EntityManager
import org.hibernate.Session
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.GeneratorVersion
import ru.stroypartner.generator.entity.CalendarDay
import ru.stroypartner.generator.entity.ClientAbcHistory
import ru.stroypartner.generator.entity.ClientAbcHistoryId
import ru.stroypartner.generator.entity.ClientCrmAbcHistory
import ru.stroypartner.generator.entity.ClientCrmAbcHistoryId
import ru.stroypartner.generator.entity.GeneratorAnomaly
import ru.stroypartner.generator.entity.GeneratorRun
import ru.stroypartner.generator.model.SyntheticDataset
import ru.stroypartner.generator.repository.CalendarDayRepository
import ru.stroypartner.generator.repository.ClientAbcHistoryRepository
import ru.stroypartner.generator.repository.ClientAssignmentRepository
import ru.stroypartner.generator.repository.ClientCrmAbcHistoryRepository
import ru.stroypartner.generator.repository.ClientRepository
import ru.stroypartner.generator.repository.ClientTransferRepository
import ru.stroypartner.generator.repository.ContactTaskRepository
import ru.stroypartner.generator.repository.DealRepository
import ru.stroypartner.generator.repository.DealStageHistoryRepository
import ru.stroypartner.generator.repository.GeneratorAnomalyRepository
import ru.stroypartner.generator.repository.GeneratorRunRepository
import ru.stroypartner.generator.repository.ImplementationProgressRepository
import ru.stroypartner.generator.repository.ImplementationProjectRepository
import ru.stroypartner.generator.repository.ImplementationWorkPackageRepository
import ru.stroypartner.generator.repository.ManagerRepository
import ru.stroypartner.generator.repository.ProductRepository
import ru.stroypartner.generator.repository.SaleRepository
import java.math.BigDecimal

@Repository
class HibernateDatasetWriter(
    private val entityManager: EntityManager,
    private val managers: ManagerRepository,
    private val products: ProductRepository,
    private val clients: ClientRepository,
    private val assignments: ClientAssignmentRepository,
    private val transfers: ClientTransferRepository,
    private val tasks: ContactTaskRepository,
    private val deals: DealRepository,
    private val stages: DealStageHistoryRepository,
    private val sales: SaleRepository,
    private val calendar: CalendarDayRepository,
    private val abc: ClientAbcHistoryRepository,
    private val crm: ClientCrmAbcHistoryRepository,
    private val runs: GeneratorRunRepository,
    private val anomalies: GeneratorAnomalyRepository,
    private val implementationProjects: ImplementationProjectRepository,
    private val implementationPackages: ImplementationWorkPackageRepository,
    private val implementationProgress: ImplementationProgressRepository,
) {
    @Transactional(propagation = Propagation.MANDATORY)
    fun write(
        data: SyntheticDataset,
        properties: GeneratorProperties,
    ) {
        val session = entityManager.unwrap(Session::class.java)
        val previousBatchSize = session.jdbcBatchSize
        session.jdbcBatchSize = properties.batchSize
        try {
            saveBatches(implementationProjects, data.implementationProjects, properties.batchSize)
            saveBatches(implementationPackages, data.implementationPackages, properties.batchSize)
            saveBatches(implementationProgress, data.implementationProgress, properties.batchSize)
            saveBatches(managers, data.managers, properties.batchSize)
            saveBatches(products, data.products, properties.batchSize)
            saveBatches(clients, data.clients, properties.batchSize)
            saveBatches(assignments, data.assignments, properties.batchSize)
            saveBatches(transfers, data.transfers, properties.batchSize)
            saveBatches(tasks, data.tasks, properties.batchSize)
            saveBatches(deals, data.deals, properties.batchSize)
            saveBatches(stages, data.stages, properties.batchSize)
            saveBatches(sales, data.sales, properties.batchSize)
            saveBatches(
                calendar,
                data.calendar.map { (date, workday) -> CalendarDay(date, date.year.toShort(), date.monthValue.toShort(), workday) },
                properties.batchSize,
            )
            saveBatches(
                abc,
                data.abc.map { ClientAbcHistory(ClientAbcHistoryId(requireNotNull(it.client.id), it.date), it.revenue, it.abc) },
                properties.batchSize,
            )
            saveBatches(
                crm,
                data.crm.map { ClientCrmAbcHistory(ClientCrmAbcHistoryId(requireNotNull(it.client.id), it.recordedAt), it.abc) },
                properties.batchSize,
            )
            val run =
                GeneratorRun(
                    properties.seed,
                    properties.toString(),
                    GeneratorVersion.VALUE,
                    properties.start,
                    properties.end,
                    properties.cutoff,
                    data.counts().toString(),
                )
            saveBatches(runs, listOf(run), properties.batchSize)
            saveBatches(
                anomalies,
                data.scenarios.map {
                    GeneratorAnomaly(
                        run,
                        it.type,
                        it.client,
                        it.transfer,
                        it.manager,
                        it.from,
                        it.to,
                        BigDecimal.valueOf(it.strength),
                        it.parameters,
                        it.observed,
                    )
                },
                properties.batchSize,
            )
        } finally {
            session.jdbcBatchSize = previousBatchSize
        }
    }

    private fun <T : Any, ID : Any> saveBatches(
        repository: JpaRepository<T, ID>,
        entities: List<T>,
        batchSize: Int,
    ) {
        entities.chunked(batchSize).forEach { batch ->
            repository.saveAll(batch)
            repository.flush()
            entityManager.clear()
        }
    }
}
