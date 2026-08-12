package com.wickedsoni.attendguard.data

import com.wickedsoni.attendguard.model.Course
import com.wickedsoni.attendguard.model.Session
import com.wickedsoni.attendguard.model.SessionStatus
import java.io.File
import java.time.LocalDate

/**
 * REQ-06. Flat-file persistence. One line per record so the file stays human-readable
 * and can be inspected during manual testing.
 *
 *   COURSE,<code>,<name>,<threshold>
 *   SESSION,<code>,<yyyy-MM-dd>,<status>
 */
class CsvStore(private val file: File) {

    data class Snapshot(val courses: List<Course>, val sessions: List<Session>)

    fun load(): Snapshot {
        if (!file.exists()) return Snapshot(emptyList(), emptyList())

        val courses = mutableListOf<Course>()
        val sessions = mutableListOf<Session>()

        file.readLines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val parts = line.split(",")
            runCatching {
                when (parts[0]) {
                    "COURSE" -> courses += Course(parts[1], parts[2], parts[3].toDouble())
                    "SESSION" -> sessions += Session(
                        parts[1],
                        LocalDate.parse(parts[2]),
                        SessionStatus.valueOf(parts[3])
                    )
                    else -> Unit
                }
            }.onFailure {
                System.err.println("WARN: skipping corrupt record at line ${index + 1}")
            }
        }
        return Snapshot(courses, sessions)
    }

    fun save(courses: Collection<Course>, sessions: Collection<Session>) {
        file.parentFile?.mkdirs()
        val text = buildString {
            appendLine("# AttendGuard data file - do not edit while the app is running")
            courses.sortedBy { it.code }.forEach {
                appendLine("COURSE,${it.code},${it.name},${it.threshold}")
            }
            sessions.sortedWith(compareBy({ it.courseCode }, { it.date })).forEach {
                appendLine("SESSION,${it.courseCode},${it.date},${it.status}")
            }
        }
        file.writeText(text)
    }

    fun path(): String = file.absolutePath
}
