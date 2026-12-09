package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import java.io.Serializable
import java.time.LocalDate

@Embeddable
data class ClientAbcHistoryId(
    @Column(name = "client_id")
    var clientId: Long = 0,
    @Column(name = "calculation_date")
    var date: LocalDate = LocalDate.MIN,
) : Serializable
