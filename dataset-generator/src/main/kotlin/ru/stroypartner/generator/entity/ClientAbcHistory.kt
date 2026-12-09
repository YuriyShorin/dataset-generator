package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.math.BigDecimal

@Entity
@Table(name = "client_abc_history")
class ClientAbcHistory(
    @EmbeddedId
    var key: ClientAbcHistoryId,
    @Column(name = "revenue_12m", nullable = false, precision = 18, scale = 2)
    var revenue: BigDecimal,
    @Column(name = "abc_class", nullable = false, length = 1)
    var abc: String,
) : NewEntity<ClientAbcHistoryId>() {
    override fun getId(): ClientAbcHistoryId = key
}
