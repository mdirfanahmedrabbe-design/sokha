package com.irfan.sokha.assistant

/** Bengali/English app names mapped to packages and to candidate labels for label search. */
object AppCatalog {
    private val packages: Map<String, String> = mapOf(
        "ইউটিউব" to "com.google.android.youtube",
        "ইউটিউব মিউজিক" to "com.google.android.apps.youtube.music",
        "youtube music" to "com.google.android.apps.youtube.music",
        "youtube" to "com.google.android.youtube",
        "হোয়াটসঅ্যাপ" to "com.whatsapp",
        "হোয়াটসআপ" to "com.whatsapp",
        "whatsapp" to "com.whatsapp",
        "ফেসবুক" to "com.facebook.katana",
        "facebook" to "com.facebook.katana",
        "মেসেঞ্জার" to "com.facebook.orca",
        "messenger" to "com.facebook.orca",
        "ইনস্টাগ্রাম" to "com.instagram.android",
        "instagram" to "com.instagram.android",
        "জিমেইল" to "com.google.android.gm",
        "gmail" to "com.google.android.gm",
        "ম্যাপ" to "com.google.android.apps.maps",
        "ম্যাপস" to "com.google.android.apps.maps",
        "গুগল ম্যাপ" to "com.google.android.apps.maps",
        "google maps" to "com.google.android.apps.maps",
        "maps" to "com.google.android.apps.maps",
        "ক্রোম" to "com.android.chrome",
        "chrome" to "com.android.chrome",
        "সেটিংস" to "com.android.settings",
        "settings" to "com.android.settings",
        "প্লে স্টোর" to "com.android.vending",
        "play store" to "com.android.vending",
        "টেলিগ্রাম" to "org.telegram.messenger",
        "telegram" to "org.telegram.messenger",
        "জুম" to "us.zoom.videomeetings",
        "zoom" to "us.zoom.videomeetings",
        "টিকটক" to "com.zhiliaoapp.musically",
        "tiktok" to "com.zhiliaoapp.musically",
        "টিকটক লাইট" to "com.zhiliaoapp.musically.go",
        "ফেসবুক লাইট" to "com.facebook.lite",
        "facebook lite" to "com.facebook.lite",
        "মেসেঞ্জার লাইট" to "com.facebook.mlite",
        "messenger lite" to "com.facebook.mlite",
        "হোয়াটসঅ্যাপ বিজনেস" to "com.whatsapp.w4b",
        "whatsapp business" to "com.whatsapp.w4b",
        "টুইটার" to "com.twitter.android",
        "টুইটার এক্স" to "com.twitter.android",
        "twitter" to "com.twitter.android",
        "x" to "com.twitter.android",
        "এক্স" to "com.twitter.android",
    )

    /** Fallback labels to search among installed launcher apps when no package is known. */
    private val hints: Map<String, List<String>> = mapOf(
        "ক্যামেরা" to listOf("camera"),
        "camera" to listOf("camera"),
        "ঘড়ি" to listOf("clock", "desk clock"),
        "clock" to listOf("clock"),
        "ক্যালকুলেটর" to listOf("calculator"),
        "calculator" to listOf("calculator"),
        "গ্যালারি" to listOf("gallery", "photos"),
        "gallery" to listOf("gallery"),
        "ফটোজ" to listOf("photos"),
        "photos" to listOf("photos"),
        "ফোন" to listOf("phone", "dialer"),
        "phone" to listOf("phone"),
        "মেসেজ" to listOf("messages", "sms"),
        "messages" to listOf("messages"),
        "কন্টাক্ট" to listOf("contacts"),
        "contacts" to listOf("contacts"),
        "ফাইল" to listOf("files"),
        "files" to listOf("files"),
        "নোটস" to listOf("notes", "keep"),
        "notes" to listOf("notes"),
        "ব্রাউজার" to listOf("chrome", "browser"),
        "ব্রাউজার্স" to listOf("chrome", "browser"),
        "broswer" to listOf("chrome", "browser"),
        "প্লে" to listOf("play store"),
        "রেডিও" to listOf("radio", "fm"),
        "ক্যালেন্ডার" to listOf("calendar"),
        "calendar" to listOf("calendar"),
    )

    fun normalize(s: String): String = s.trim().lowercase().replace(Regex("\\s+"), " ")

    fun packageFor(query: String): String? = packages[normalize(query)]

    fun labelHints(query: String): List<String> {
        val q = normalize(query)
        val out = ArrayList<String>()
        out.add(q)
        hints[q]?.let { out.addAll(it) }
        // "গুগল ক্যামেরা" -> also try last word and first word
        val words = q.split(" ")
        if (words.size > 1) {
            for (w in words) {
                out.add(w)
                hints[w]?.let { out.addAll(it) }
            }
        }
        return out.distinct()
    }
}
