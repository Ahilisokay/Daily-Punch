package com.daily.punch.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A task as it appears on the wire. */
data class CsvTask(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val startDate: LocalDate,
    val sortOrder: Int,
)

/** A single punched day on the wire. Missed days carry no timestamp and are derived. */
data class CsvEntry(
    val taskId: Long,
    val epochDay: Long,
    val timestampMillis: Long,
)

/**
 * Parsed sync document. [sourceVersion] is 2 for the current format and 1 for the legacy
 * single-task file, which is upgraded to a `DAILY` task and rewritten as v2 on next sync.
 */
data class PunchCsvDocument(
    val tasks: List<CsvTask>,
    val entries: List<CsvEntry>,
    val missedDays: List<Pair<Long, LocalDate>> = emptyList(),
    val sourceVersion: Int = 2,
)

/**
 * Ultra-compact CSV wire format shared with the linked SAF document.
 *
 * ```
 * V2
 * T,1,0,#FF4D00,2026-12-12,DAILY
 * E,1,2026-12-12,P,08:31:05
 * E,1,2026-12-13,M,
 * E,1,2026-12-14,P,07:05:59
 * ```
 *
 * No quoting, LF line endings, one missed row per task per missed day. Ten years of a
 * single daily task stays below 100 KB.
 */
object PunchCsvCodec {

    private const val VERSION_2 = "V2"
    private const val LEGACY_HEADER_PREFIX = "START,"
    private const val TASK_PREFIX = "T,"
    private const val ENTRY_PREFIX = "E,"
    private const val PUNCHED = "P"
    private const val MISSED = "M"

    /** Accepted history window for imported dates: 40 years back to 1 year ahead. */
    private const val EARLIEST_YEARS_BACK = 40L
    private const val LATEST_YEARS_AHEAD = 1L

    const val LEGACY_TASK_ID = 1L
    const val LEGACY_TASK_NAME = "DAILY"
    const val LEGACY_TASK_COLOR = -45824 // 0xFFFF4D00

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    /**
     * Renders every task, every punch and every missed day. Today is deliberately
     * excluded from the missed range: an unpunched today is still open, not a failure.
     */
    fun encode(
        tasks: List<CsvTask>,
        entries: List<CsvEntry>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val entriesByTask = entries.groupBy { it.taskId }
        val lastMissedEpochDay = today.toEpochDay() - 1L
        val orderedTasks = tasks.sortedWith(compareBy({ it.sortOrder }, { it.id }))

        return buildString(capacity = 4_096) {
            append(VERSION_2).append('\n')

            orderedTasks.forEach { task ->
                append(TASK_PREFIX)
                append(task.id).append(',')
                append(task.sortOrder).append(',')
                append(colorToHex(task.colorArgb)).append(',')
                append(task.startDate.format(dateFormatter)).append(',')
                append(escapeName(task.name)).append('\n')
            }

            orderedTasks.forEach { task ->
                val taskEntries = entriesByTask[task.id].orEmpty()
                val punchByDay = HashMap<Long, CsvEntry>(taskEntries.size)
                taskEntries.forEach { entry -> punchByDay[entry.epochDay] = entry }

                val startEpochDay = task.startDate.toEpochDay()
                val lastPunchEpochDay = punchByDay.keys.maxOrNull() ?: startEpochDay
                val lastEpochDay = maxOf(lastMissedEpochDay, lastPunchEpochDay)

                var epochDay = startEpochDay
                while (epochDay <= lastEpochDay) {
                    val date = LocalDate.ofEpochDay(epochDay)
                    val punch = punchByDay[epochDay]
                    when {
                        punch != null -> {
                            val time = Instant.ofEpochMilli(punch.timestampMillis)
                                .atZone(zone)
                                .toLocalTime()
                            append(ENTRY_PREFIX)
                            append(task.id).append(',')
                            append(date.format(dateFormatter)).append(',')
                            append(PUNCHED).append(',')
                            append(time.format(timeFormatter)).append('\n')
                        }

                        epochDay <= lastMissedEpochDay -> {
                            append(ENTRY_PREFIX)
                            append(task.id).append(',')
                            append(date.format(dateFormatter)).append(',')
                            append(MISSED).append(",\n")
                        }

                        else -> Unit
                    }
                    epochDay += 1L
                }
            }
        }
    }

    /**
     * Parses a v2 file, or upgrades a v1 `START` file into a single legacy `DAILY` task.
     * Returns null when the document is not a readable sync file.
     */
    fun decode(
        text: String,
        zone: ZoneId = ZoneId.systemDefault(),
    ): PunchCsvDocument? {
        val lines = text
            .removePrefix("\uFEFF")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.isEmpty()) return null

        // Malformed or hostile files can carry absurd dates. The window keeps every
        // downstream day walk (decode, encode, stats) bounded.
        val window = DateWindow(LocalDate.now(zone))

        return when {
            lines.first().equals(VERSION_2, ignoreCase = true) -> decodeV2(lines.drop(1), zone, window)
            lines.first().startsWith(LEGACY_HEADER_PREFIX, ignoreCase = true) -> {
                decodeLegacy(lines, zone, window)
            }

            else -> null
        }
    }

    private fun decodeV2(
        lines: List<String>,
        zone: ZoneId,
        window: DateWindow,
    ): PunchCsvDocument? {
        val tasks = ArrayList<CsvTask>()
        val entries = ArrayList<CsvEntry>()
        val missed = ArrayList<Pair<Long, LocalDate>>()

        lines.forEach { line ->
            when {
                line.startsWith(TASK_PREFIX, ignoreCase = true) -> {
                    val fields = line.split(',', limit = 6)
                    if (fields.size < 6) return@forEach
                    val id = fields[1].trim().toLongOrNull() ?: return@forEach
                    val sortOrder = fields[2].trim().toIntOrNull() ?: 0
                    val color = parseColor(fields[3]) ?: return@forEach
                    val startDate = parseDate(fields[4])?.let(window::clampStart) ?: return@forEach
                    val name = unescapeName(fields[5]).trim().take(24)
                    if (name.isEmpty()) return@forEach
                    tasks += CsvTask(
                        id = id,
                        name = name,
                        colorArgb = color,
                        startDate = startDate,
                        sortOrder = sortOrder,
                    )
                }

                line.startsWith(ENTRY_PREFIX, ignoreCase = true) -> {
                    val fields = line.split(',', limit = 5)
                    if (fields.size < 4) return@forEach
                    val taskId = fields[1].trim().toLongOrNull() ?: return@forEach
                    val date = parseDate(fields[2]) ?: return@forEach
                    val epochDay = date.toEpochDay()
                    if (!window.contains(epochDay)) return@forEach
                    when (fields[3].trim().uppercase()) {
                        PUNCHED -> {
                            val time = parseTime(fields.getOrNull(4).orEmpty()) ?: return@forEach
                            entries += CsvEntry(
                                taskId = taskId,
                                epochDay = epochDay,
                                timestampMillis = date.atTime(time)
                                    .atZone(zone)
                                    .toInstant()
                                    .toEpochMilli(),
                            )
                        }

                        MISSED -> missed += taskId to date
                    }
                }
            }
        }

        if (tasks.isEmpty()) return null

        val distinctTasks = tasks.distinctBy { it.id }
        val taskIds = distinctTasks.map { it.id }.toSet()

        return PunchCsvDocument(
            tasks = distinctTasks.sortedWith(compareBy({ it.sortOrder }, { it.id })),
            entries = entries
                .filter { it.taskId in taskIds }
                .distinctBy { it.taskId to it.epochDay }
                .sortedWith(compareBy({ it.taskId }, { it.epochDay })),
            missedDays = missed.sortedWith(compareBy({ it.first }, { it.second })),
            sourceVersion = 2,
        )
    }

    private fun decodeLegacy(
        lines: List<String>,
        zone: ZoneId,
        window: DateWindow,
    ): PunchCsvDocument? {
        val startDate = parseDate(lines.first().substring(LEGACY_HEADER_PREFIX.length))
            ?.let(window::clampStart)
            ?: return null
        val entries = ArrayList<CsvEntry>()
        val missed = ArrayList<Pair<Long, LocalDate>>()

        lines.drop(1).forEach { line ->
            val fields = line.split(',', limit = 3)
            if (fields.size < 2) return@forEach
            val date = parseDate(fields[0]) ?: return@forEach
            val epochDay = date.toEpochDay()
            if (!window.contains(epochDay)) return@forEach
            when (fields[1].trim().uppercase()) {
                PUNCHED -> {
                    val time = parseTime(fields.getOrNull(2).orEmpty()) ?: return@forEach
                    entries += CsvEntry(
                        taskId = LEGACY_TASK_ID,
                        epochDay = epochDay,
                        timestampMillis = date.atTime(time)
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli(),
                    )
                }

                MISSED -> missed += LEGACY_TASK_ID to date
            }
        }

        return PunchCsvDocument(
            tasks = listOf(
                CsvTask(
                    id = LEGACY_TASK_ID,
                    name = LEGACY_TASK_NAME,
                    colorArgb = LEGACY_TASK_COLOR,
                    startDate = startDate,
                    sortOrder = 0,
                ),
            ),
            entries = entries
                .distinctBy { it.epochDay }
                .sortedBy { it.epochDay },
            missedDays = missed.sortedBy { it.second },
            sourceVersion = 1,
        )
    }

    /**
     * Accepted range for imported dates. Task start dates are clamped into it; entries
     * outside it are discarded, since moving a punch to another day would invent history.
     */
    private class DateWindow(today: LocalDate) {
        private val earliestEpochDay: Long = today.minusYears(EARLIEST_YEARS_BACK).toEpochDay()
        private val latestEpochDay: Long = today.plusYears(LATEST_YEARS_AHEAD).toEpochDay()

        fun clampStart(date: LocalDate): LocalDate {
            val epochDay = date.toEpochDay()
            return when {
                epochDay < earliestEpochDay -> LocalDate.ofEpochDay(earliestEpochDay)
                epochDay > latestEpochDay -> LocalDate.ofEpochDay(latestEpochDay)
                else -> date
            }
        }

        fun contains(epochDay: Long): Boolean = epochDay in earliestEpochDay..latestEpochDay
    }

    private fun parseDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim(), dateFormatter) }.getOrNull()

    private fun parseTime(raw: String): LocalTime? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        return runCatching { LocalTime.parse(value, timeFormatter) }.getOrNull()
            ?: runCatching { LocalTime.parse(value) }.getOrNull()
    }

    private fun colorToHex(argb: Int): String =
        String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    private fun parseColor(raw: String): Int? {
        val cleaned = raw.trim().removePrefix("#")
        if (cleaned.length != 6) return null
        val rgb = cleaned.toLongOrNull(16) ?: return null
        return (0xFF000000L or rgb).toInt()
    }

    private fun escapeName(name: String): String = buildString(name.length) {
        name.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                ',' -> append("\\c")
                '\n' -> append("\\n")
                '\r' -> Unit
                else -> append(char)
            }
        }
    }

    private fun unescapeName(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                when (val escaped = value[index + 1]) {
                    '\\' -> append('\\')
                    'c' -> append(',')
                    'n' -> append('\n')
                    else -> append(escaped)
                }
                index += 2
            } else {
                append(char)
                index += 1
            }
        }
    }
}
