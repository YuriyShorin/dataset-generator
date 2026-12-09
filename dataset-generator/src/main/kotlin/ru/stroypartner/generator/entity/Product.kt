package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.SequenceGenerator
import jakarta.persistence.Table

@Entity
@Table(name = "products")
class Product(
    @Column(name = "product_name", nullable = false, columnDefinition = "text")
    var productName: String,
    @Column(name = "category", nullable = false, length = 32)
    var category: String,
    @Column(name = "unit", nullable = false, length = 24)
    var unit: String,
    @Id
    @SequenceGenerator(name = "products_ids", sequenceName = "stroypartner.products_product_id_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "products_ids")
    @Column(name = "product_id")
    var id: Long? = null,
)
