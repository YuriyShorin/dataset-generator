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
@Table(name = "clients")
class Client(
    @Column(name = "client_name", nullable = false, columnDefinition = "text")
    var clientName: String,
    @Column(name = "client_type", nullable = false, length = 32)
    var clientType: String,
    @Column(name = "sales_channel", nullable = false, length = 32)
    var salesChannel: String,
    @Column(name = "region", nullable = false, columnDefinition = "text")
    var region: String,
    @Column(name = "start_date", nullable = false)
    var startDate: LocalDate,
    @Id
    @SequenceGenerator(name = "clients_ids", sequenceName = "stroypartner.clients_client_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "clients_ids")
    @Column(name = "client_id")
    var id: Long? = null,
)
