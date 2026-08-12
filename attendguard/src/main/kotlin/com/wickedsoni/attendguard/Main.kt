package com.wickedsoni.attendguard

import com.wickedsoni.attendguard.cli.CommandProcessor
import com.wickedsoni.attendguard.data.CsvStore
import com.wickedsoni.attendguard.service.AttendanceService
import java.io.File

/**
 * AttendGuard - attendance eligibility tracker.
 * Data file can be overridden with the first argument, e.g. `run --args="mydata.csv"`.
 */
fun main(args: Array<String>) {
    val dataFile = File(args.firstOrNull() ?: "attendance-data.csv")
    val service = AttendanceService(CsvStore(dataFile))
    val processor = CommandProcessor(service)

    println("AttendGuard 1.0.0  |  data file: ${service.dataFilePath()}")
    println("Type 'help' for commands, 'exit' to quit.")

    while (true) {
        print("> ")
        val line = readlnOrNull() ?: break
        when (val output = processor.handle(line)) {
            is CommandProcessor.Exit -> {
                println("Saved. Goodbye.")
                return
            }
            else -> {
                val text = output.toString()
                if (text.isNotEmpty()) println(text)
            }
        }
    }
    println("Saved. Goodbye.")
}
