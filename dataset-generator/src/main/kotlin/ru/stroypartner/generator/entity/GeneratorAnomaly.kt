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
import java.math.BigDecimal
import java.time.LocalDate

@Entity
@Table(name = "generator_anomalies")
class GeneratorAnomaly(
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    var run: GeneratorRun,
    @Column(name = "anomaly_type", nullable = false, length = 32)
    var type: String,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    var client: Client?,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id")
    var transfer: ClientTransfer?,
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    var manager: Manager?,
    @Column(name = "period_start", nullable = false)
    var start: LocalDate,
    @Column(name = "period_end", nullable = false)
    var end: LocalDate,
    @Column(nullable = false, precision = 8, scale = 3)
    var strength: BigDecimal,
    @Column(nullable = false, columnDefinition = "text")
    var parameters: String,
    @Column(name = "observed_result", nullable = false, columnDefinition = "text")
    var observed: String,
    @Id
    @SequenceGenerator(
        name = "generator_anomalies_ids",
        sequenceName = "stroypartner.generator_anomalies_anomaly_id_seq",
        allocationSize = 1,
    )
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "generator_anomalies_ids")
    @Column(name = "anomaly_id")
    var id: Long? = null,
)
