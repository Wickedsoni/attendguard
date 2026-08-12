package com.wickedsoni.attendguard.core

import com.wickedsoni.attendguard.model.Eligibility

/**
 * REQ-04. Eligibility bands, evaluated against the course threshold:
 *   percentage >= threshold                 -> ELIGIBLE
 *   threshold - 5 <= percentage < threshold -> AT_RISK
 *   percentage < threshold - 5              -> DEBARRED
 *   no class held                           -> UNKNOWN
 */
object EligibilityEvaluator {

    const val RISK_BAND = 5.0

    fun evaluate(percentage: Double?, threshold: Double): Eligibility = when {
        percentage == null -> Eligibility.UNKNOWN
        percentage >= threshold -> Eligibility.ELIGIBLE
        percentage >= threshold - RISK_BAND -> Eligibility.AT_RISK
        else -> Eligibility.DEBARRED
    }
}
