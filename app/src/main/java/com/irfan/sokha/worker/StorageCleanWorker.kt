package com.irfan.sokha.worker

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.irfan.sokha.storage.StorageCleaner

class StorageCleanWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        return try {
            val cleaner = StorageCleaner(applicationContext)
            val items = cleaner.scan()
            if (items.isNotEmpty()) {
                com.irfan.sokha.service.StorageCleanNotifier.notify(applicationContext, items.size)
            }
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}