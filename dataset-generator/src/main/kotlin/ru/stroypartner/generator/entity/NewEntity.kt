package ru.stroypartner.generator.entity

import jakarta.persistence.MappedSuperclass
import jakarta.persistence.PostLoad
import jakarta.persistence.PostPersist
import jakarta.persistence.Transient
import org.springframework.data.domain.Persistable

/** Avoid SELECT/merge for generated rows with assigned keys. */
@MappedSuperclass
abstract class NewEntity<ID : Any> : Persistable<ID> {
    @Transient
    private var newEntity = true

    override fun isNew(): Boolean = newEntity

    @PostLoad
    @PostPersist
    protected fun markPersisted() {
        newEntity = false
    }
}
