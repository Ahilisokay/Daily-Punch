package com.daily.punch.data

import android.content.Context

/** Remembers which task owns the home screen across launches. */
class TaskSelectionStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var selectedTaskId: Long?
        get() = prefs.getLong(KEY_SELECTED_TASK, NO_TASK).takeIf { it > 0L }
        private set(value) {
            prefs.edit().putLong(KEY_SELECTED_TASK, value ?: NO_TASK).apply()
        }

    fun selectTask(taskId: Long) {
        selectedTaskId = taskId
    }

    private companion object {
        const val PREFS_NAME = "punch_task_selection"
        const val KEY_SELECTED_TASK = "selected_task_id"
        const val NO_TASK = -1L
    }
}
