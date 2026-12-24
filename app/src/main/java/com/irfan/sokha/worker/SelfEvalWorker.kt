package com.irfan.sokha.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.irfan.sokha.task.TaskJournal
import com.irfan.sokha.skill.SkillStore

class SelfEvalWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val tasks = TaskJournal(applicationContext).list()
            val skills = SkillStore(applicationContext).list()
            val done = tasks.count { it.result.isNotBlank() && !it.result.contains("fail", ignoreCase = true) }
            val failed = tasks.count { it.errors.isNotBlank() || it.result.contains("fail", ignoreCase = true) }
            val report = "Self-eval: tasks=${tasks.size}, done=$done, failed=$failed, skills=${skills.size}"
            // Best-effort: store a session summary in memory via TaskJournal? Already logged.
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}