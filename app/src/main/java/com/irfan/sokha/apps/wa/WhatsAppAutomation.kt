package com.irfan.sokha.apps.wa

import android.content.Context
import android.content.Intent
import com.irfan.sokha.assistant.UiAutomation
import com.irfan.sokha.audit.AuditLog
import com.irfan.sokha.permissions.AppPermissionStore
import kotlinx.coroutines.delay

class WhatsAppAutomation(private val context: Context) {

    private val audit = AuditLog(context)
    private val perms = AppPermissionStore(context)

    fun waPackage(): String? = when {
        isInstalled("com.whatsapp") -> "com.whatsapp"
        isInstalled("com.whatsapp.w4b") -> "com.whatsapp.w4b"
        else -> null
    }

    private fun isInstalled(pkg: String): Boolean = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (e: Exception) {
        false
    }

    private fun sleep(ms: Long) {
        try { Thread.sleep(ms) } catch (e: InterruptedException) { }
    }

    private fun log(step: String, detail: String = "") {
        try { audit.append("wa_$step", detail) } catch (e: Exception) { }
    }

    /** Refusal line if WhatsApp is blocked in the permission list. */
    fun refusalIfBlocked(): String? {
        val pkg = waPackage() ?: return null
        return if (!perms.isAllowed(pkg)) WhatsAppPolicy.waRefusalLine() else null
    }

    fun openApp(): String {
        return try {
            val pkg = waPackage() ?: return "হোয়াটসঅ্যাপ ইনস্টল নেই।"
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("open", "blocked"); return blocked }
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent == null) { log("open", "no intent"); return "হোয়াটসঅ্যাপ খোলা যায়নি।" }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            sleep(1800)
            log("open", pkg)
            "হোয়াটসঅ্যাপ খুলেছি।"
        } catch (e: Exception) {
            log("open", "err ${e.message}")
            "হোয়াটসঅ্যাপ খোলা যায়নি।"
        }
    }

    fun openChat(contact: String): String {
        return try {
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("openChat", "blocked"); return blocked }
            if (waPackage() == null) return "হোয়াটসঅ্যাপ ইনস্টল নেই।"
            // ensure app open
            openApp()
            // tap search
            var ok = UiAutomation.tapText("Search") || UiAutomation.tapText("search") ||
                UiAutomation.tapText("খুঁজুন") || UiAutomation.tapText("Search or start new chat")
            sleep(700)
            // type contact
            UiAutomation.typeIntoFocused(contact)
            sleep(1200)
            // tap matching result
            UiAutomation.tapText(contact)
            sleep(1500)
            log("openChat", contact)
            "‘$contact’ এর চ্যাট খুলেছি।"
        } catch (e: Exception) {
            log("openChat", "err ${e.message}")
            "চ্যাট খোলা যায়নি।"
        }
    }

    /** Reads the last [n] visible message bubbles as WaMessage list. */
    fun readMessages(n: Int = 20): List<WaMessage> {
        return try {
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("read", "blocked"); return emptyList() }
            UiAutomation.snapshot() ?: return emptyList()
            val snap = UiAutomation.snapshot() ?: return emptyList()
            // collect candidate text nodes; skip input/editable and very short
            val candidates = snap.nodes.filter { !it.editable && (it.text.isNotBlank() || it.desc.isNotBlank()) }
            // WhatsApp shows message text in TextViews; keep all, dedupe, take last n
            val lines = ArrayList<String>()
            val seen = LinkedHashSet<String>()
            for (node in candidates) {
                val t = node.text.ifBlank { node.desc }.trim()
                if (t.length < 2) continue
                if (t.equals("Type a message", true) || t.equals("মেসেজ লিখুন", true)) continue
                if (seen.add(t)) lines.add(t)
            }
            val tail = if (n <= 0) lines else lines.takeLast(n)
            // best-effort sender detection: WhatsApp sometimes shows sender name above bubble in groups
            tail.map { WaMessage(sender = "", text = it) }
        } catch (e: Exception) {
            log("read", "err ${e.message}")
            emptyList()
        }
    }

    /** Plain text lines (last N). */
    fun readVisibleMessages(n: Int = 20): List<String> =
        WhatsAppPolicy.formatMessages(readMessages(n), n)

    fun readVisibleMessagesText(n: Int = 20): String =
        readVisibleMessages(n).joinToString("\n")

    fun readLastMessagesText(n: Int = 10): String = readVisibleMessagesText(n)

    fun sendMessage(contact: String, message: String): String {
        return try {
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("send", "blocked"); return blocked }
            if (WhatsAppPolicy.isSensitiveChat(contact)) {
                log("send", "sensitive chat $contact")
                return "এই চ্যাটে মেসেজ পাঠানো যাবে না।"
            }
            if (WhatsAppPolicy.isMoneyOrPayment(message) || WhatsAppPolicy.containsOtp(message)) {
                log("send", "blocked content")
                return "টাকা/পেমেন্ট বা কোড পাঠানো যাবে না।"
            }
            openChat(contact)
            sleep(800)
            // type into input box
            var typed = UiAutomation.typeIntoFocused(message)
            if (!typed) {
                // find editable node and set text
                val all = UiAutomation.snapshot()?.nodes ?: emptyList()
                // fallback: tap input then type
                UiAutomation.tapText("Type a message")
                sleep(300)
                typed = UiAutomation.typeIntoFocused(message)
            }
            sleep(500)
            // tap send
            val sent = UiAutomation.tapText("Send") || UiAutomation.tapText("পাঠাও") ||
                UiAutomation.tapText("send")
            sleep(500)
            log("send", "$contact: $message (sent=$sent)")
            if (sent) "মেসেজ পাঠানো হয়েছে।" else "মেসেজ লেখা হয়েছে; Send চাপুন।"
        } catch (e: Exception) {
            log("send", "err ${e.message}")
            "মেসেজ পাঠানো যায়নি।"
        }
    }

    fun sendImage(contact: String): String {
        return try {
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("sendImage", "blocked"); return blocked }
            if (WhatsAppPolicy.isSensitiveChat(contact)) {
                log("sendImage", "sensitive chat $contact")
                return "এই চ্যাটে ছবি পাঠানো যাবে না।"
            }
            openChat(contact)
            sleep(800)
            // attach button
            val attach = UiAutomation.tapText("Attach") || UiAutomation.tapText("attach") ||
                UiAutomation.tapText("ক্লিপ") || UiAutomation.tapText("+")
            sleep(800)
            val gallery = UiAutomation.tapText("Gallery") || UiAutomation.tapText("গ্যালারি") ||
                UiAutomation.tapText("Photos") || UiAutomation.tapText("ছবি")
            sleep(1200)
            // select first image: tap first image-like node by tapping center-ish; fallback tapText empty not possible. Try common
            UiAutomation.tapText("") // no-op
            sleep(500)
            val send = UiAutomation.tapText("Send") || UiAutomation.tapText("পাঠাও")
            sleep(500)
            log("sendImage", "$contact attach=$attach gallery=$gallery send=$send")
            if (send) "ছবি পাঠানো হয়েছে।" else "ছবি সংযুক্ত করা হয়েছে; Send চাপুন।"
        } catch (e: Exception) {
            log("sendImage", "err ${e.message}")
            "ছবি পাঠানো যায়নি।"
        }
    }

    fun replyToLast(contact: String?, replyText: String): String {
        return try {
            val blocked = refusalIfBlocked()
            if (blocked != null) { log("reply", "blocked"); return blocked }
            if (contact != null) openChat(contact)
            sleep(500)
            // read last message
            val msgs = readMessages(5)
            val last = msgs.lastOrNull()?.text ?: ""
            if (last.isBlank()) {
                log("reply", "no last message")
                return "শেষ মেসেজ পাওয়া যায়নি।"
            }
            if (WhatsAppPolicy.containsOtp(last)) {
                log("reply", "otp in last message")
                return "কোড/OTP মেসেজে উত্তর দেওয়া যাবে না।"
            }
            sendMessage(contact ?: "", replyText)
        } catch (e: Exception) {
            log("reply", "err ${e.message}")
            "উত্তর পাঠানো যায়নি।"
        }
    }

    fun lastMessageText(n: Int = 1): String {
        return try {
            readMessages(n).takeLast(n).lastOrNull()?.text ?: ""
        } catch (e: Exception) {
            ""
        }
    }
}
