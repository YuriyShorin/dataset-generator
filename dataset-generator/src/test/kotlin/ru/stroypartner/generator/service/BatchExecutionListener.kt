package ru.stroypartner.generator.service

import org.hibernate.SessionEventListener
import java.util.concurrent.atomic.AtomicInteger

/** Counts actual Hibernate JDBC executeBatch calls, not flushes or saveAll calls. */
class BatchExecutionListener : SessionEventListener {
    override fun jdbcExecuteBatchEnd() {
        executions.incrementAndGet()
    }

    companion object {
        val executions = AtomicInteger()
    }
}
