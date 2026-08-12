package com.wickedsoni.attendguard

import com.wickedsoni.attendguard.data.CsvStore
import com.wickedsoni.attendguard.model.Eligibility
import com.wickedsoni.attendguard.service.AttendanceService
import com.wickedsoni.attendguard.service.OpResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

/** Automated checks for REQ-01, REQ-02 and REQ-06. */
class ServiceTest {

    @TempDir
    lateinit var tempDir: File

    private val fixedToday = LocalDate.of(2026, 8, 10)

    private fun newService(file: File = File(tempDir, "data.csv")) =
        AttendanceService(CsvStore(file)) { fixedToday }

    // ---- REQ-01 ----

    @Test
    @DisplayName("REQ-01: duplicate course codes are rejected")
    fun duplicateCourseRejected() {
        val service = newService()
        assertTrue(service.addCourse("CS101", "Software Testing", 75.0) is OpResult.Ok)
        val second = service.addCourse("cs101", "Something Else", 75.0)
        assertTrue(second is OpResult.Err)
        assertEquals(1, service.listCourses().size)
    }

    @Test
    @DisplayName("REQ-01: malformed course codes are rejected")
    fun malformedCodeRejected() {
        val service = newService()
        assertTrue(service.addCourse("C1", "Too Short", 75.0) is OpResult.Err)
        assertTrue(service.addCourse("CS101", "  ", 75.0) is OpResult.Err)
        assertTrue(service.addCourse("CS101", "Bad Threshold", 0.0) is OpResult.Err)
    }

    // ---- REQ-02 ----

    @Test
    @DisplayName("REQ-02: a future date cannot be marked")
    fun futureDateRejected() {
        val service = newService()
        service.addCourse("CS101", "Software Testing", 75.0)
        val result = service.mark("CS101", fixedToday.plusDays(1).toString(), "P")
        assertTrue(result is OpResult.Err)
    }

    @Test
    @DisplayName("REQ-02: the same date cannot be marked twice")
    fun duplicateDateRejected() {
        val service = newService()
        service.addCourse("CS101", "Software Testing", 75.0)
        assertTrue(service.mark("CS101", "2026-08-01", "P") is OpResult.Ok)
        assertTrue(service.mark("CS101", "2026-08-01", "A") is OpResult.Err)
        assertEquals(1, service.sessionsFor("CS101").size)
    }

    @Test
    @DisplayName("REQ-02 + REQ-03: cancelled classes are excluded from held")
    fun cancelledExcluded() {
        val service = newService()
        service.addCourse("CS101", "Software Testing", 75.0)
        service.mark("CS101", "2026-08-01", "P")
        service.mark("CS101", "2026-08-02", "A")
        service.mark("CS101", "2026-08-03", "C")

        val summary = (service.summary("CS101") as OpResult.Ok).value
        assertEquals(2, summary.held)
        assertEquals(1, summary.cancelled)
        assertEquals(50.0, summary.percentage)
        assertEquals(Eligibility.DEBARRED, summary.eligibility)
    }

    // ---- REQ-06 ----

    @Test
    @DisplayName("REQ-06: data survives a restart")
    fun dataIsPersisted() {
        val file = File(tempDir, "persist.csv")
        val first = newService(file)
        first.addCourse("CS101", "Software Testing", 75.0)
        first.mark("CS101", "2026-08-01", "P")

        val reopened = newService(file)
        assertEquals(1, reopened.listCourses().size)
        assertEquals(1, reopened.sessionsFor("CS101").size)
    }

    @Test
    @DisplayName("REQ-06: export writes one CSV row per course")
    fun exportWritesReport() {
        val service = newService()
        service.addCourse("CS101", "Software Testing", 75.0)
        service.addCourse("CS102", "Compiler Design", 80.0)
        service.mark("CS101", "2026-08-01", "P")

        val target = File(tempDir, "out/report.csv")
        assertTrue(service.export(target.path) is OpResult.Ok)
        val lines = target.readLines().filter { it.isNotBlank() }
        assertEquals(3, lines.size) // header + 2 courses
        assertTrue(lines[0].startsWith("Course Code"))
    }

    @Test
    @DisplayName("REQ-06: a corrupt line is skipped instead of crashing the app")
    fun corruptRecordIsSkipped() {
        val file = File(tempDir, "corrupt.csv")
        file.writeText(
            """
            COURSE,CS101,Software Testing,75.0
            SESSION,CS101,not-a-date,PRESENT
            SESSION,CS101,2026-08-01,PRESENT
            """.trimIndent()
        )
        val service = newService(file)
        assertEquals(1, service.listCourses().size)
        assertEquals(1, service.sessionsFor("CS101").size)
    }
}
