package com.irfan.sokha.storage

import android.content.Context
import java.io.File

class StorageCleaner(private val context: Context) {
    private val appContext = context.applicationContext

    fun appCacheDir(): File = appContext.cacheDir
    fun downloadsSokhaDir(): File =
        File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Sokha")

    fun scan(): List<StorageCleanerPolicy.Cleanable> {
        val out = mutableListOf<StorageCleanerPolicy.Cleanable>()
        listOfNotNull(appContext.cacheDir, appContext.externalCacheDir).forEach { root ->
            collectFiles(root, "cache", out)
        }
        val backupDirs = listOfNotNull(
            appContext.getExternalFilesDir(null),
            File(downloadsSokhaDir(), "backups"),
        )
        for (dir in backupDirs) {
            if (!dir.exists()) continue
            val files = dir.listFiles()?.toList() ?: emptyList()
            val old = StorageCleanerPolicy.oldBackups(files)
            for (f in old) out.add(StorageCleanerPolicy.Cleanable(f.absolutePath, f.length(), "old_backup"))
        }
        val dl = downloadsSokhaDir()
        if (dl.exists()) collectFiles(dl, "download", out, minBytes = 0)
        return out
    }

    private fun collectFiles(root: File, kind: String, out: MutableList<StorageCleanerPolicy.Cleanable>, minBytes: Long = 0) {
        if (!root.exists()) return
        root.walkTopDown().forEach { f ->
            if (f.isFile) {
                if (f.length() >= minBytes) {
                    out.add(StorageCleanerPolicy.Cleanable(f.absolutePath, f.length(), kind))
                }
            }
        }
    }

    fun totalBytes(): Long = StorageCleanerPolicy.totalBytes(scan())

    fun clean(): Long {
        var freed = 0L
        val cacheDir = appCacheDir().absolutePath
        val dlDir = downloadsSokhaDir().absolutePath
        for (item in scan()) {
            val f = File(item.path)
            if (StorageCleanerPolicy.isAllowedToDelete(item.path, cacheDir, dlDir)) {
                if (f.delete()) freed += item.bytes
            }
        }
        return freed
    }

    fun scanCleanable(): List<StorageCleanerPolicy.Cleanable> = scan()
    fun cleanNow(): Long = clean()
    fun freeBytes(): Long = totalBytes()
}

typealias Cleaner = StorageCleaner