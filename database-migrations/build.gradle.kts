plugins {
    `java-library`
    alias(libs.plugins.ktlint)
}

ktlint {
    version.set(libs.versions.ktlint)
}

val liquibaseRuntime = configurations.create("liquibaseRuntime")

dependencies {
    add(liquibaseRuntime.name, "org.liquibase:liquibase-core:4.33.0")
    add(liquibaseRuntime.name, "org.postgresql:postgresql:42.7.7")
    add(liquibaseRuntime.name, "info.picocli:picocli:4.7.7")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.13.4")
    testImplementation("org.liquibase:liquibase-core:4.33.0")
    testImplementation("org.postgresql:postgresql:42.7.7")
    testImplementation("org.testcontainers:postgresql:1.21.4")
    testRuntimeOnly("org.slf4j:slf4j-simple:1.7.36")
}

// Credentials are read by Liquibase from LIQUIBASE_COMMAND_* environment variables.
val prepareSchemas =
    tasks.register<JavaExec>("liquibasePrepareSchemas") {
        group = "liquibase"
        description = "Creates the Liquibase and business schemas before running the CLI"
        classpath = liquibaseRuntime + sourceSets.main.get().output
        mainClass = "ru.stroypartner.migrations.SchemaBootstrap"
    }

listOf("validate", "update", "status").forEach { command ->
    tasks.register<JavaExec>("liquibase" + command.replaceFirstChar { it.uppercase() }) {
        group = "liquibase"
        classpath = liquibaseRuntime + sourceSets.main.get().output
        mainClass = "liquibase.integration.commandline.LiquibaseCommandLine"
        args(
            "--changelog-file=db/changelog/db.changelog-master.yaml",
            "--liquibase-schema-name=liquibase",
            "--default-schema-name=stroypartner",
            command,
        )
        if (providers.environmentVariable("LIQUIBASE_COMMAND_URL").isPresent) {
            dependsOn(prepareSchemas)
        } else if (command != "validate") {
            dependsOn(prepareSchemas)
        }
        if (command == "validate" && !providers.environmentVariable("LIQUIBASE_COMMAND_URL").isPresent) {
            args("--url=offline:postgresql?changeLogFile=build/offline-databasechangelog.csv")
        }
        environment("LIQUIBASE_ANALYTICS_ENABLED", "false")
    }
}

tasks.named("liquibaseUpdate") {
    mustRunAfter("liquibaseValidate")
}

tasks.named("liquibaseStatus") {
    mustRunAfter("liquibaseValidate", "liquibaseUpdate")
}

tasks.test {
    useJUnitPlatform()
    // Run explicitly: integration tests create and destroy a disposable container.
    enabled = providers.gradleProperty("integrationTests").orNull == "true"
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}
