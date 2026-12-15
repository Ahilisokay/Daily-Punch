package com.daily.punch.ui

import com.daily.punch.data.EntryEntity
import com.daily.punch.data.TaskEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PunchStatsTest {

    private val today = LocalDate.of(2026, 12, 14)
    private val orange = -45824

    private fun task(
        id: Long,
        name: String,
        startDate: LocalDate,
        sortOrder: Int = id.toInt() - 1,
        colorArgb: Int = orange,
    ) = TaskEntity(
        id = id,
        name = name,
        colorArgb = colorArgb,
        startEpochDay = startDate.toEpochDay(),
        sortOrder = sortOrder,
    )

    private fun entry(taskId: Long, date: LocalDate) = EntryEntity(
        taskId = taskId,
        epochDay = date.toEpochDay(),
        timestampMillis = 0L,
    )

    @Test
    fun freshTaskHasNoStreakOrMissedDays() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(task(1, "DAILY", today)),
            entries = emptyList(),
            selectedTaskId = null,
        )

        assertEquals(1, state.tasks.size)
        assertEquals(0, state.tasks.first().streak)
        assertEquals(0, state.tasks.first().totalDays)
        assertEquals(0, state.missedDays)
        assertEquals(0, state.totalPunched)
        assertEquals(1L, state.selectedTaskId)
    }

    @Test
    fun streaksAreIndependentPerTask() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(
                task(1, "NAMAZ", today.minusDays(3), sortOrder = 0),
                task(2, "STUDY", today.minusDays(1), sortOrder = 1),
            ),
            entries = listOf(
                entry(1, today.minusDays(3)),
                entry(1, today.minusDays(2)),
                entry(1, today.minusDays(1)),
                entry(2, today.minusDays(1)),
            ),
            selectedTaskId = 1L,
        )

        assertEquals(3, state.tasks.first { it.id == 1L }.streak)
        assertEquals(1, state.tasks.first { it.id == 2L }.streak)
        assertEquals(0, state.missedDays)
    }

    @Test
    fun missedDaysAreUniqueCalendarDaysAcrossTasks() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(
                task(1, "NAMAZ", today.minusDays(3), sortOrder = 0),
                task(2, "STUDY", today.minusDays(2), sortOrder = 1),
            ),
            entries = listOf(entry(2, today.minusDays(2))),
            selectedTaskId = 1L,
        )

        // Dec 11, 12 and 13 all contain at least one missed task, counted once each.
        assertEquals(3, state.missedDays)
    }

    @Test
    fun punchingTodayExtendsOnlyTheSelectedTask() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(
                task(1, "NAMAZ", today.minusDays(2), sortOrder = 0),
                task(2, "STUDY", today.minusDays(2), sortOrder = 1),
            ),
            entries = listOf(
                entry(1, today.minusDays(2)),
                entry(1, today.minusDays(1)),
                entry(1, today),
                entry(2, today.minusDays(1)),
            ),
            selectedTaskId = 1L,
        )

        val namaz = state.tasks.first { it.id == 1L }
        val study = state.tasks.first { it.id == 2L }

        assertEquals(3, namaz.streak)
        assertEquals(3, namaz.totalDays)
        assertEquals(1, study.streak)
        assertEquals(1, study.totalDays)
        assertEquals(4, state.totalPunched)
        assertEquals(1, state.missedDays)
    }

    @Test
    fun missingYesterdayBreaksOnlyThatTaskStreak() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(
                task(1, "NAMAZ", today.minusDays(4), sortOrder = 0),
                task(2, "STUDY", today.minusDays(2), sortOrder = 1),
            ),
            entries = listOf(
                entry(1, today.minusDays(4)),
                entry(1, today.minusDays(3)),
                entry(2, today.minusDays(2)),
                entry(2, today.minusDays(1)),
            ),
            selectedTaskId = 1L,
        )

        assertEquals(0, state.tasks.first { it.id == 1L }.streak)
        assertEquals(2, state.tasks.first { it.id == 2L }.streak)
        assertEquals(2, state.missedDays)
    }

    @Test
    fun staleSelectionFallsBackToFirstOrderedTask() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(
                task(5, "SECOND", today, sortOrder = 1),
                task(3, "FIRST", today, sortOrder = 0),
            ),
            entries = emptyList(),
            selectedTaskId = 99L,
        )

        assertEquals(3L, state.selectedTaskId)
        assertEquals("FIRST", state.selectedTask?.name)
    }

    @Test
    fun entriesBeforeTaskStartDoNotCount() {
        val state = buildPunchUiState(
            today = today,
            tasks = listOf(task(1, "NAMAZ", today)),
            entries = listOf(entry(1, today.minusDays(1))),
            selectedTaskId = 1L,
        )

        assertEquals(0, state.tasks.first().streak)
        assertNull(state.selectedTask?.todayTimestampMillis)
    }
}
