package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "generator_runs")
class GeneratorRun(
    @Column(nullable = false)
    var seed: Int,
    @Column(nullable = false, columnDefinition = "text")
    var configuration: String,
    @Column(name = "generator_version", nullable = false, length = 32)
    var version: String,
    @Column(name = "period_start", nullable = false)
    var start: LocalDate,
    @Column(name = "period_end", nullable = false)
    var end: LocalDate,
    @Column(name = "cutoff_date", nullable = false)
    var cutoff: LocalDate,
    @Column(name = "record_counts", nullable = false, columnDefinition = "text")
    var counts: String,
    @Column(nullable = false, length = 16)
    var status: String = "completed",
    @Id
    @SequenceGenerator(name = "generator_runs_ids", sequenceName = "stroypartner.generator_runs_run_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "generator_runs_ids")
    @Column(name = "run_id")
    var id: Long? = null,
)
