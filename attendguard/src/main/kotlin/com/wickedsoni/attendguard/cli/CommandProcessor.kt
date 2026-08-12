package com.wickedsoni.attendguard.cli

import com.wickedsoni.attendguard.core.Advice
import com.wickedsoni.attendguard.core.AttendanceCalculator
import com.wickedsoni.attendguard.model.Course
import com.wickedsoni.attendguard.service.AttendanceService
import com.wickedsoni.attendguard.service.OpResult

/**
 * Translates one line of user input into one deterministic block of output.
 * Every successful command starts with "OK:", every rejected one with "ERROR:".
 */
class CommandProcessor(private val service: AttendanceService) {

    object Exit

    fun handle(line: String): Any {
        val input = line.trim()
        if (input.isEmpty()) return ""

        val parts = input.split(Regex("\\s+"))
        return when (parts[0].lowercase()) {
            "add-course" -> addCourse(parts.drop(1))
            "list-courses" -> listCourses()
            "remove-course" -> removeCourse(parts.drop(1))
            "mark" -> mark(parts.drop(1))
            "status" -> status(parts.drop(1))
            "advise" -> advise(parts.drop(1))
            "report" -> report()
            "export" -> export(parts.drop(1))
            "help" -> HELP
            "exit", "quit" -> Exit
            else -> "ERROR: Unknown command '${parts[0]}'. Type 'help' for the command list."
        }
    }

    // add-course <CODE> <Name words...> [--threshold=NN]
    private fun addCourse(args: List<String>): String {
        if (args.size < 2) return "ERROR: Usage: add-course <CODE> <Name> [--threshold=75]"

        val thresholdArg = args.lastOrNull { it.startsWith("--threshold=") }
        val threshold = if (thresholdArg == null) {
            Course.DEFAULT_THRESHOLD
        } else {
            thresholdArg.removePrefix("--threshold=").toDoubleOrNull()
                ?: return "ERROR: Threshold must be a number, e.g. --threshold=80"
        }

        val name = args.drop(1).filterNot { it.startsWith("--threshold=") }.joinToString(" ")
        if (name.isBlank()) return "ERROR: Course name cannot be empty."

        return when (val r = service.addCourse(args[0], name, threshold)) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> "OK: Added ${r.value.code} - ${r.value.name} " +
                "(threshold ${AttendanceCalculator.format(r.value.threshold)})"
        }
    }

    private fun listCourses(): String {
        val courses = service.listCourses()
        if (courses.isEmpty()) return "No course registered yet. Use 'add-course' to begin."
        return buildString {
            appendLine("CODE      NAME                           THRESHOLD")
            appendLine("-".repeat(56))
            courses.forEach {
                appendLine(
                    it.code.padEnd(10) + it.name.take(30).padEnd(31) +
                        AttendanceCalculator.format(it.threshold)
                )
            }
            append("${courses.size} course(s).")
        }
    }

    private fun removeCourse(args: List<String>): String {
        if (args.size != 1) return "ERROR: Usage: remove-course <CODE>"
        return when (val r = service.removeCourse(args[0])) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> "OK: Removed ${args[0].uppercase()} and ${r.value} attendance record(s)."
        }
    }

    private fun mark(args: List<String>): String {
        if (args.size != 3) return "ERROR: Usage: mark <CODE> <yyyy-MM-dd> <P|A|C>"
        return when (val r = service.mark(args[0], args[1], args[2])) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> "OK: Marked ${r.value.courseCode} on ${r.value.date} as ${r.value.status}"
        }
    }

    private fun status(args: List<String>): String {
        if (args.size != 1) return "ERROR: Usage: status <CODE>"
        return when (val r = service.summary(args[0])) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> {
                val s = r.value
                buildString {
                    appendLine("${s.course.code} - ${s.course.name}")
                    appendLine("Present   : ${s.present}")
                    appendLine("Absent    : ${s.absent}")
                    appendLine("Cancelled : ${s.cancelled} (not counted)")
                    appendLine("Held      : ${s.held}")
                    appendLine("Attendance: ${AttendanceCalculator.format(s.percentage)}")
                    appendLine("Threshold : ${AttendanceCalculator.format(s.course.threshold)}")
                    append("Status    : ${s.eligibility}")
                }
            }
        }
    }

    private fun advise(args: List<String>): String {
        if (args.size != 1) return "ERROR: Usage: advise <CODE>"
        return when (val r = service.advise(args[0])) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> {
                val (s, advice) = r.value
                val headline = "${s.course.code}: ${AttendanceCalculator.format(s.percentage)} " +
                    "(${s.present}/${s.held}) - ${s.eligibility}"
                val detail = when (advice) {
                    is Advice.CanSkip -> when (advice.classes) {
                        0 -> "You cannot skip any class right now without dropping below ${AttendanceCalculator.format(s.course.threshold)}."
                        1 -> "You can skip 1 more class and stay eligible."
                        else -> "You can skip ${advice.classes} more classes and stay eligible."
                    }
                    is Advice.MustAttend ->
                        "Attend the next ${advice.classes} class(es) without a break to reach ${AttendanceCalculator.format(s.course.threshold)}."
                    Advice.NoData -> "No class held yet, so no advice can be given."
                    Advice.Unrecoverable ->
                        "Threshold is 100%, so a missed class cannot be recovered."
                }
                "$headline\n$detail"
            }
        }
    }

    private fun report(): String {
        val summaries = service.allSummaries()
        if (summaries.isEmpty()) return "No course registered yet. Use 'add-course' to begin."

        val totalPresent = summaries.sumOf { it.present }
        val totalHeld = summaries.sumOf { it.held }
        val overall = AttendanceCalculator.percentage(totalPresent, totalHeld)

        return buildString {
            appendLine("ATTENDANCE REPORT")
            appendLine("=".repeat(66))
            appendLine("CODE      PRESENT  ABSENT  HELD   PERCENT   STATUS")
            appendLine("-".repeat(66))
            summaries.forEach { s ->
                appendLine(
                    s.course.code.padEnd(10) +
                        s.present.toString().padEnd(9) +
                        s.absent.toString().padEnd(8) +
                        s.held.toString().padEnd(7) +
                        AttendanceCalculator.format(s.percentage).padEnd(10) +
                        s.eligibility
                )
            }
            appendLine("-".repeat(66))
            appendLine("OVERALL   $totalPresent present / $totalHeld held = ${AttendanceCalculator.format(overall)}")
            val atRisk = summaries.count { it.eligibility.name != "ELIGIBLE" && it.eligibility.name != "UNKNOWN" }
            append("$atRisk course(s) below the required threshold.")
        }
    }

    private fun export(args: List<String>): String {
        if (args.size != 1) return "ERROR: Usage: export <file-path>"
        return when (val r = service.export(args[0])) {
            is OpResult.Err -> "ERROR: ${r.message}"
            is OpResult.Ok -> "OK: Report exported to ${r.value}"
        }
    }

    companion object {
        val HELP = """
            AttendGuard commands
            --------------------
            add-course <CODE> <Name> [--threshold=75]   Register a course
            list-courses                                Show every registered course
            remove-course <CODE>                        Delete a course and its records
            mark <CODE> <yyyy-MM-dd> <P|A|C>            Record one class (Present/Absent/Cancelled)
            status <CODE>                               Attendance percentage and eligibility
            advise <CODE>                               How many classes you may skip or must attend
            report                                      Summary table for every course
            export <file-path>                          Write the report as CSV
            help                                        Show this text
            exit                                        Save and quit
        """.trimIndent()
    }
}
