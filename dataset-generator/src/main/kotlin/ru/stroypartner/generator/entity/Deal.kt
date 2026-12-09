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
import java.math.BigDecimal
import java.time.OffsetDateTime

@Entity
@Table(name = "deals")
class Deal(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: Client,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id", nullable = false)
    var manager: Manager,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "created_at", nullable = false)
    var createdAt: OffsetDateTime,
    @Column(name = "planned_amount", nullable = false, precision = 18, scale = 2)
    var plannedAmount: BigDecimal,
    @Column(name = "current_stage", nullable = false, length = 64)
    var currentStage: String,
    @Column(name = "status", nullable = false, length = 32)
    var status: String,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "closed_at", nullable = true)
    var closedAt: OffsetDateTime?,
    @Column(name = "loss_reason", nullable = true, columnDefinition = "text")
    var lossReason: String?,
    @Id
    @SequenceGenerator(name = "deals_ids", sequenceName = "stroypartner.deals_deal_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "deals_ids")
    @Column(name = "deal_id")
    var id: Long? = null,
)
