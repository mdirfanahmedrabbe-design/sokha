package com.irfan.sokha.backup

import android.content.Context
import android.os.Build
import android.os.Environment
import com.irfan.sokha.account.AccountStore
import com.irfan.sokha.data.SokhaPrefs
import com.irfan.sokha.instructions.InstructionStore
import com.irfan.sokha.memory.MemoryStore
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
    private val prefs = SokhaPrefs(appContext)
    private val accountStore = AccountStore(appContext)

    fun export(): File? {
        return try {
            val memBackup = org.json.JSONObject(memoryStore.exportBackup())
            val data = BackupPolicy.BackupData(
                version = BackupPolicy.FORMAT_VERSION,
                accountId = accountStore.accountId,
                createdAtMs = System.currentTimeMillis(),
                memories = memBackup.optString("memories", "[]"),
                sessions = memBackup.optString("sessions", "[]"),
                instructions = com.irfan.sokha.instructions.InstructionPolicy.toJson(instructionStore.rules()),
                settings = BackupPolicy.Settings(
                    language = prefs.language,
                    model = prefs.model,
                    sessionMinutes = prefs.sessionMinutes,
                    lightMode = prefs.lightMode,
                    ttsEnabled = prefs.ttsEnabled,
                    backgroundWorkEnabled = prefs.backgroundWorkEnabled,
                ),
                agentEnabled = emptyList(),
                schedules = com.irfan.sokha.schedule.ScheduleCodec.toJson(scheduleStore.tasks()),
            )
            val json = BackupPolicy.toJson(data)
            val name = "sokha_backup_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.json"
            val extDir = appContext.getExternalFilesDir(null) ?: appContext.filesDir
            val f1 = File(extDir, name)
            f1.writeText(json)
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
            try {
                val rules = com.irfan.sokha.instructions.InstructionPolicy.fromJson(data.instructions)
                for (r in instructionStore.rules()) instructionStore.delete(r.id)
                for (r in rules) instructionStore.add(r.text, r.enabled)
            } catch (e: Exception) { }
            prefs.language = data.settings.language
            prefs.model = data.settings.model
            prefs.sessionMinutes = data.settings.sessionMinutes
            prefs.lightMode = data.settings.lightMode
            prefs.ttsEnabled = data.settings.ttsEnabled
            prefs.backgroundWorkEnabled = data.settings.backgroundWorkEnabled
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
