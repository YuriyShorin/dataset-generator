package ru.stroypartner.generator.service

import jakarta.persistence.EntityManager
import org.hibernate.Session
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.model.GenerationSummary
import ru.stroypartner.generator.repository.DatabaseStateRepository
import java.sql.Connection

@Service
class DatasetLoadService(
    private val generator: DatasetGeneratorService,
    private val state: DatabaseStateRepository,
    private val entityManager: EntityManager,
) {
    @Transactional
    fun load(properties: GeneratorProperties): GenerationSummary {
        state.lockAndReplace()
        val data = generator.generate(properties)
        // IDENTITY inserts execute immediately. Chunking bounds the persistence context,
        // but is not presented as JDBC batching for entity INSERTs.
        listOf(
            data.managers,
            data.products,
            data.clients,
            data.assignments,
            data.transfers,
            data.tasks,
            data.deals,
            data.stages,
            data.sales,
        ).forEach { entities ->
            entities.chunked(properties.batchSize).forEach { batch ->
                batch.forEach(entityManager::persist)
                entityManager.flush()
                entityManager.clear()
            }
        }
        entityManager.unwrap(Session::class.java).doWork { connection ->
            batch(
                connection,
                "INSERT INTO stroypartner.calendar (date,year,month,is_workday) VALUES (?,?,?,?)",
                data.calendar.entries.toList(),
                properties.batchSize,
            ) {
                listOf(it.key, it.key.year, it.key.monthValue, it.value)
            }
            batch(
                connection,
                "INSERT INTO stroypartner.client_abc_history (client_id,calculation_date,revenue_12m,abc_class) VALUES (?,?,?,?)",
                data.abc,
                properties.batchSize,
            ) {
                listOf(it.client.id, it.date, it.revenue, it.abc)
            }
            batch(
                connection,
                "INSERT INTO stroypartner.client_crm_abc_history (client_id,recorded_at,abc_class) VALUES (?,?,?)",
                data.crm,
                properties.batchSize,
            ) {
                listOf(it.client.id, it.recordedAt, it.abc)
            }
            val runId =
                connection
                    .prepareStatement(
                        "INSERT INTO stroypartner.generator_runs (seed,configuration,generator_version,period_start,period_end,cutoff_date,record_counts,status) VALUES (?,?,?,?,?,?,?,?) RETURNING run_id",
                    ).use { statement ->
                        listOf(
                            properties.seed,
                            properties.toString(),
                            "2.0.0",
                            properties.start,
                            properties.end,
                            properties.cutoff,
                            data.counts().toString(),
                            "completed",
                        ).forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                        statement.executeQuery().use { rows ->
                            check(rows.next())
                            rows.getLong(1)
                        }
                    }
            batch(
                connection,
                "INSERT INTO stroypartner.generator_anomalies (run_id,anomaly_type,client_id,transfer_id,manager_id,period_start,period_end,strength,parameters,observed_result) VALUES (?,?,?,?,?,?,?,?,?,?)",
                data.scenarios,
                properties.batchSize,
            ) {
                listOf(
                    runId,
                    it.type,
                    it.client.id,
                    it.transfer?.id,
                    it.manager?.id,
                    it.from,
                    it.to,
                    it.strength,
                    it.parameters,
                    it.observed,
                )
            }
        }
        return data.summary()
    }

    private fun <T> batch(
        connection: Connection,
        sql: String,
        rows: List<T>,
        size: Int,
        values: (T) -> List<Any?>,
    ) {
        connection.prepareStatement(sql).use { statement ->
            rows.chunked(size).forEach { chunk ->
                chunk.forEach { row ->
                    values(row).forEachIndexed { index, value -> statement.setObject(index + 1, value) }
                    statement.addBatch()
                }
                statement.executeBatch()
            }
        }
    }
}
