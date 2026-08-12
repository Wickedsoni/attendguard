package com.wickedsoni.attendguard.core

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * REQ-03. Attendance percentage = present / held * 100, where held excludes CANCELLED classes.
 * Rounded to 2 decimal places, HALF_UP. Returns null when no class has been held.
 */
object AttendanceCalculator {

    fun percentage(present: Int, held: Int): Double? {
        require(present >= 0 && held >= 0) { "counts cannot be negative" }
        require(present <= held) { "present cannot exceed held" }
        if (held == 0) return null
        return BigDecimal(present * 100)
            .divide(BigDecimal(held), 2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun format(percentage: Double?): String =
        percentage?.let { String.format("%.2f%%", it) } ?: "N/A"
}
