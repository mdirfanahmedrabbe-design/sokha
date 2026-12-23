package com.irfan.sokha.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat

/** Safe device actions: every action opens the system UI and lets the user finish it. */
class DeviceController(private val context: Context) {

    private fun start(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: Exception) {
        false
    }

    fun launchApp(query: String, packageName: String?): Boolean {
        val pm = context.packageManager
        val q = AppCatalog.normalize(query)
        if (q.isEmpty()) return false
        if (packageName != null) {
            val i = pm.getLaunchIntentForPackage(packageName)
            if (i != null && start(i)) return true
        }
        val hints = AppCatalog.labelHints(query)
        val launcher = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try { pm.queryIntentActivities(launcher, 0) } catch (e: Exception) { emptyList() }
        // 1. exact label or package match
        for (ri in apps) {
            val label = try { AppCatalog.normalize(ri.loadLabel(pm).toString()) } catch (e: Exception) { "" }
            val pkg = ri.activityInfo.packageName.lowercase()
            if (hints.any { it.isNotBlank() && (label == it || pkg == it || pkg.endsWith(".$it")) }) {
                val i = pm.getLaunchIntentForPackage(ri.activityInfo.packageName)
                if (i != null && start(i)) return true
            }
        }
        // 2. label or package contains a hint
        for (ri in apps) {
            val label = try { AppCatalog.normalize(ri.loadLabel(pm).toString()) } catch (e: Exception) { "" }
            val pkg = ri.activityInfo.packageName.lowercase()
            if (hints.any { it.length >= 3 && (label.contains(it) || pkg.contains(it)) }) {
                val i = pm.getLaunchIntentForPackage(ri.activityInfo.packageName)
                if (i != null && start(i)) return true
            }
        }
        return false
    }

    fun openUrl(url: String): Boolean {
        val fixed = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return start(Intent(Intent.ACTION_VIEW, Uri.parse(fixed)))
    }

    /** Resolves a spoken name or digits to a phone number. Uses READ_CONTACTS when allowed. */
    fun resolveNumber(target: String): String? {
        val trimmed = target.trim()
        val digits = trimmed.filter { it.isDigit() || it == '+' }
        if (digits.count { it.isDigit() } >= 6) return digits
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(trimmed))
            val projection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            var found: String? = null
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                var bestScore = 0
                while (c.moveToNext()) {
                    val number = c.getString(0)?.trim() ?: continue
                    val name = OfflineCommandParser.normalize(c.getString(1) ?: "")
                    val q = OfflineCommandParser.normalize(trimmed)
                    var score = 1
                    if (name == q) score = 3 else if (name.startsWith(q) || name.contains(q)) score = 2
                    if (score > bestScore) { bestScore = score; found = number }
                }
            }
            found
        } catch (e: Exception) {
            null
        }
    }

    /** Opens the dialer with the number filled in. Never places the call itself. */
    fun dial(target: String): Boolean {
        val number = resolveNumber(target)
        val intent = if (number != null) {
            Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        } else {
            Intent(Intent.ACTION_DIAL)
        }
        return start(intent)
    }

    /** Opens a WhatsApp chat with the message text prefilled. The user taps Send. */
    fun whatsApp(target: String, message: String?): Boolean {
        val number = resolveNumber(target)
        val pkg = when {
            isInstalled("com.whatsapp") -> "com.whatsapp"
            isInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
            else -> null
        }
        if (number != null) {
            val digits = number.filter { it.isDigit() }
            var url = "https://wa.me/$digits"
            if (!message.isNullOrBlank()) url += "?text=" + Uri.encode(message)
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (start(intent)) return true
        }
        if (pkg != null) {
            return start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg))
        }
        return false
    }

    fun setAlarm(hour: Int, minute: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            .putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        return start(intent)
    }

    fun setTimer(seconds: Int): Boolean {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceIn(1, 24 * 3600))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            .putExtra(AlarmClock.EXTRA_MESSAGE, "Sokha timer")
        return start(intent)
    }

    fun flashlight(on: Boolean): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val back = cm.cameraIdList.firstOrNull { id ->
                val ch = cm.getCameraCharacteristics(id)
                ch.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    ch.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(back, on)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun volume(direction: String): Boolean {
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val stream = AudioManager.STREAM_MUSIC
            when (direction) {
                "up" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                "down" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                "mute" -> am.setStreamVolume(stream, 0, AudioManager.FLAG_SHOW_UI)
                "unmute" -> am.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                else -> return false
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun openAppNotificationSettings() {
        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
    }
}
