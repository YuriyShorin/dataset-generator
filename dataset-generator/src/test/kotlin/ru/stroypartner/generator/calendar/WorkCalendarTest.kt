package ru.stroypartner.generator.calendar

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.stroypartner.generator.calendar.WorkCalendar
import java.time.LocalDate

class WorkCalendarTest {
    @Test
    fun `calendar includes transferred weekends and federal holidays`() {
        assertTrue(WorkCalendar.isWorkday(LocalDate.parse("2024-04-27")))
        assertFalse(WorkCalendar.isWorkday(LocalDate.parse("2024-04-29")))
        assertTrue(WorkCalendar.isWorkday(LocalDate.parse("2025-11-01")))
        assertFalse(WorkCalendar.isWorkday(LocalDate.parse("2025-11-03")))
        assertEquals(LocalDate.parse("2025-01-10"), WorkCalendar.add(LocalDate.parse("2024-12-28"), 2))
    }
}
