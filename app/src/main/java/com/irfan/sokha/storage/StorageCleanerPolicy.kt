package com.irfan.sokha.storage

import java.io.File

object StorageCleanerPolicy {
    const val KEEP_BACKUPS = 5
    const val LARGE_FILE_BYTES = 1L * 1024 * 1024

    data class Cleanable(val path: String, val bytes: Long, val kind: String)

    fun isAllowedToDelete(path: String, appCacheDir: String, downloadsSokhaDir: String): Boolean {
        val p = path.replace('\\', '/')
        val cache = appCacheDir.replace('\\', '/').trimEnd('/')
        val dl = downloadsSokhaDir.replace('\\', '/').trimEnd('/')
        return p.startsWith(cache + "/") || p == cache || p.startsWith(dl + "/") || p == dl
    }

    fun allowedToDelete(path: String, appCacheDir: String, downloadsSokhaDir: String): Boolean =
        isAllowedToDelete(path, appCacheDir, downloadsSokhaDir)
    fun canDelete(path: String, appCacheDir: String, downloadsSokhaDir: String): Boolean =
        isAllowedToDelete(path, appCacheDir, downloadsSokhaDir)
    fun isAllowed(path: String, appCacheDir: String, downloadsSokhaDir: String): Boolean =
        isAllowedToDelete(path, appCacheDir, downloadsSokhaDir)
    fun isDeletable(path: String, appCacheDir: String, downloadsSokhaDir: String): Boolean =
        isAllowedToDelete(path, appCacheDir, downloadsSokhaDir)

    fun oldBackups(files: List<File>, keep: Int = KEEP_BACKUPS): List<File> {
        val backups = files.filter { it.name.startsWith("sokha_backup_") && it.name.endsWith(".json") }
            .sortedByDescending { it.lastModified() }
        return if (backups.size <= keep) emptyList() else backups.drop(keep)
    }

    fun totalBytes(items: List<Cleanable>): Long = items.sumOf { it.bytes }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        if (bytes < 1024 * 1024) return "${bytes / 1024} KB"
        return String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }
}