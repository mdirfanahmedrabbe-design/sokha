package com.irfan.sokha.task

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

class TaskHistoryStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_task_history.json")
    val changes = MutableStateFlow(0)
    private var loaded = false
    private val items = mutableListOf<TaskHistoryPolicy.Record>()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(TaskHistoryPolicy.fromJson(if (file.exists()) file.readText() else null))
    }

    @Synchronized
    fun list(): List<TaskHistoryPolicy.Record> { ensureLoaded(); return items.toList() }

    @Synchronized
    fun add(record: TaskHistoryPolicy.Record) {
        ensureLoaded()
        items.add(record)
        if (items.size > 200) items.removeAt(0)
        persist()
    }

    @Synchronized
    fun last(): TaskHistoryPolicy.Record? { ensureLoaded(); return items.lastOrNull() }

    @Synchronized
    fun replaceAll(records: List<TaskHistoryPolicy.Record>) {
        ensureLoaded()
        items.clear()
        items.addAll(records)
        persist()
    }

    @Synchronized
    fun exportJson(): String { ensureLoaded(); return TaskHistoryPolicy.toJson(items) }

    @Synchronized
    fun importJson(raw: String?) {
        ensureLoaded()
        items.clear()
        items.addAll(TaskHistoryPolicy.fromJson(raw))
        persist()
    }

    private fun persist() {
        try { file.writeText(TaskHistoryPolicy.toJson(items)) } catch (e: Exception) { }
        changes.value = changes.value + 1
    }
}