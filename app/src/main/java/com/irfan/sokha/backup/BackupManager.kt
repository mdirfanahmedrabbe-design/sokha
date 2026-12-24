package com.irfan.sokha.backup

import android.content.Context
import android.os.Build
import android.os.Environment
import com.irfan.sokha.account.AccountStore
import com.irfan.sokha.data.SokhaPrefs
import com.irfan.sokha.instructions.InstructionStore
import com.irfan.sokha.agent.AgentCatalog
import com.irfan.sokha.expense.ExpenseStore
import com.irfan.sokha.memory.LessonsStore
import com.irfan.sokha.memory.MemoryStore
import com.irfan.sokha.notes.NotesStore
import com.irfan.sokha.schedule.ScheduleStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val memoryStore = MemoryStore(appContext)
    private val instructionStore = InstructionStore(appContext)
    private val scheduleStore = ScheduleStore(appContext)
    private val expenseStore = ExpenseStore(appContext)
    private val notesStore = NotesStore(appContext)
    private val lessonsStore = LessonsStore(appContext)
    private val prefs = SokhaPrefs(appContext)
    private val accountStore = AccountStore(appContext)

    fun export(): File? {
        return try {
            val data = BackupPolicy.BackupData(
                version = BackupPolicy.FORMAT_VERSION,
                accountId = accountStore.accountId,
                createdAtMs = System.currentTimeMillis(),
                memories = run { val b = org.json.JSONObject(memoryStore.exportBackup()); b.optString("memories", "[]") },
                sessions = run { val b = org.json.JSONObject(memoryStore.exportBackup()); b.optString("sessions", "[]") },
                instructions = instructionStore.rules().let { com.irfan.sokha.instructions.InstructionPolicy.toJson(it) },
                settings = BackupPolicy.Settings(
                    language = prefs.language,
                    model = prefs.model,
                    sessionMinutes = prefs.sessionMinutes,
                    lightMode = prefs.lightMode,
                    ttsEnabled = prefs.ttsEnabled,
                    backgroundWorkEnabled = prefs.backgroundWorkEnabled,
                ),
                agentEnabled = AgentCatalog.all().filter { AgentCatalog.isEnabled(it) }.map { it.id },
                schedules = scheduleStore.tasks().let { com.irfan.sokha.schedule.ScheduleCodec.toJson(it) },
                expenses = expenseStore.exportJson(),
                notes = notesStore.exportJson(),
                lessons = lessonsStore.exportJson(),
            )
            val json = BackupPolicy.toJson(data)
            val name = "sokha_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.json"
            // External files dir (app-private, always writable).
            val extDir = appContext.getExternalFilesDir(null) ?: appContext.filesDir
            val f1 = File(extDir, name)
            f1.writeText(json)
            // Downloads/Sokha/backups (best effort).
            try {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val dir = File(downloads, "Sokha/backups")
                dir.mkdirs()
                File(dir, name).writeText(json)
            } catch (e: Exception) { }
            f1
        } catch (e: Exception) {
            null
        }
    }

    fun restore(file: File): Boolean {
        return try {
            val data = BackupPolicy.fromJson(file.readText()) ?: return false
            memoryStore.restoreBackup(org.json.JSONObject().apply {
                put("memories", org.json.JSONArray(data.memories))
                put("sessions", org.json.JSONArray(data.sessions))
            }.toString())
            // instructions
            try {
                val rules = com.irfan.sokha.instructions.InstructionPolicy.fromJson(data.instructions)
                // replace all
                for (r in instructionStore.rules()) instructionStore.delete(r.id)
                for (r in rules) instructionStore.add(r.text, r.enabled)
            } catch (e: Exception) { }
            prefs.language = data.settings.language
            prefs.model = data.settings.model
            prefs.sessionMinutes = data.settings.sessionMinutes
            prefs.lightMode = data.settings.lightMode
            prefs.ttsEnabled = data.settings.ttsEnabled
            prefs.backgroundWorkEnabled = data.settings.backgroundWorkEnabled
            // schedules (replace file content, then reload not needed)
            try {
                val f = java.io.File(appContext.filesDir, "sokha_schedule.json")
                f.writeText(data.schedules)
            } catch (e: Exception) { }
            expenseStore.importJson(data.expenses)
            notesStore.importJson(data.notes)
            lessonsStore.importJson(data.lessons)
            // agent enabled state
            try {
                val enabled = data.agentEnabled.toSet()
                for (a in AgentCatalog.all()) {
                    AgentCatalog.setEnabled(a.id, enabled.contains(a.id))
                }
            } catch (e: Exception) { }
            accountStore.setAccountId(data.accountId)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun latestBackup(): File? {
        val extDir = appContext.getExternalFilesDir(null) ?: appContext.filesDir
        return extDir.listFiles()?.filter { it.name.startsWith("sokha_backup_") && it.name.endsWith(".json") }
            ?.maxByOrNull { it.lastModified() }
    }
}
