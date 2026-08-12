package com.wickedsoni.attendguard.core

import kotlin.math.ceil
import kotlin.math.floor

/** REQ-05. What the student can afford to skip, or must attend to recover. */
sealed interface Advice {
    /** At or above threshold: may skip this many further classes and stay eligible. */
    data class CanSkip(val classes: Int) : Advice

    /** Below threshold: must attend this many consecutive classes to reach the threshold. */
    data class MustAttend(val classes: Int) : Advice

    /** No class held yet, so no advice can be given. */
    object NoData : Advice

    /** Threshold is 100% and at least one class was missed: mathematically unrecoverable. */
    object Unrecoverable : Advice
}

object BunkAdvisor {

    private const val EPSILON = 1e-9

    fun advise(present: Int, held: Int, threshold: Double): Advice {
        require(present >= 0 && held >= 0) { "counts cannot be negative" }
        require(present <= held) { "present cannot exceed held" }
        if (held == 0) return Advice.NoData

        val current = present * 100.0 / held

        if (current + EPSILON >= threshold) {
            // Largest k where present * 100 >= threshold * (held + k)
            val k = floor(present * 100.0 / threshold + EPSILON).toInt() - held
            return Advice.CanSkip(maxOf(k, 0))
        }

        if (threshold >= 100.0) return Advice.Unrecoverable

        // Smallest n where (present + n) * 100 >= threshold * (held + n)
        val n = ceil((threshold * held - 100.0 * present) / (100.0 - threshold) - EPSILON).toInt()
        return Advice.MustAttend(maxOf(n, 0))
    }
}
