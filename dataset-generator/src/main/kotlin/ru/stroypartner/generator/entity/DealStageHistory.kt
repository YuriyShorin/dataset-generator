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
@Table(name = "deal_stage_history")
class DealStageHistory(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deal_id", nullable = false)
    var deal: Deal,
    @Column(name = "stage", nullable = false, length = 64)
    var stage: String,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "entered_at", nullable = false)
    var enteredAt: OffsetDateTime,
    @TimeZoneStorage(TimeZoneStorageType.NATIVE)
    @Column(name = "exited_at", nullable = true)
    var exitedAt: OffsetDateTime?,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "manager_id", nullable = false)
    var manager: Manager,
    @Id
    @SequenceGenerator(
        name = "deal_stage_history_ids",
        sequenceName = "stroypartner.deal_stage_history_stage_event_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "deal_stage_history_ids")
    @Column(name = "stage_event_id")
    var id: Long? = null,
)
