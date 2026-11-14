package ru.stroypartner.migrations;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.Scope;
import liquibase.changelog.FastCheckService;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class SchemaTest {
    private Liquibase migrations(Connection connection) throws Exception {
        connection.setSchema("stroypartner");
        var database = DatabaseFactory.getInstance()
            .findCorrectDatabaseImplementation(new JdbcConnection(connection));
        database.setDefaultSchemaName("stroypartner");
        database.setLiquibaseSchemaName("liquibase");
        return new Liquibase("db/changelog/db.changelog-master.yaml",
            new ClassLoaderResourceAccessor(), database);
    }

    private void assertSchemaPlacement(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT table_schema, count(*) FROM information_schema.tables WHERE table_schema IN ('public','liquibase','stroypartner') AND table_type='BASE TABLE' GROUP BY table_schema ORDER BY table_schema")) {
            assertTrue(rows.next());
            assertEquals("liquibase", rows.getString(1));
            assertEquals(2, rows.getInt(2));
            assertTrue(rows.next());
            assertEquals("stroypartner", rows.getString(1));
            assertEquals(14, rows.getInt(2));
            assertFalse(rows.next());
        }
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT n.nspname FROM pg_extension e JOIN pg_namespace n ON n.oid=e.extnamespace WHERE e.extname='btree_gist'")) {
            assertTrue(rows.next());
            assertEquals("stroypartner", rows.getString(1));
        }
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private void rejected(Connection connection, String state, String sql) {
        SQLException error = assertThrows(SQLException.class, () -> execute(connection, sql));
        assertEquals(state, error.getSQLState());
    }

    private long count(Connection connection, String table) throws SQLException {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT count(*) FROM " + table)) {
            rows.next();
            return rows.getLong(1);
        }
    }

    @Test
    void schemaLifecycleAndConstraints() throws Exception {
        // Never connect to an externally supplied database: rollback destroys test tables.
        try (var postgres = new PostgreSQLContainer<>("postgres:17.9")) {
            postgres.start();
            // Prove that neither bootstrap nor migrations depend on public existing.
            try (var setup = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                execute(setup, "DROP SCHEMA public");
            }
            SchemaBootstrap.prepare(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            SchemaBootstrap.prepare(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                 var liquibase = migrations(connection)) {
                liquibase.validate();
                liquibase.update(new Contexts(), new LabelExpression());
                assertEquals(5, count(connection, "liquibase.databasechangelog"));
                assertSchemaPlacement(connection);
                assertTrue(liquibase.listUnrunChangeSets(new Contexts(), new LabelExpression()).isEmpty());
                liquibase.update(new Contexts(), new LabelExpression());
                assertEquals(5, count(connection, "liquibase.databasechangelog"));
                // Liquibase disables autocommit; negative checks must not abort later checks.
                connection.setAutoCommit(true);
                execute(connection, "INSERT INTO clients VALUES (1,'store','direct','R',DATE '2024-01-01'), (2,'dealer','dealer','R',DATE '2024-01-01')");
                execute(connection, "INSERT INTO managers VALUES (1,'M1','G',DATE '2023-01-01',NULL), (2,'M2','G',DATE '2023-01-01',NULL)");
                execute(connection, "INSERT INTO client_assignments VALUES (1,1,1,'2024-01-01 00:00:00+03','2024-02-01 00:00:00+03'), (2,1,2,'2024-02-01 00:00:00+03',NULL)");
                rejected(connection, "23P01", "INSERT INTO client_assignments VALUES (3,1,1,'2024-01-15 00:00:00+03',NULL)");
                rejected(connection, "23503", "INSERT INTO client_assignments VALUES (4,999,1,'2024-01-01 00:00:00+03',NULL)");
                rejected(connection, "23502", "INSERT INTO clients (client_type,sales_channel,start_date) VALUES ('store','direct','2024-01-01')");
                execute(connection, "INSERT INTO client_transfers VALUES (1,1,1,2,'2024-02-01 00:00:00+03',NULL,'dismissal','transferred','AS_IS',false,false,false,false,NULL)");
                // Late task and completed attempt without conversation are valid.
                execute(connection, "INSERT INTO contact_tasks VALUES (1,1,1,2,'first_contact','2024-02-01 00:00:00+03','2024-02-03 00:00:00+03','2024-02-10 00:00:00+03',NULL,'completed',NULL)");
                execute(connection, "INSERT INTO contact_tasks VALUES (2,1,1,2,'follow_up','2024-02-01 00:00:00+03','2024-02-03 00:00:00+03',NULL,NULL,'open',NULL)");
                rejected(connection, "23503", "INSERT INTO contact_tasks VALUES (3,1,2,2,'follow_up','2024-02-01 00:00:00+03','2024-02-03 00:00:00+03',NULL,NULL,'open',NULL)");
                execute(connection, "INSERT INTO deals VALUES (1,1,1,'2024-01-01 00:00:00+03',100,'request','open',NULL,NULL), (2,1,2,'2024-02-01 00:00:00+03',100,'request','open',NULL,NULL)");
                execute(connection, "INSERT INTO deal_stage_history VALUES (1,1,'request','2024-01-01 00:00:00+03','2024-01-02 00:00:00+03',1), (2,1,'request','2024-01-02 00:00:00+03',NULL,1)");
                rejected(connection, "23P01", "INSERT INTO deal_stage_history VALUES (3,1,'proposal','2024-01-03 00:00:00+03',NULL,1)");
                execute(connection, "INSERT INTO products VALUES (1,'P','adhesive','bag')");
                execute(connection, "INSERT INTO sales (sale_line_id,shipment_id,order_id,deal_id,client_id,order_date,shipment_date,product_id,quantity,unit_price_before_discount,discount_amount,revenue,cost) VALUES (1,1,1,1,1,'2024-01-01','2024-01-02',1,1,120,20,100,200)");
                rejected(connection, "23503", "UPDATE sales SET client_id=2 WHERE sale_line_id=1");
                rejected(connection, "23503", "UPDATE sales SET deal_id=999 WHERE sale_line_id=1");
                rejected(connection, "23503", "UPDATE sales SET product_id=999 WHERE sale_line_id=1");
                rejected(connection, "23503", "UPDATE deals SET client_id=999 WHERE deal_id=2");
                rejected(connection, "23503", "UPDATE deals SET manager_id=999 WHERE deal_id=2");
                rejected(connection, "23503", "UPDATE contact_tasks SET manager_id=999 WHERE task_id=1");
                rejected(connection, "23503", "UPDATE client_transfers SET old_manager_id=999 WHERE transfer_id=1");
                rejected(connection, "23503", "UPDATE client_transfers SET new_manager_id=999 WHERE transfer_id=1");
                rejected(connection, "23503", "UPDATE deal_stage_history SET deal_id=999 WHERE stage_event_id=1");
                rejected(connection, "23503", "UPDATE deal_stage_history SET manager_id=999 WHERE stage_event_id=1");
                rejected(connection, "23514", "UPDATE sales SET quantity=0 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET unit_price_before_discount=-1 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET discount_amount=-1, revenue=121 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET discount_amount=121, revenue=-1 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET discount_amount=121, revenue=0 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET revenue=101 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET cost=-1 WHERE sale_line_id=1");
                rejected(connection, "23502", "UPDATE sales SET unit_price_before_discount=NULL WHERE sale_line_id=1");
                rejected(connection, "23502", "UPDATE sales SET discount_amount=NULL WHERE sale_line_id=1");
                for (String column : new String[]{"quantity", "unit_price_before_discount", "discount_amount", "revenue", "cost"}) {
                    rejected(connection, "23514", "UPDATE sales SET " + column + "='NaN'::numeric WHERE sale_line_id=1");
                }
                // Fractional quantities round the gross line total once; zero/full discounts are valid.
                execute(connection, "UPDATE sales SET quantity=0.333, unit_price_before_discount=10.01, discount_amount=0.33, revenue=3.00 WHERE sale_line_id=1");
                rejected(connection, "23514", "UPDATE sales SET revenue=3.01 WHERE sale_line_id=1");
                execute(connection, "UPDATE sales SET discount_amount=0, revenue=3.33 WHERE sale_line_id=1");
                execute(connection, "UPDATE sales SET discount_amount=3.33, revenue=0 WHERE sale_line_id=1");
                execute(connection, "UPDATE sales SET quantity=0.5, unit_price_before_discount=0.01, discount_amount=0, revenue=0.01 WHERE sale_line_id=1");
                execute(connection, "UPDATE sales SET unit_price_before_discount=0, discount_amount=0, revenue=0 WHERE sale_line_id=1");
                execute(connection, "INSERT INTO client_abc_history VALUES (1,'2024-01-31',100,'A')");
                execute(connection, "INSERT INTO client_crm_abc_history VALUES (1,'2024-01-01 00:00:00+03','C'), (1,'2024-03-01 00:00:00+03','B')");
                rejected(connection, "23503", "INSERT INTO client_crm_abc_history VALUES (999,'2024-01-01 00:00:00+03','A')");
                rejected(connection, "23514", "INSERT INTO client_crm_abc_history VALUES (1,'2024-02-01 00:00:00+03','X')");
                rejected(connection, "23505", "INSERT INTO client_crm_abc_history VALUES (1,'2024-01-01 00:00:00+03','A')");
                rejected(connection, "23502", "INSERT INTO client_crm_abc_history VALUES (1,NULL,'A')");
                rejected(connection, "23502", "INSERT INTO client_crm_abc_history VALUES (NULL,'2024-02-01 00:00:00+03','A')");
                rejected(connection, "23502", "INSERT INTO client_crm_abc_history VALUES (1,'2024-02-01 00:00:00+03',NULL)");
                try (var statement = connection.createStatement();
                     var rows = statement.executeQuery("SELECT abc_class FROM client_crm_abc_history WHERE client_id=1 AND recorded_at <= TIMESTAMPTZ '2024-02-01 00:00:00+03' ORDER BY recorded_at DESC LIMIT 1")) {
                    assertTrue(rows.next());
                    assertEquals("C", rows.getString(1));
                }
                // A second transfer without a task, and a late actual conversation, remain allowed.
                execute(connection, "UPDATE client_assignments SET valid_to='2024-03-01 00:00:00+03' WHERE assignment_id=2");
                execute(connection, "INSERT INTO client_assignments VALUES (5,1,1,'2024-03-01 00:00:00+03',NULL)");
                execute(connection, "INSERT INTO client_transfers VALUES (2,1,2,1,'2024-03-01 00:00:00+03',NULL,'redistribution','transferred','TO_BE',false,true,false,true,NULL)");
                execute(connection, "UPDATE contact_tasks SET contact_at=completed_at WHERE task_id=1");
                execute(connection, "INSERT INTO deals VALUES (3,2,1,'2024-01-01 00:00:00+03',100,'proposal','lost','2024-02-01 00:00:00+03','price'), (4,2,1,'2024-01-01 00:00:00+03',100,'confirmed_order','won','2024-02-01 00:00:00+03',NULL)");
                rejected(connection, "23503", "DELETE FROM managers WHERE manager_id=1");
                rejected(connection, "23503", "DELETE FROM clients WHERE client_id=1");
                assertEquals(4, count(connection, "deals")); // Open, lost and won deals without sales.
                assertEquals(0, count(connection, "calendar"));
                liquibase.rollback(5, new Contexts(), new LabelExpression());
                assertEquals(0, count(connection, "liquibase.databasechangelog"));
                try (var statement = connection.createStatement();
                     var rows = statement.executeQuery("SELECT to_regclass('stroypartner.client_crm_abc_history'), EXISTS (SELECT 1 FROM pg_extension WHERE extname='btree_gist')")) {
                    assertTrue(rows.next());
                    assertNull(rows.getString(1));
                    assertTrue(rows.getBoolean(2));
                }
                try (var statement = connection.createStatement();
                     var rows = statement.executeQuery("SELECT to_regclass('stroypartner.clients')")) {
                    rows.next();
                    assertNull(rows.getString(1));
                }
                // A new invocation must read applied changesets from the DB, not an old cache.
                Scope.getCurrentScope().getSingleton(FastCheckService.class).clearCache();
                try (var freshConnection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                     var freshLiquibase = migrations(freshConnection)) {
                    freshLiquibase.update(new Contexts(), new LabelExpression());
                    assertEquals(5, count(freshConnection, "liquibase.databasechangelog"));
                    assertSchemaPlacement(freshConnection);
                    assertEquals(0, count(freshConnection, "clients"));
                    assertEquals(0, count(freshConnection, "client_crm_abc_history"));
                }
            }
        }
    }
}

