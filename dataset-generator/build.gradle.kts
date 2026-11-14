import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.springBoot)
    alias(libs.plugins.kotlinSpring)
    alias(libs.plugins.kotlinJpa)
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:${libs.versions.springBoot.get()}"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation(kotlin("reflect"))
    runtimeOnly("org.postgresql:postgresql:42.7.7")
    testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.13.4")
    testImplementation("org.testcontainers:postgresql:1.21.4")
    testImplementation("org.liquibase:liquibase-core:4.33.0")
    testImplementation(project(":database-migrations"))
}

val integrationTests = providers.gradleProperty("integrationTests").orNull == "true"

tasks.test {
    useJUnitPlatform {
        if (!integrationTests) excludeTags("integration")
    }
}

ktlint {
    version.set(libs.versions.ktlint)
}

kotlin {
    jvmToolchain(25)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events(TestLogEvent.FAILED, TestLogEvent.PASSED, TestLogEvent.SKIPPED)
    }
}
