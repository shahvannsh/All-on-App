package com.allonapp.planner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).todoDao()
    private val ctx get() = getApplication<Application>()

    val todos: StateFlow<List<Todo>> = dao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(title: String, reminderAt: Long? = null, priority: Int = 0, repeatMode: Int = 0, parentId: Int = 0, project: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = dao.insert(Todo(title = title.trim(), reminderAt = reminderAt, priority = priority, repeatMode = repeatMode, parentId = parentId, project = project))
            if (reminderAt != null) {
                TodoReminderScheduler.schedule(ctx, id.toInt(), title.trim(), reminderAt)
            }
        }
    }

    fun toggle(todo: Todo) {
        viewModelScope.launch {
            if (!todo.done) {
                TodoActions.complete(ctx, todo)
            } else {
                dao.update(todo.copy(done = false, doneAt = 0L))
                val at = todo.reminderAt
                if (at != null && at > System.currentTimeMillis()) TodoReminderScheduler.schedule(ctx, todo.id, todo.title, at)
            }
        }
    }

    fun remove(todo: Todo) {
        viewModelScope.launch {
            dao.deleteChildren(todo.id)
            dao.delete(todo)
            if (todo.reminderAt != null) {
                TodoReminderScheduler.cancel(ctx, todo.id, todo.title)
            }
        }
    }
}
