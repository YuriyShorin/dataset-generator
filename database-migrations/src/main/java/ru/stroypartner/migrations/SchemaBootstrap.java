package ru.stroypartner.migrations;

import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;

/** Creates namespaces before the Liquibase CLI initializes its tracking tables. */
public final class SchemaBootstrap {
    private SchemaBootstrap() {}

    public static void main(String[] args) throws Exception {
        prepare(required("LIQUIBASE_COMMAND_URL"), required("LIQUIBASE_COMMAND_USERNAME"),
            required("LIQUIBASE_COMMAND_PASSWORD"));
    }

    static void prepare(String url, String username, String password) throws Exception {
        try (var resource = SchemaBootstrap.class.getResourceAsStream("/db/bootstrap.sql")) {
            if (resource == null) {
                throw new IllegalStateException("Missing db/bootstrap.sql");
            }
            String sql = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            try (var connection = DriverManager.getConnection(url, username, password);
                 var statement = connection.createStatement()) {
                statement.execute(sql);
            }
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing environment variable: " + name);
        }
        return value;
    }
}
