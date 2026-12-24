package com.irfan.sokha.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object WorkScheduler {
    const val SELF_EVAL_WORK = "sokha_self_eval"
    const val AUTOMATION_WORK = "sokha_automation_queue"
    const val STORAGE_CLEAN_WORK = "sokha_storage_clean"

    fun scheduleSelfEval(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(SELF_EVAL_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<SelfEvalWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(SELF_EVAL_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun runPendingAutomationOnce(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<SelfEvalWorker>()
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        wm.enqueueUniqueWork(AUTOMATION_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun scheduleStorageClean(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(STORAGE_CLEAN_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<StorageCleanWorker>(7, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(STORAGE_CLEAN_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}