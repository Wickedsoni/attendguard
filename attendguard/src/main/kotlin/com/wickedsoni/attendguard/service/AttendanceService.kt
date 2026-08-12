package com.wickedsoni.attendguard.service

import com.wickedsoni.attendguard.core.Advice
import com.wickedsoni.attendguard.core.AttendanceCalculator
import com.wickedsoni.attendguard.core.BunkAdvisor
import com.wickedsoni.attendguard.core.EligibilityEvaluator
import com.wickedsoni.attendguard.data.CsvStore
import com.wickedsoni.attendguard.model.AttendanceSummary
import com.wickedsoni.attendguard.model.Course
import com.wickedsoni.attendguard.model.Session
import com.wickedsoni.attendguard.model.SessionStatus
import java.io.File
import java.time.LocalDate

/** Every operation returns either Ok(value) or Err(message) - no exceptions escape the service. */
sealed interface OpResult<out T> {
    data class Ok<T>(val value: T) : OpResult<T>
    data class Err(val message: String) : OpResult<Nothing>
}

class AttendanceService(
    private val store: CsvStore,
    private val today: () -> LocalDate = { LocalDate.now() }
) {
    private val courses = linkedMapOf<String, Course>()
    private val sessions = mutableListOf<Session>()

    init {
        val snapshot = store.load()
        snapshot.courses.forEach { courses[it.code] = it }
        sessions += snapshot.sessions
    }

    // ---------- REQ-01: course management ----------

    fun addCourse(rawCode: String, name: String, threshold: Double): OpResult<Course> {
        val code = rawCode.uppercase()
        if (!Course.isValidCode(code)) {
            return OpResult.Err("Invalid course code '$rawCode'. Use 4-8 letters or digits.")
        }
        if (name.isBlank()) return OpResult.Err("Course name cannot be empty.")
        if (!Course.isValidThreshold(threshold)) {
            return OpResult.Err("Invalid threshold '$threshold'. Must be greater than 0 and at most 100.")
        }
        if (courses.containsKey(code)) return OpResult.Err("Course $code already exists.")

        val course = Course(code, name.trim(), threshold)
        courses[code] = course
        persist()
        return OpResult.Ok(course)
    }

    fun removeCourse(rawCode: String): OpResult<Int> {
        val code = rawCode.uppercase()
        courses.remove(code) ?: return OpResult.Err("Course $code not found.")
        val removed = sessions.count { it.courseCode == code }
        sessions.removeAll { it.courseCode == code }
        persist()
        return OpResult.Ok(removed)
    }

    fun listCourses(): List<Course> = courses.values.sortedBy { it.code }

    // ---------- REQ-02: attendance marking ----------

    fun mark(rawCode: String, rawDate: String, rawStatus: String): OpResult<Session> {
        val code = rawCode.uppercase()
        val course = courses[code] ?: return OpResult.Err("Course $code not found.")

        val date = runCatching { LocalDate.parse(rawDate) }.getOrNull()
            ?: return OpResult.Err("Invalid date '$rawDate'. Expected format yyyy-MM-dd.")
        if (date.isAfter(today())) return OpResult.Err("Cannot mark attendance for a future date.")

        val status = SessionStatus.parse(rawStatus)
            ?: return OpResult.Err("Invalid status '$rawStatus'. Use P, A or C.")

        if (sessions.any { it.courseCode == code && it.date == date }) {
            return OpResult.Err("${course.code} is already marked for $date.")
        }

        val session = Session(code, date, status)
        sessions += session
        persist()
        return OpResult.Ok(session)
    }

    fun sessionsFor(code: String): List<Session> =
        sessions.filter { it.courseCode == code.uppercase() }.sortedBy { it.date }

    // ---------- REQ-03 + REQ-04: percentage and eligibility ----------

    fun summary(rawCode: String): OpResult<AttendanceSummary> {
        val code = rawCode.uppercase()
        val course = courses[code] ?: return OpResult.Err("Course $code not found.")
        return OpResult.Ok(summaryOf(course))
    }

    fun allSummaries(): List<AttendanceSummary> = listCourses().map { summaryOf(it) }

    private fun summaryOf(course: Course): AttendanceSummary {
        val own = sessions.filter { it.courseCode == course.code }
        val present = own.count { it.status == SessionStatus.PRESENT }
        val absent = own.count { it.status == SessionStatus.ABSENT }
        val cancelled = own.count { it.status == SessionStatus.CANCELLED }
        val percentage = AttendanceCalculator.percentage(present, present + absent)
        return AttendanceSummary(
            course = course,
            present = present,
            absent = absent,
            cancelled = cancelled,
            eligibility = EligibilityEvaluator.evaluate(percentage, course.threshold),
            percentage = percentage
        )
    }

    // ---------- REQ-05: advice ----------

    fun advise(rawCode: String): OpResult<Pair<AttendanceSummary, Advice>> {
        return when (val result = summary(rawCode)) {
            is OpResult.Err -> result
            is OpResult.Ok -> {
                val s = result.value
                OpResult.Ok(s to BunkAdvisor.advise(s.present, s.held, s.course.threshold))
            }
        }
    }

    // ---------- REQ-06: persistence and export ----------

    fun export(path: String): OpResult<String> {
        if (courses.isEmpty()) return OpResult.Err("Nothing to export: no course registered.")
        val target = File(path)
        return runCatching {
            target.parentFile?.mkdirs()
            val text = buildString {
                appendLine("Course Code,Course Name,Present,Absent,Cancelled,Held,Percentage,Status")
                allSummaries().forEach { s ->
                    appendLine(
                        listOf(
                            s.course.code,
                            s.course.name,
                            s.present,
                            s.absent,
                            s.cancelled,
                            s.held,
                            AttendanceCalculator.format(s.percentage),
                            s.eligibility
                        ).joinToString(",")
                    )
                }
            }
            target.writeText(text)
            OpResult.Ok(target.absolutePath) as OpResult<String>
        }.getOrElse { OpResult.Err("Could not write to '$path': ${it.message}") }
    }

    fun dataFilePath(): String = store.path()

    private fun persist() = store.save(courses.values, sessions)
}
