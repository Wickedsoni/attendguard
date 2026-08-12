package com.wickedsoni.attendguard

import com.wickedsoni.attendguard.core.Advice
import com.wickedsoni.attendguard.core.AttendanceCalculator
import com.wickedsoni.attendguard.core.BunkAdvisor
import com.wickedsoni.attendguard.core.EligibilityEvaluator
import com.wickedsoni.attendguard.model.Eligibility
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

/** Automated checks for REQ-03, REQ-04 and REQ-05. */
class CoreTest {

    // ---- REQ-03 ----

    @Test
    @DisplayName("REQ-03: percentage is present/held rounded to 2 decimals")
    fun percentageIsRoundedHalfUp() {
        assertEquals(66.67, AttendanceCalculator.percentage(2, 3))
        assertEquals(75.0, AttendanceCalculator.percentage(15, 20))
        assertEquals(100.0, AttendanceCalculator.percentage(4, 4))
    }

    @Test
    @DisplayName("REQ-03: no class held yields no percentage")
    fun percentageIsNullWhenNothingHeld() {
        assertNull(AttendanceCalculator.percentage(0, 0))
        assertEquals("N/A", AttendanceCalculator.format(null))
    }

    // ---- REQ-04 ----

    @Test
    @DisplayName("REQ-04: exactly at the threshold is ELIGIBLE")
    fun thresholdBoundaryIsEligible() {
        assertEquals(Eligibility.ELIGIBLE, EligibilityEvaluator.evaluate(75.0, 75.0))
        assertEquals(Eligibility.AT_RISK, EligibilityEvaluator.evaluate(74.99, 75.0))
    }

    @Test
    @DisplayName("REQ-04: the risk band is 5 points wide")
    fun riskBandBoundaries() {
        assertEquals(Eligibility.AT_RISK, EligibilityEvaluator.evaluate(70.0, 75.0))
        assertEquals(Eligibility.DEBARRED, EligibilityEvaluator.evaluate(69.99, 75.0))
        assertEquals(Eligibility.UNKNOWN, EligibilityEvaluator.evaluate(null, 75.0))
    }

    // ---- REQ-05 ----

    @Test
    @DisplayName("REQ-05: skippable count keeps the student at or above the threshold")
    fun skippableCount() {
        assertEquals(Advice.CanSkip(1), BunkAdvisor.advise(present = 16, held = 20, threshold = 75.0))
        assertEquals(Advice.CanSkip(0), BunkAdvisor.advise(present = 15, held = 20, threshold = 75.0))
    }

    @Test
    @DisplayName("REQ-05: recovery count reaches the threshold exactly")
    fun recoveryCount() {
        val advice = BunkAdvisor.advise(present = 12, held = 20, threshold = 75.0)
        assertEquals(Advice.MustAttend(12), advice)
        // 24 present out of 32 held is exactly 75%
        assertEquals(75.0, AttendanceCalculator.percentage(24, 32))
    }

    @Test
    @DisplayName("REQ-05: no advice before the first class")
    fun noDataAdvice() {
        assertEquals(Advice.NoData, BunkAdvisor.advise(0, 0, 75.0))
    }

    @Test
    @DisplayName("REQ-05: a 100% requirement cannot be recovered")
    fun unrecoverableAdvice() {
        assertEquals(Advice.Unrecoverable, BunkAdvisor.advise(present = 9, held = 10, threshold = 100.0))
    }
}
