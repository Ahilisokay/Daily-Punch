package com.daily.punch.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.daily.punch.data.EntryEntity
import com.daily.punch.data.PunchDatabase
import com.daily.punch.data.PunchRepository
import com.daily.punch.data.PunchSyncManager
import com.daily.punch.data.SyncStatus
import com.daily.punch.data.TaskEntity
import com.daily.punch.data.TaskSelectionStore
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TaskSummary(
    val id: Long,
    val name: String,
    val colorArgb: Int,
    val startDate: LocalDate,
    val sortOrder: Int,
    val totalDays: Int,
    val streak: Int,
    val todayTimestampMillis: Long?,
) {
    val isPunchedToday: Boolean
        get() = todayTimestampMillis != null
}

data class PunchUiState(
    val today: LocalDate = LocalDate.now(),
    val tasks: List<TaskSummary> = emptyList(),
    val entriesByTask: Map<Long, Map<Long, Long>> = emptyMap(),
    val selectedTaskId: Long? = null,
    val totalPunched: Int = 0,
    val missedDays: Int = 0,
) {
    val selectedTask: TaskSummary?
        get() = tasks.firstOrNull { it.id == selectedTaskId }

    val isPunchedToday: Boolean
        get() = selectedTask?.isPunchedToday == true
}

class PunchViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PunchRepository(PunchDatabase.getInstance(application))
    private val syncManager = PunchSyncManager(application, repository)
    private val selectionStore = TaskSelectionStore(application)
    private val todayFlow = MutableStateFlow(LocalDate.now())
    private val selectedTaskIdFlow = MutableStateFlow(selectionStore.selectedTaskId ?: 0L)
    private var punchInFlight = false

    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    val uiState: StateFlow<PunchUiState> = combine(
        repository.tasks,
        repository.entries,
        todayFlow,
        selectedTaskIdFlow,
    ) { tasks, entries, today, selectedTaskId ->
        buildPunchUiState(
            today = today,
            tasks = tasks,
            entries = entries,
            selectedTaskId = selectedTaskId.takeIf { it > 0L },
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = PunchUiState(),
        )

    init {
        viewModelScope.launch {
            repository.ensureDefaultTask(LocalDate.now().toEpochDay())
            syncManager.syncIfNeeded()
        }
        viewModelScope.launch {
            repository.tasks.collect { tasks ->
                if (tasks.isEmpty()) return@collect
                if (tasks.none { it.id == selectedTaskIdFlow.value }) {
                    val next = tasks
                        .sortedWith(compareBy({ it.sortOrder }, { it.id }))
                        .first()
                    selectTask(next.id)
                }
            }
        }
        watchForMidnight()
    }

    fun onResume() {
        val now = LocalDate.now()
        todayFlow.value = now
        viewModelScope.launch {
            repository.ensureDefaultTask(now.toEpochDay())
            syncManager.syncIfNeeded()
        }
    }

    fun selectTask(taskId: Long) {
        selectedTaskIdFlow.value = taskId
        selectionStore.selectTask(taskId)
    }

    fun createTask(name: String, colorArgb: Int) {
        val normalized = name.trim().uppercase().take(MAX_TASK_NAME_LENGTH)
        if (normalized.isEmpty()) return
        val todayEpochDay = LocalDate.now().toEpochDay()

        viewModelScope.launch {
            repository.createTask(
                name = normalized,
                colorArgb = colorArgb,
                startEpochDay = todayEpochDay,
            )
            syncManager.writeNow()
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            if (repository.deleteTask(taskId)) {
                syncManager.writeNow()
            }
        }
    }

    fun moveTask(taskId: Long, delta: Int) {
        viewModelScope.launch {
            if (repository.moveTask(taskId, delta)) {
                syncManager.writeNow()
            }
        }
    }

    fun recordPunch() {
        if (punchInFlight) return

        val task = uiState.value.selectedTask ?: return
        if (task.isPunchedToday) return

        val now = ZonedDateTime.now()
        val date = now.toLocalDate()
        punchInFlight = true
        viewModelScope.launch {
            try {
                val recorded = repository.recordPunch(
                    taskId = task.id,
                    epochDay = date.toEpochDay(),
                    timestampMillis = now.toInstant().toEpochMilli(),
                )
                // Handles a punch made in the last moment before midnight.
                todayFlow.value = LocalDate.now()
                if (recorded) {
                    syncManager.writeNow()
                }
            } finally {
                punchInFlight = false
            }
        }
    }

    fun onSyncFileCreated(uri: Uri) {
        viewModelScope.launch {
            syncManager.onDocumentCreated(uri)
        }
    }

    fun onSyncFileOpened(uri: Uri) {
        viewModelScope.launch {
            syncManager.onDocumentOpened(uri)
        }
    }

    private fun watchForMidnight() {
        viewModelScope.launch {
            while (isActive) {
                val zone = ZoneId.systemDefault()
                val now = ZonedDateTime.now(zone)
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
                val waitMillis = Duration.between(now, nextMidnight)
                    .toMillis()
                    .coerceAtLeast(1_000L)

                delay(waitMillis + 100L)
                todayFlow.value = LocalDate.now()
                // Records any day that rolled over while the app stayed open.
                syncManager.syncIfNeeded()
            }
        }
    }

    companion object {
        const val MAX_TASK_NAME_LENGTH = 24
    }
}

internal fun buildPunchUiState(
    today: LocalDate,
    tasks: List<TaskEntity>,
    entries: List<EntryEntity>,
    selectedTaskId: Long?,
): PunchUiState {
    val orderedTasks = tasks.sortedWith(compareBy({ it.sortOrder }, { it.id }))
    val entriesByTask = entries
        .groupBy { it.taskId }
        .mapValues { (_, taskEntries) ->
            taskEntries.associate { it.epochDay to it.timestampMillis }
        }
    val todayEpochDay = today.toEpochDay()

    val summaries = orderedTasks.map { task ->
        val taskEntries = entriesByTask[task.id].orEmpty()
        val startDate = LocalDate.ofEpochDay(task.startEpochDay)
        TaskSummary(
            id = task.id,
            name = task.name,
            colorArgb = task.colorArgb,
            startDate = startDate,
            sortOrder = task.sortOrder,
            totalDays = taskEntries.size,
            streak = activeStreak(
                startEpochDay = task.startEpochDay,
                entries = taskEntries,
                todayEpochDay = todayEpochDay,
            ),
            todayTimestampMillis = taskEntries[todayEpochDay],
        )
    }

    var missedDays = 0
    if (orderedTasks.isNotEmpty()) {
        var epochDay = orderedTasks.minOf { it.startEpochDay }
        while (epochDay < todayEpochDay) {
            val missed = orderedTasks.any { task ->
                epochDay >= task.startEpochDay &&
                    entriesByTask[task.id]?.containsKey(epochDay) != true
            }
            if (missed) missedDays += 1
            epochDay += 1L
        }
    }

    val resolvedSelectedId = selectedTaskId
        ?.takeIf { id -> summaries.any { it.id == id } }
        ?: summaries.firstOrNull()?.id

    return PunchUiState(
        today = today,
        tasks = summaries,
        entriesByTask = entriesByTask,
        selectedTaskId = resolvedSelectedId,
        totalPunched = entries.size,
        missedDays = missedDays,
    )
}

/**
 * Consecutive punched days for one task, anchored at today when it is punched, otherwise
 * at yesterday. A task's own start date bounds the walk.
 */
private fun activeStreak(
    startEpochDay: Long,
    entries: Map<Long, Long>,
    todayEpochDay: Long,
): Int {
    var cursor = if (entries.containsKey(todayEpochDay)) {
        todayEpochDay
    } else {
        todayEpochDay - 1L
    }

    var streak = 0
    while (cursor >= startEpochDay && entries.containsKey(cursor)) {
        streak += 1
        cursor -= 1L
    }
    return streak
}
