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
                ).use { context ->
                    val bound = context.getBean(GeneratorProperties::class.java)
                    assertEquals(600, bound.clients)
                    assertEquals(1.25, bound.anomalies.getValue("late_contact").strength)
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
                        val first = service.load(config)
                        assertEquals(40, first.clients)
                        assertTrue(first.counts.values.all { it > 0 })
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
                    }
                }
        }
    }
}
