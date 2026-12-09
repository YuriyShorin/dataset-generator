package ru.stroypartner.generator.repository

import org.springframework.data.jpa.repository.JpaRepository
import ru.stroypartner.generator.entity.CalendarDay
import java.time.LocalDate

interface CalendarDayRepository : JpaRepository<CalendarDay, LocalDate>
