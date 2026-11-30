package com.example

import com.example.ui.components.MatchCalendarHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MatchCalendarHelperTest {

    @Test
    fun parsesAndFormatsRussianDateLabels() {
        val date = LocalDate.of(2026, 11, 30)
        val formatted = MatchCalendarHelper.formatDateLabel(date)
        assertEquals("30.11.2026", formatted)
        assertEquals(date, MatchCalendarHelper.parseDateLabel(formatted))
        assertNull(MatchCalendarHelper.parseDateLabel("invalid"))
        assertNull(MatchCalendarHelper.parseDateLabel(null))
    }

    @Test
    fun buildsMondayFirstMonthGrid() {
        // November 2026 starts on Sunday (DayOfWeek = 7 -> 6 leading blanks) and has 30 days
        val cells = MatchCalendarHelper.buildMonthCells(YearMonth.of(2026, 11))
        assertEquals(0, cells.size % 7)
        assertEquals(6, cells.takeWhile { it == null }.size)
        assertEquals(LocalDate.of(2026, 11, 1), cells[6])
        assertEquals(LocalDate.of(2026, 11, 30), cells.filterNotNull().last())
        assertEquals(30, cells.filterNotNull().size)
    }

    @Test
    fun formatsMonthYearAndWeekdayInRussian() {
        assertEquals("Ноябрь 2026", MatchCalendarHelper.fullMonthYearRu(YearMonth.of(2026, 11)))
        assertEquals("Пн", MatchCalendarHelper.shortWeekdayRu(LocalDate.of(2026, 11, 30)))
        assertEquals("ноя", MatchCalendarHelper.shortMonthRu(LocalDate.of(2026, 11, 30).month))
    }
}
