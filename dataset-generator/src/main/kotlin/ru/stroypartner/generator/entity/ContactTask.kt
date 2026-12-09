package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table
import org.hibernate.annotations.TimeZoneStorage
import org.hibernate.annotations.TimeZoneStorageType
import java.time.OffsetDateTime

@Entity
@Table(name = "contact_tasks")
class ContactTask(
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "transfer_id", nullable = true)
    var transfer: ClientTransfer?,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: Client,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id", nullable = false)
    var manager: Manager,
    @Column(name = "task_type", nullable = false, length = 32)
    var taskType: String,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "created_at", nullable = false)
    var createdAt: OffsetDateTime,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "due_at", nullable = false)
    var dueAt: OffsetDateTime,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "completed_at", nullable = true)
    var completedAt: OffsetDateTime?,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "contact_at", nullable = true)
    var contactAt: OffsetDateTime?,
    @Column(name = "status", nullable = false, length = 32)
    var status: String,
    @Column(name = "result", nullable = true, columnDefinition = "text")
    var result: String?,
    @Id
    @SequenceGenerator(name = "contact_tasks_ids", sequenceName = "stroypartner.contact_tasks_task_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "contact_tasks_ids")
    @Column(name = "task_id")
    var id: Long? = null,
)
