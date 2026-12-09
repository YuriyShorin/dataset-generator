package ru.stroypartner.generator.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "calendar")
class CalendarDay(
    @Id
    @Column(name = "date")
    var date: LocalDate,
    @Column(name = "year", nullable = false)
    var year: Short,
    @Column(name = "month", nullable = false)
    var month: Short,
    @Column(name = "is_workday", nullable = false)
    var workday: Boolean,
) : NewEntity<LocalDate>() {
    override fun getId(): LocalDate = date
}
