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
import java.time.LocalDate
import java.time.OffsetDateTime

@Entity
@Table(name = "client_transfers")
class ClientTransfer(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: Client,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "old_manager_id", nullable = false)
    var oldManager: Manager,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "new_manager_id", nullable = false)
    var newManager: Manager,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "transfer_date", nullable = false)
    var transferDate: OffsetDateTime,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "accepted_at", nullable = true)
    var acceptedAt: OffsetDateTime?,
    @Column(name = "transfer_reason", nullable = false, length = 32)
    var transferReason: String,
    @Column(name = "transfer_status", nullable = false, length = 32)
    var transferStatus: String,
    @Column(name = "process_version", nullable = false, length = 8)
    var processVersion: String,
    @Column(name = "history_complete", nullable = true)
    var historyComplete: Boolean?,
    @Column(name = "terms_complete", nullable = true)
    var termsComplete: Boolean?,
    @Column(name = "orders_checked", nullable = true)
    var ordersChecked: Boolean?,
    @Column(name = "next_action_set", nullable = true)
    var nextActionSet: Boolean?,
    @Column(name = "expected_purchase_date", nullable = true)
    var expectedPurchaseDate: LocalDate?,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "implementation_project_id", nullable = false)
    var implementationProject: ImplementationProject,
    @Column(name = "implementation_phase", nullable = false, length = 16)
    var implementationPhase: String,
    @Column(name = "adoption_probability", nullable = false, precision = 9, scale = 6)
    var adoptionProbability: java.math.BigDecimal,
    @Id
    @SequenceGenerator(name = "client_transfers_ids", sequenceName = "stroypartner.client_transfers_transfer_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "client_transfers_ids")
    @Column(name = "transfer_id")
    var id: Long? = null,
)
