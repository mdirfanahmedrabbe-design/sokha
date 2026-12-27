package com.irfan.sokha.apps

import com.irfan.sokha.assistant.OfflineCommandParser

/** One installed app known to Sokha. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val labelBn: String = "",
    val aliases: List<String> = emptyList(),
)

/** Result of resolving a spoken app name against the installed app index. */
sealed class AppResolution {
    data class Found(val app: InstalledApp) : AppResolution()
    data class Unsure(val candidates: List<InstalledApp>) : AppResolution()
    data object NotFound : AppResolution()
}

/**
 * Pure helpers for matching spoken app names to installed apps.
 * Android-side code fills the [InstalledApp] list from PackageManager.
 */
object AppIndex {

    /** Spoken aliases for common apps (Bengali and English). */
    val DEFAULT_ALIASES: Map<String, List<String>> = mapOf(
        "com.whatsapp" to listOf("হোয়াটসঅ্যাপ", "হোয়াটসআপ", "whatsapp", "wa"),
        "com.whatsapp.w4b" to listOf("হোয়াটসঅ্যাপ বিজনেস", "whatsapp business"),
        "com.facebook.katana" to listOf("ফেসবুক", "facebook", "fb"),
        "com.facebook.orca" to listOf("মেসেঞ্জার", "messenger"),
        "com.google.android.youtube" to listOf("ইউটিউব", "youtube", "yt"),
        "com.google.android.apps.youtube.music" to listOf("ইউটিউব মিউজিক", "youtube music"),
        "com.instagram.android" to listOf("ইনস্টাগ্রাম", "instagram", "ig"),
        "com.google.android.gm" to listOf("জিমেইল", "gmail", "mail"),
        "com.android.chrome" to listOf("ক্রোম", "chrome", "browser", "ব্রাউজার"),
        "com.android.settings" to listOf("সেটিংস", "settings"),
        "com.google.android.apps.maps" to listOf("ম্যাপ", "maps", "ম্যাপস"),
        "org.telegram.messenger" to listOf("টেলিগ্রাম", "telegram"),
        "com.zhiliaoapp.musically" to listOf("টিকটক", "tiktok"),
        "com.twitter.android" to listOf("টুইটার", "twitter", "x", "এক্স"),
    )

    /** Common spoken names that have no fixed package; matched by label hints. */
    val LABEL_HINTS: Map<String, List<String>> = mapOf(
        "camera" to listOf("ক্যামেরা", "camera"),
        "gallery" to listOf("গ্যালারি", "gallery", "photos", "ফটোজ"),
        "phone" to listOf("ফোন", "phone", "dialer"),
        "messages" to listOf("মেসেজ", "messages", "sms"),
        "calendar" to listOf("ক্যালেন্ডার", "calendar"),
    )

    fun normalize(s: String): String =
        OfflineCommandParser.normalize(s).trim().lowercase()

    /** All names by which an app can be called, including defaults. */
    fun aliasesFor(app: InstalledApp): List<String> {
        val out = ArrayList<String>()
        out.add(app.label)
        if (app.labelBn.isNotBlank()) out.add(app.labelBn)
        out.addAll(app.aliases)
        DEFAULT_ALIASES[app.packageName]?.let { out.addAll(it) }
        return out.map { normalize(it) }.distinct()
    }

    /** Score how well [query] matches [app]. Higher is better; 0 means no match. */
    fun score(query: String, app: InstalledApp): Int {
        val q = normalize(query)
        if (q.isEmpty()) return 0
        var best = 0
        for (a in aliasesFor(app)) {
            if (a.isEmpty()) continue
            when {
                a == q -> best = maxOf(best, 100)
                a.startsWith(q) || q.startsWith(a) -> best = maxOf(best, 70)
                a.contains(q) || q.contains(a) -> best = maxOf(best, 40)
            }
        }
        // Label hints for generic apps (camera, gallery, ...).
        for ((pkgHint, words) in LABEL_HINTS) {
            if (app.packageName.contains(pkgHint) || normalize(app.label).contains(pkgHint)) {
                for (w in words) {
                    val wn = normalize(w)
                    if (wn == q) best = maxOf(best, 60)
                    else if (wn.contains(q) || q.contains(wn)) best = maxOf(best, 30)
                }
            }
        }
        return best
    }

    /**
     * Resolve a spoken app name against the installed apps.
     * Returns Found when one app clearly wins, Unsure when several are close,
     * and NotFound when nothing matches.
     */
    fun resolve(query: String, installed: List<InstalledApp>): AppResolution {
        if (installed.isEmpty()) return AppResolution.NotFound
        val scored = installed.map { it to score(query, it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
        if (scored.isEmpty()) return AppResolution.NotFound
        val top = scored.first()
        val second = scored.getOrNull(1)
        // Weak match or close tie -> ask instead of guessing.
        if (top.second < 40) return AppResolution.Unsure(scored.map { it.first })
        if (second != null && top.second - second.second < 15) return AppResolution.Unsure(scored.take(3).map { it.first })
        return AppResolution.Found(top.first)
    }

    /** True when the resolution is too weak to act without asking. */
    fun shouldAsk(resolution: AppResolution): Boolean =
        resolution !is AppResolution.Found
}