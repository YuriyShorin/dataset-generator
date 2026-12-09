package ru.stroypartner.generator.service

import liquibase.Contexts
import liquibase.LabelExpression
import liquibase.Liquibase
import liquibase.database.DatabaseFactory
import liquibase.database.jvm.JdbcConnection
import liquibase.resource.ClassLoaderResourceAccessor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.containers.PostgreSQLContainer
import ru.stroypartner.generator.GeneratorApplication
import ru.stroypartner.generator.config.GeneratorProperties
import ru.stroypartner.generator.constants.ScenarioTypes
import java.sql.Connection
import java.sql.DriverManager

@Tag("integration")
class DatasetLoadServiceTest {
    private class Postgres : PostgreSQLContainer<Postgres>("postgres:17.9")

    private val businessTables =
        listOf(
            "clients",
            "managers",
            "products",
            "client_assignments",
            "client_transfers",
            "contact_tasks",
            "deals",
            "deal_stage_history",
            "sales",
            "calendar",
            "client_abc_history",
            "client_crm_abc_history",
            "implementation_projects",
            "implementation_work_packages",
            "implementation_progress",
        )

    private fun digest(
        connection: Connection,
        table: String,
    ): String =
        connection.createStatement().use { statement ->
            statement
                .executeQuery(
                    "SELECT coalesce(md5(string_agg(to_jsonb(t)::text, '' ORDER BY to_jsonb(t)::text)), '') FROM $table t",
                ).use { rows ->
                    check(rows.next())
                    rows.getString(1)
                }
        }

    @Test
    fun `replacement is reproducible atomic serialized and preserves unrelated tables`() {
        Postgres().use { postgres ->
            postgres.start()
            DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
                connection.createStatement().use { it.execute("CREATE SCHEMA liquibase; CREATE SCHEMA stroypartner") }
                val database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(JdbcConnection(connection))
                database.defaultSchemaName = "stroypartner"
                database.liquibaseSchemaName = "liquibase"
                Liquibase(
                    "db/changelog/db.changelog-master.yaml",
                    ClassLoaderResourceAccessor(),
                    database,
                ).use { it.update(Contexts(), LabelExpression()) }
            }
            SpringApplicationBuilder(GeneratorApplication::class.java)
                .run(
                    "--spring.datasource.url=${postgres.jdbcUrl}",
                    "--spring.datasource.username=${postgres.username}",
                    "--spring.datasource.password=${postgres.password}",
                    "--generator.enabled=false",
                    "--generator.anomalies[late_contact].strength=1.25",
                    "--spring.jpa.properties.hibernate.session.events.auto=${BatchExecutionListener::class.java.name}",
                ).use { context ->
                    val bound = context.getBean(GeneratorProperties::class.java)
                    assertEquals(600, bound.clients)
                    assertEquals(1.25, bound.anomalies.getValue(ScenarioTypes.LATE_CONTACT).strength)
                    val service = context.getBean(DatasetLoadService::class.java)
                    val transaction = TransactionTemplate(context.getBean(PlatformTransactionManager::class.java))
                    val config = GeneratorProperties(clients = 40, managers = 6, products = 30, batchSize = 50)
                    DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
                        connection.createStatement().use {
                            it.execute(
                                "CREATE TABLE stroypartner.external_sentinel (value text); " +
                                    "INSERT INTO stroypartner.external_sentinel VALUES ('keep')",
                            )
                        }
                        val metadata = digest(connection, "liquibase.databasechangelog")
                        val sentinel = digest(connection, "stroypartner.external_sentinel")
                        BatchExecutionListener.executions.set(0)
                        val first = service.load(config)
                        assertEquals(40, first.clients)
                        assertTrue(first.counts.values.all { it > 0 })
                        val expectedBatches = first.counts.values.sumOf { (it + config.batchSize - 1) / config.batchSize }
                        assertEquals(expectedBatches, BatchExecutionListener.executions.get())
                        val snapshot = businessTables.associateWith { digest(connection, "stroypartner.$it") }
                        val journalSnapshot = digest(connection, "stroypartner.generator_anomalies")
                        assertEquals(first, service.load(config))
                        assertEquals(snapshot, businessTables.associateWith { digest(connection, "stroypartner.$it") })
                        assertEquals(journalSnapshot, digest(connection, "stroypartner.generator_anomalies"))
                        assertThrows(IllegalStateException::class.java) {
                            transaction.executeWithoutResult {
                                service.load(config.copy(seed = 43))
                                error("Injected failure after truncate and inserts")
                            }
                        }
                        assertEquals(snapshot, businessTables.associateWith { digest(connection, "stroypartner.$it") })
                        service.load(config.copy(seed = 43))
                        assertNotEquals(snapshot.getValue("sales"), digest(connection, "stroypartner.sales"))
                        assertEquals(metadata, digest(connection, "liquibase.databasechangelog"))
                        assertEquals(sentinel, digest(connection, "stroypartner.external_sentinel"))
                        connection.autoCommit = false
                        connection.createStatement().use { it.execute("SELECT pg_advisory_xact_lock(731003)") }
                        val locked =
                            assertThrows(org.springframework.dao.InvalidDataAccessApiUsageException::class.java) { service.load(config) }
                        assertTrue(locked.mostSpecificCause.message!!.contains("Другой генератор"))
                        connection.rollback()
                        connection.autoCommit = true
                        connection.createStatement().use { statement ->
                            val query = "SELECT count(*), min(run_id), max(run_id) FROM stroypartner.generator_runs"
                            statement.executeQuery(query).use { rows ->
                                assertTrue(rows.next())
                                assertEquals(1, rows.getInt(1))
                                assertEquals(1, rows.getInt(2))
                                assertEquals(1, rows.getInt(3))
                            }
                        }
                        val full = service.load(GeneratorProperties())
                        assertEquals(600, full.clients)
                        full.counts.forEach { (table, expected) ->
                            connection.createStatement().use { statement ->
                                statement.executeQuery("SELECT count(*) FROM stroypartner.$table").use { rows ->
                                    assertTrue(rows.next())
                                    assertEquals(expected, rows.getInt(1), table)
                                }
                            }
                        }
                        println("Полный профиль: ${full.counts}")
                        connection.createStatement().use { statement ->
                            statement
                                .executeQuery(
                                    """
                                    SELECT count(*) FROM (
                                        SELECT report_date, lag(report_date) OVER (ORDER BY progress_id) AS previous_date
                                        FROM stroypartner.implementation_progress
                                    ) reports WHERE report_date < previous_date
                                    """.trimIndent(),
                                ).use { rows ->
                                    assertTrue(rows.next())
                                    assertEquals(0, rows.getInt(1), "Сохранённые отчёты должны следовать по датам")
                                }
                        }
                        connection.createStatement().use { statement ->
                            statement
                                .executeQuery(
                                    """
                                    SELECT p.report_date, sum(w.budget) AS bac,
                                           sum(round(w.budget * p.planned_fraction, 2)) AS pv,
                                           sum(round(w.budget * p.completed_fraction, 2)) AS ev,
                                           sum(p.actual_cost) AS ac
                                    FROM stroypartner.implementation_progress p
                                    JOIN stroypartner.implementation_work_packages w USING (package_id)
                                    WHERE p.report_date IN (DATE '2025-05-04', DATE '2025-05-18')
                                    GROUP BY p.report_date ORDER BY p.report_date
                                    """.trimIndent(),
                                ).use { rows ->
                                    assertTrue(rows.next())
                                    assertEquals(java.math.BigDecimal("2000000.00"), rows.getBigDecimal("bac"))
                                    assertEquals(rows.getBigDecimal("bac"), rows.getBigDecimal("pv"))
                                    assertTrue(rows.getBigDecimal("ev") < rows.getBigDecimal("pv"))
                                    assertTrue(rows.getBigDecimal("ac") > rows.getBigDecimal("ev"))
                                    assertTrue(rows.next())
                                    assertEquals(rows.getBigDecimal("bac"), rows.getBigDecimal("ev"))
                                    assertTrue(rows.getBigDecimal("ac") > rows.getBigDecimal("bac"))
                                    println(
                                        "EVM на завершение: BAC=${rows.getBigDecimal(
                                            "bac",
                                        )}; EV=${rows.getBigDecimal("ev")}; AC=${rows.getBigDecimal("ac")}",
                                    )
                                    assertTrue(!rows.next())
                                }
                        }
                    }
                }
        }
    }
}
