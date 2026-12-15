package com.daily.punch.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PunchCsvCodecTest {

    private val zone = ZoneOffset.UTC

    private fun task(
        id: Long,
        name: String,
        colorArgb: Int,
        startDate: LocalDate,
        sortOrder: Int,
    ) = CsvTask(
        id = id,
        name = name,
        colorArgb = colorArgb,
        startDate = startDate,
        sortOrder = sortOrder,
    )

    private fun entry(taskId: Long, date: LocalDate, time: String = "08:31:05") = CsvEntry(
        taskId = taskId,
        epochDay = date.toEpochDay(),
        timestampMillis = date
            .atTime(LocalTime.parse(time))
            .toInstant(zone)
            .toEpochMilli(),
    )

    @Test
    fun encodeWritesExactCompactV2Rows() {
        val start = LocalDate.of(2026, 12, 12)
        val today = LocalDate.of(2026, 12, 14)

        val csv = PunchCsvCodec.encode(
            tasks = listOf(task(7, "NAMAZ", 0xFF22D3EE.toInt(), start, 0)),
            entries = listOf(
                entry(7, start),
                entry(7, today, "07:05:59"),
            ),
            today = today,
            zone = zone,
        )

        assertEquals(
            "V2\n" +
                "T,7,0,#22D3EE,2026-12-12,NAMAZ\n" +
                "E,7,2026-12-12,P,08:31:05\n" +
                "E,7,2026-12-13,M,\n" +
                "E,7,2026-12-14,P,07:05:59\n",
            csv,
        )
    }

    @Test
    fun unpunchedTodayIsNeitherPunchedNorMissed() {
        val start = LocalDate.of(2026, 12, 13)
        val today = LocalDate.of(2026, 12, 14)

        val csv = PunchCsvCodec.encode(
            tasks = listOf(task(1, "DAILY", -45824, start, 0)),
            entries = listOf(entry(1, start)),
            today = today,
            zone = zone,
        )

        assertFalse(csv.contains("2026-12-14"))
    }

    @Test
    fun tasksAreWrittenInSortOrder() {
        val start = LocalDate.of(2026, 12, 14)

        val csv = PunchCsvCodec.encode(
            tasks = listOf(
                task(1, "SECOND", 0xFF4ADE80.toInt(), start, 1),
                task(2, "FIRST", 0xFFFBBF24.toInt(), start, 0),
            ),
            entries = emptyList(),
            today = start,
            zone = zone,
        )

        val taskLines = csv.lines().filter { it.startsWith("T,") }
        assertTrue(taskLines[0].endsWith("FIRST"))
        assertTrue(taskLines[1].endsWith("SECOND"))
    }

    @Test
    fun roundTripPreservesTasksEntriesAndMissedDays() {
        val start = LocalDate.of(2026, 1, 1)
        val today = LocalDate.of(2026, 1, 6)
        val tasks = listOf(
            task(1, "NAMAZ", 0xFFFF4D00.toInt(), start, 0),
            task(2, "STUDY", 0xFF60A5FA.toInt(), LocalDate.of(2026, 1, 3), 1),
        )
        val entries = listOf(
            entry(1, start, "06:00:00"),
            entry(1, LocalDate.of(2026, 1, 2), "23:59:59"),
            entry(2, LocalDate.of(2026, 1, 5), "12:34:56"),
        )

        val decoded = PunchCsvCodec.decode(
            PunchCsvCodec.encode(tasks, entries, today, zone),
            zone,
        )

        assertEquals(2, decoded?.sourceVersion)
        assertEquals(tasks, decoded?.tasks)
        assertEquals(entries.map { it.taskId to it.epochDay }, decoded?.entries?.map { it.taskId to it.epochDay })
        assertEquals(entries.map { it.timestampMillis }, decoded?.entries?.map { it.timestampMillis })
        assertTrue(
            decoded?.missedDays?.contains(1L to LocalDate.of(2026, 1, 3)) == true,
        )
    }

    @Test
    fun legacyV1FileUpgradesToDefaultDailyTask() {
        val csv = "START,2026-12-12\n" +
            "2026-12-12,P,08:31:05\n" +
            "2026-12-13,M,\n" +
            "2026-12-14,P,07:05:59\n"

        val decoded = PunchCsvCodec.decode(csv, zone)

        assertEquals(1, decoded?.sourceVersion)
        assertEquals(1, decoded?.tasks?.size)
        val task = decoded?.tasks?.first()
        assertEquals(PunchCsvCodec.LEGACY_TASK_ID, task?.id)
        assertEquals(PunchCsvCodec.LEGACY_TASK_NAME, task?.name)
        assertEquals(PunchCsvCodec.LEGACY_TASK_COLOR, task?.colorArgb)
        assertEquals(LocalDate.of(2026, 12, 12), task?.startDate)
        assertEquals(2, decoded?.entries?.size)
        assertEquals(listOf(1L to LocalDate.of(2026, 12, 13)), decoded?.missedDays)
    }

    @Test
    fun decodeToleratesBomCrlfAndMalformedRows() {
        val csv = "\uFEFFV2\r\n" +
            "T,1,0,#FF4D00,2026-12-12,DAILY\r\n" +
            "\r\n" +
            "broken-row\r\n" +
            "E,1,2026-12-13,P,not-a-time\r\n" +
            "E,1,2026-12-13,M,\r\n" +
            "E,1,2026-12-14,P,07:05:59\r\n"

        val decoded = PunchCsvCodec.decode(csv, zone)

        assertEquals(1, decoded?.tasks?.size)
        assertEquals(1, decoded?.entries?.size)
        assertEquals(LocalDate.of(2026, 12, 14).toEpochDay(), decoded?.entries?.first()?.epochDay)
        assertEquals(listOf(1L to LocalDate.of(2026, 12, 13)), decoded?.missedDays)
    }

    @Test
    fun escapedTaskNamesRoundTrip() {
        val start = LocalDate.of(2026, 12, 14)
        val name = "READ,WRITE\\DAILY"

        val encoded = PunchCsvCodec.encode(
            tasks = listOf(task(1, name, 0xFFFF4D00.toInt(), start, 0)),
            entries = emptyList(),
            today = start,
            zone = zone,
        )
        val decoded = PunchCsvCodec.decode(encoded, zone)

        assertTrue(encoded.contains("\\c"))
        assertEquals(name, decoded?.tasks?.first()?.name)
    }

    @Test
    fun decodeRejectsInvalidDocuments() {
        assertNull(PunchCsvCodec.decode(""))
        assertNull(PunchCsvCodec.decode("{}"))
        assertNull(PunchCsvCodec.decode("START,not-a-date"))
        assertNull(PunchCsvCodec.decode("V2\nE,1,2026-12-14,P,07:05:59"))
    }

    @Test
    fun tenYearsStaysUnderBudget() {
        val start = LocalDate.of(2016, 1, 1)
        val today = LocalDate.of(2026, 1, 1)
        var epochDay = start.toEpochDay()
        val entries = ArrayList<CsvEntry>()
        while (epochDay < today.toEpochDay()) {
            // Half punched, half missed: the full-size case.
            if (epochDay % 2L == 0L) {
                entries += CsvEntry(
                    taskId = 1L,
                    epochDay = epochDay,
                    timestampMillis = LocalDate.ofEpochDay(epochDay)
                        .atTime(23, 41, 52)
                        .toInstant(zone)
                        .toEpochMilli(),
                )
            }
            epochDay += 1L
        }

        val bytes = PunchCsvCodec.encode(
            tasks = listOf(task(1, "DAILY", -45824, start, 0)),
            entries = entries,
            today = today,
            zone = zone,
        ).toByteArray(Charsets.UTF_8).size

        assertTrue("10-year CSV was $bytes bytes", bytes < 100 * 1024)
    }

    @Test
    fun extremeTaskStartDateIsClampedIntoAcceptedWindow() {
        val today = LocalDate.now(zone)
        val csv = "V2\n" +
            "T,1,0,#FF4D00,0001-01-01,DAILY\n" +
            "E,1,${today.minusDays(1)},P,08:31:05\n"

        val decoded = PunchCsvCodec.decode(csv, zone)
        val start = requireNotNull(decoded?.tasks?.first()?.startDate) { "task was not decoded" }

        val earliest = today.minusYears(40).toEpochDay()
        assertTrue(
            "start date $start was not clamped to the accepted window",
            abs(start.toEpochDay() - earliest) <= 1L,
        )
    }

    @Test
    fun legacyHeaderStartDateIsClampedIntoAcceptedWindow() {
        val today = LocalDate.now(zone)
        val decoded = PunchCsvCodec.decode("START,0001-01-01\n", zone)
        val start = requireNotNull(decoded?.tasks?.first()?.startDate) {
            "legacy task was not decoded"
        }

        val earliest = today.minusYears(40).toEpochDay()
        assertTrue(
            "legacy start date $start was not clamped to the accepted window",
            abs(start.toEpochDay() - earliest) <= 1L,
        )
    }

    @Test
    fun entriesOutsideAcceptedWindowAreDropped() {
        val today = LocalDate.now(zone)
        val validDate = today.minusDays(1)
        val csv = "V2\n" +
            "T,1,0,#FF4D00,$validDate,DAILY\n" +
            "E,1,0001-01-01,P,08:31:05\n" +
            "E,1,3000-01-01,P,08:31:05\n" +
            "E,1,$validDate,P,07:05:59\n"

        val decoded = PunchCsvCodec.decode(csv, zone)

        assertEquals(
            listOf(validDate.toEpochDay()),
            decoded?.entries?.map { it.epochDay },
        )
    }

    @Test
    fun clampedStartDateKeepsEncodeBounded() {
        val decoded = requireNotNull(
            PunchCsvCodec.decode("V2\nT,1,0,#FF4D00,0001-01-01,DAILY\n", zone),
        ) { "task was not decoded" }

        val encoded = PunchCsvCodec.encode(
            tasks = decoded.tasks,
            entries = decoded.entries,
            today = LocalDate.now(zone),
            zone = zone,
        )
        val dayRows = encoded.lines().count { it.startsWith("E,") }

        assertTrue("encode emitted $dayRows day rows", dayRows <= 40 * 366)
    }
}
