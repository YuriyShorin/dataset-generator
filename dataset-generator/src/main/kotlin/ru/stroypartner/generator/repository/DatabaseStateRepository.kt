package ru.stroypartner.generator.repository

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository

@Repository
class DatabaseStateRepository(
    private val entityManager: EntityManager,
) {
    fun lockAndReplace() {
        val acquired = entityManager.createNativeQuery("SELECT pg_try_advisory_xact_lock(731003)").singleResult as Boolean
        check(acquired) { "Другой генератор уже работает с этой БД" }
        val tables =
            listOf(
                "managers",
                "products",
                "clients",
                "client_assignments",
                "client_transfers",
                "contact_tasks",
                "deals",
                "deal_stage_history",
                "sales",
                "calendar",
                "client_abc_history",
                "client_crm_abc_history",
                "generator_runs",
                "generator_anomalies",
                "implementation_projects",
                "implementation_work_packages",
                "implementation_progress",
            )
        entityManager.createNativeQuery("TRUNCATE TABLE ${tables.joinToString { "stroypartner.$it" }} RESTART IDENTITY").executeUpdate()
        entityManager.clear()
    }
}
