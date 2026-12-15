package com.daily.punch.data

import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

data class PunchSyncSnapshot(
    val tasks: List<TaskEntity>,
    val entries: List<EntryEntity>,
)

data class PunchMergeResult(
    val tasksAdded: Int,
    val entriesAdded: Int,
)

class PunchRepository(
    private val database: PunchDatabase,
) {
    private val dao = database.punchDao()

    val tasks: Flow<List<TaskEntity>> = dao.observeTasks()

    val entries: Flow<List<EntryEntity>> = dao.observeEntries()

    /**
     * The first task is created once, on the first launch after install or migration.
     * Existing v1 history is migrated into it by [PunchDatabase].
     */
    suspend fun ensureDefaultTask(todayEpochDay: Long): Long = database.withTransaction {
        val existing = dao.getAllTasks()
        if (existing.isNotEmpty()) {
            existing.first().id
        } else {
            dao.insertTask(
                TaskEntity(
                    name = DEFAULT_TASK_NAME,
                    colorArgb = DEFAULT_TASK_COLOR,
                    startEpochDay = todayEpochDay,
                    sortOrder = 0,
                ),
            )
        }
    }

    suspend fun createTask(name: String, colorArgb: Int, startEpochDay: Long): Long =
        database.withTransaction {
            dao.insertTask(
                TaskEntity(
                    name = name,
                    colorArgb = colorArgb,
                    startEpochDay = startEpochDay,
                    sortOrder = dao.maxSortOrder() + 1,
                ),
            )
        }

    /**
     * Deletes the task, its explicit entries and (via `ON DELETE CASCADE`) anything else
     * keyed to it. The last remaining task is never deleted: home always needs an owner.
     */
    suspend fun deleteTask(taskId: Long): Boolean = database.withTransaction {
        if (dao.countTasks() <= 1) return@withTransaction false
        dao.deleteEntriesForTask(taskId)
        dao.deleteTask(taskId) > 0
    }

    suspend fun moveTask(taskId: Long, delta: Int): Boolean = database.withTransaction {
        val ordered = dao.getAllTasks()
        val index = ordered.indexOfFirst { it.id == taskId }
        val target = index + delta
        if (index < 0 || target !in ordered.indices) return@withTransaction false

        val ids = ordered.map { it.id }.toMutableList()
        val moving = ids.removeAt(index)
        ids.add(target, moving)
        ids.forEachIndexed { order, id -> dao.updateTaskOrder(id, order) }
        true
    }

    /**
     * One immutable entry per task per local calendar day. Insert-or-ignore makes the
     * day lockout durable even if a tap races a configuration change.
     */
    suspend fun recordPunch(taskId: Long, epochDay: Long, timestampMillis: Long): Boolean =
        database.withTransaction {
            if (dao.getTask(taskId) == null) return@withTransaction false
            dao.insertEntry(
                EntryEntity(
                    taskId = taskId,
                    epochDay = epochDay,
                    timestampMillis = timestampMillis,
                ),
            ) != -1L
        }

    suspend fun readSyncSnapshot(): PunchSyncSnapshot = database.withTransaction {
        PunchSyncSnapshot(
            tasks = dao.getAllTasks(),
            entries = dao.getAllEntries(),
        )
    }

    /**
     * Import merge. A file task is matched to a local task by id + name, then by name.
     * Unmatched ids are preserved when free, otherwise a fresh id is allocated. Existing
     * local entries always win on a date conflict, so exact local timestamps survive.
     * Each task keeps the earliest start date ever seen.
     */
    suspend fun mergeFromSync(document: PunchCsvDocument): PunchMergeResult =
        database.withTransaction {
            var localTasks = dao.getAllTasks()
            val localEntries = dao.getAllEntries()

            // A fresh install auto-creates an empty DAILY task. When the linked file has
            // its own task set, drop that empty placeholder so a restore is an exact
            // replica instead of carrying an unused extra task.
            if (
                localTasks.size == 1 &&
                localEntries.isEmpty() &&
                localTasks.first().name.equals(DEFAULT_TASK_NAME, ignoreCase = true) &&
                document.tasks.none { it.name.equals(DEFAULT_TASK_NAME, ignoreCase = true) }
            ) {
                dao.deleteTask(localTasks.first().id)
                localTasks = emptyList()
            }

            val tasksById = localTasks.associateBy { it.id }.toMutableMap()
            val tasksByName = localTasks
                .associateBy { it.name.trim().uppercase() }
                .toMutableMap()
            val localIds = localTasks.map { it.id }.toMutableSet()
            val importedToLocal = mutableMapOf<Long, Long>()

            var tasksAdded = 0
            var nextOrder = (dao.maxSortOrder() + 1).coerceAtLeast(0)

            document.tasks
                .sortedWith(compareBy({ it.sortOrder }, { it.id }))
                .forEach { imported ->
                    val normalizedName = imported.name.trim().uppercase()
                    val existing = tasksById[imported.id]
                        ?.takeIf { it.name.equals(imported.name, ignoreCase = true) }
                        ?: tasksByName[normalizedName]

                    if (existing != null) {
                        importedToLocal[imported.id] = existing.id
                        if (imported.startDate.isBefore(LocalDate.ofEpochDay(existing.startEpochDay))) {
                            val startEpochDay = imported.startDate.toEpochDay()
                            dao.updateTaskStart(existing.id, startEpochDay)
                            tasksById[existing.id] =
                                existing.copy(startEpochDay = startEpochDay)
                        }
                    } else {
                        val explicitId = imported.id.takeIf { it > 0L && it !in localIds } ?: 0L
                        val sortOrder = if (explicitId != 0L) {
                            imported.sortOrder.coerceAtLeast(0)
                        } else {
                            nextOrder
                        }
                        val inserted = dao.insertTask(
                            TaskEntity(
                                id = explicitId,
                                name = imported.name,
                                colorArgb = imported.colorArgb,
                                startEpochDay = imported.startDate.toEpochDay(),
                                sortOrder = sortOrder,
                            ),
                        )
                        val localId = if (inserted != -1L) {
                            inserted
                        } else {
                            // Extremely defensive: an id raced in; reuse it.
                            dao.getTask(imported.id)?.id ?: return@forEach
                        }
                        importedToLocal[imported.id] = localId
                        localIds += localId
                        nextOrder = maxOf(nextOrder, sortOrder + 1)
                        tasksById[localId] = TaskEntity(
                            id = localId,
                            name = imported.name,
                            colorArgb = imported.colorArgb,
                            startEpochDay = imported.startDate.toEpochDay(),
                            sortOrder = sortOrder,
                        )
                        tasksByName[normalizedName] = tasksById.getValue(localId)
                        tasksAdded += 1
                    }
                }

            var entriesAdded = 0
            document.entries.forEach { imported ->
                val localTaskId = importedToLocal[imported.taskId] ?: return@forEach
                val inserted = dao.insertEntry(
                    EntryEntity(
                        taskId = localTaskId,
                        epochDay = imported.epochDay,
                        timestampMillis = imported.timestampMillis,
                    ),
                )
                if (inserted != -1L) entriesAdded += 1
            }

            PunchMergeResult(
                tasksAdded = tasksAdded,
                entriesAdded = entriesAdded,
            )
        }

    companion object {
        const val DEFAULT_TASK_NAME = "DAILY"
        const val DEFAULT_TASK_COLOR = -45824 // 0xFFFF4D00
    }
}
