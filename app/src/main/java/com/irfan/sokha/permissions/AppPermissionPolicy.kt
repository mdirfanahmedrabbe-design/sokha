package com.irfan.sokha.permissions

object AppPermissionPolicy {
    fun isAllowed(packageName: String, allowed: Set<String>): Boolean =
        packageName.isNotBlank() && allowed.contains(packageName)

    fun normalizePackage(pkg: String): String = pkg.trim().lowercase()

    fun defaultAllowed(): Set<String> = emptySet()

    fun askMessage(appLabel: String, lang: String): String =
        if (lang == "en") "May I use $appLabel?" else "$appLabel ব্যবহারের অনুমতি দেব?"
}