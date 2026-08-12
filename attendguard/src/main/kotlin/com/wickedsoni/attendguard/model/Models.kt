package com.wickedsoni.attendguard.model

import java.time.LocalDate

/** How a single class meeting was recorded. CANCELLED classes are never counted as held. */
enum class SessionStatus {
    PRESENT, ABSENT, CANCELLED;

    companion object {
        fun parse(raw: String): SessionStatus? = when (raw.uppercase()) {
            "P", "PRESENT" -> PRESENT
            "A", "ABSENT" -> ABSENT
            "C", "CANCELLED", "CANCELED" -> CANCELLED
            else -> null
        }
    }
}

data class Course(
    val code: String,
    val name: String,
    val threshold: Double = DEFAULT_THRESHOLD
) {
    companion object {
        const val DEFAULT_THRESHOLD = 75.0
        private val CODE_PATTERN = Regex("^[A-Z0-9]{4,8}$")

        /** Codes are normalised to upper case: 4-8 alphanumeric characters. */
        fun isValidCode(code: String) = CODE_PATTERN.matches(code)

        fun isValidThreshold(t: Double) = t > 0.0 && t <= 100.0
    }
}

data class Session(
    val courseCode: String,
    val date: LocalDate,
    val status: SessionStatus
)

enum class Eligibility { ELIGIBLE, AT_RISK, DEBARRED, UNKNOWN }

data class AttendanceSummary(
    val course: Course,
    val present: Int,
    val absent: Int,
    val cancelled: Int,
    val eligibility: Eligibility,
    val percentage: Double?
) {
    val held: Int get() = present + absent
}
