package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.Sale

interface SaleRepository : JpaRepository<Sale, Long>
