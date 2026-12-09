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
@Table(name = "sales")
class Sale(
    @Column(name = "shipment_id", nullable = false)
    var shipmentId: Long,
    @Column(name = "order_id", nullable = false)
    var orderId: Long,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deal_id", nullable = false)
    var deal: Deal,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    var client: Client,
    @Column(name = "order_date", nullable = false)
    var orderDate: LocalDate,
    @Column(name = "shipment_date", nullable = false)
    var shipmentDate: LocalDate,
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    var product: Product,
    @Column(name = "quantity", nullable = false, precision = 18, scale = 3)
    var quantity: BigDecimal,
    @Column(name = "unit_price_before_discount", nullable = false, precision = 18, scale = 2)
    var unitPriceBeforeDiscount: BigDecimal,
    @Column(name = "discount_amount", nullable = false, precision = 18, scale = 2)
    var discountAmount: BigDecimal,
    @Column(name = "revenue", nullable = false, precision = 18, scale = 2)
    var revenue: BigDecimal,
    @Column(name = "cost", nullable = false, precision = 18, scale = 2)
    var cost: BigDecimal,
    @Id
    @SequenceGenerator(name = "sales_ids", sequenceName = "stroypartner.sales_sale_line_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sales_ids")
    @Column(name = "sale_line_id")
    var id: Long? = null,
)
