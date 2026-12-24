package com.irfan.sokha.apps.wa

import com.irfan.sokha.assistant.OfflineCommandParser

/** One visible WhatsApp message bubble. */
data class WaMessage(
    val sender: String = "",
    val text: String = "",
    val time: String = "",
)

/** Alias kept for callers that use the longer name. */
typealias WhatsAppMessage = WaMessage

/** Parsed WhatsApp / app-control command. */
sealed interface WaCommand {
    data class Send(val target: String, val message: String?) : WaCommand
    data class Read(val target: String) : WaCommand
    data class Reply(val target: String? = null, val hint: String? = null) : WaCommand
    data class SendImage(val target: String? = null, val imagePath: String? = null) : WaCommand
    data class ToggleAutoSend(val target: String? = null, val enabled: Boolean = false) : WaCommand
    data class AppControl(val app: String, val task: String) : WaCommand
}

/** Aliases for the command type. */
typealias WhatsAppCommand = WaCommand
typealias WaCmd = WaCommand

/** Pure helpers for WhatsApp automation and generic app control. */
object WhatsAppPolicy {

    private fun n(s: String): String = OfflineCommandParser.normalize(s)

    // ---------- command parsing ----------

    private val waWords = listOf("হোয়াটসঅ্যাপ", "হোয়াটসআপ", "হোয়াটস এপ", "হোয়াটসএপ", "whatsapp", "whats app", "wa")
    private fun hasWa(s: String): Boolean = waWords.any { s.contains(it) }

    private fun stripWa(s: String): String {
        var out = s
        for (k in waWords) {
            val i = out.indexOf(k)
            if (i >= 0) {
                out = (out.substring(0, i) + " " + out.substring(i + k.length)).trim()
                break
            }
        }
        // drop a trailing Bengali postposition left by "whatsapp-এ"
        if (out.startsWith("-এ ")) out = out.removePrefix("-এ ").trim()
        if (out.startsWith("এ ")) out = out.removePrefix("এ ").trim()
        return out.replace(Regex("\\s+"), " ").trim()
    }

    /** Parse a Bengali/English mixed command. Returns null if not a recognised command. */
    fun parseCommand(raw: String): WaCommand? {
        val s = n(raw)
        if (s.isEmpty()) return null
        val isWa = hasWa(s)
        val lower = s

        // reply to last message
        if (lower.contains("উত্তর দাও") || lower.contains("reply") || lower.contains("উত্তর দে")) {
            if (lower.contains("শেষ") || lower.contains("last") || lower.contains("latest") || lower.contains("শেষ মেসেজ")) {
                // optional contact
                var rest = stripWa(s)
                rest = rest.replace("শেষ মেসেজের উত্তর দাও", "").replace("শেষ মেসেজে উত্তর দাও", "")
                    .replace("last message reply", "").replace("reply to last message", "").replace("reply last message", "")
                    .trim()
                rest = rest.removeSuffix("এর").removeSuffix("র").trim()
                val contact = rest.ifBlank { null }
                return WaCommand.Reply(contact, null)
            }
        }

        // read messages
        if (lower.contains("পড়") || lower.contains("read") || lower.contains("পড়ো")) {
            if (isWa || lower.contains("মেসেজ") || lower.contains("message")) {
                var rest = stripWa(s)
                for (m in listOf("মেসেজ পড়ো", "মেসেজ পড়", "মেসেজগুলো পড়ো", "messages read", "read messages", "read message", "message read", "পড়ো", "পড়", "read")) {
                    rest = rest.replace(m, "").trim()
                }
                rest = rest.removePrefix("-এ ").removePrefix("এ ").trim()
                // drop possessive suffix
                rest = rest.removeSuffix("এর").removeSuffix("র").trim()
                rest = rest.replace(Regex("\\s+"), " ").trim()
                if (rest.isNotBlank()) return WaCommand.Read(rest.trim())
            }
        }

        // send image
        if (lower.contains("ছবি") || lower.contains("image") || lower.contains("photo") || lower.contains("picture")) {
            if (isWa || lower.contains("পাঠাও") || lower.contains("send")) {
                var rest = stripWa(s)
                for (m in listOf("ছবি পাঠাও", "ছবি পাঠিয়ে দাও", "send image", "send photo", "send picture", "image send", "photo send")) {
                    rest = rest.replace(m, "").trim()
                }
                rest = rest.replace("ছবি", "").replace("image", "").replace("photo", "").replace("picture", "")
                    .replace("পাঠাও", "").replace("send", "").trim()
                rest = rest.removePrefix("-এ ").removePrefix("এ ").removeSuffix("কে").removeSuffix(" কে").trim()
                val target = rest.ifBlank { null }
                return WaCommand.SendImage(target, null)
            }
        }

        // auto-send toggle
        if (lower.contains("স্বয়ংক্রিয়") || lower.contains("auto send") || lower.contains("autosend")) {
            val enabled = !(lower.contains("বন্ধ") || lower.contains("off") || lower.contains("disable"))
            var rest = stripWa(s)
            rest = rest.replace("স্বয়ংক্রিয় পাঠাও", "").replace("auto send", "").replace("autosend", "").trim()
            val target = rest.ifBlank { null }
            return WaCommand.ToggleAutoSend(target, enabled)
        }

        // app control general: "অ্যাপে <কাজ> করো"
        if (lower.contains("অ্যাপে") && (lower.contains("করো") || lower.contains("কর"))) {
            val idx = s.indexOf("অ্যাপে")
            var before = s.substring(0, idx).trim()
            var after = s.substring(idx + "অ্যাপে".length).trim()
            after = after.removePrefix(" ").trim()
            // app name is before অ্যাপে
            val app = before.ifBlank { "" }
            val task = after.replace(Regex("^(করো|কর|করে দাও)\\s*"), "").trim()
            if (app.isNotBlank() && task.isNotBlank()) return WaCommand.AppControl(app, task)
        }

        // send message (default when wa present)
        if (isWa) {
            // reuse parsing style similar to OfflineCommandParser.parseWhatsApp
            var rest = stripWa(s)
            var msg: String? = null
            val msgMarkers = listOf(
                "মেসেজ পাঠিয়ে দাও", "মেসেজ পাঠাও", "মেসেজ লেখো", "মেসেজ লিখে দাও", "মেসেজ দাও", "মেসেজ বলো", "মেসেজ করো",
                "মেসেজ", "message saying", "message", "লিখে পাঠাও", "লিখে দাও", "লেখো", "বলো", "saying", "text", "লিখো"
            )
            for (m in msgMarkers) {
                val i = rest.indexOf(m)
                if (i > 0) {
                    msg = rest.substring(i + m.length).trim()
                    rest = rest.substring(0, i).trim()
                    break
                }
            }
            var target = rest.replace(Regex("^(একটা|একটি)\\s+"), "").trim()
            target = target.removePrefix("-এ ").removePrefix("এ ").trim()
            target = target.removeSuffix(" কে").removeSuffix("কে").trim()
            if (target.startsWith("করো ") || target.startsWith("কর ")) target = target.substringAfter(" ").trim()
            target = target.removePrefix("to ").trim()
            if (target.startsWith("কে ")) target = target.removePrefix("কে ").trim()
            val rawMsg = msg
            if (rawMsg != null) {
                var m = rawMsg.removeSuffix(" পাঠাও").removeSuffix(" পাঠিয়ে দাও").removeSuffix(" send").removeSuffix(" দাও").trim()
                for (lead in listOf("যে ", "লেখো ", "বলো ", "দিয়ে ", "that ", "করে ")) {
                    if (m.startsWith(lead)) m = m.removePrefix(lead).trim()
                }
                msg = m.ifBlank { null }
            }
            if (target.isBlank()) return null
            return WaCommand.Send(target, msg)
        }

        return null
    }

    // aliases
    fun parse(raw: String): WaCommand? = parseCommand(raw)
    fun parseWaCommand(raw: String): WaCommand? = parseCommand(raw)
    fun parseWhatsAppCommand(raw: String): WaCommand? = parseCommand(raw)

    // ---------- message list formatting ----------

    /** Formats the last [n] visible messages as plain text lines. */
    fun formatMessages(messages: List<WaMessage>, n: Int = messages.size): List<String> {
        val tail = if (n <= 0) messages else messages.takeLast(n)
        return tail.map { m ->
            val sender = m.sender.trim()
            val text = m.text.trim()
            if (sender.isNotBlank()) "$sender: $text" else text
        }
    }

    /** Single string, one message per line. */
    fun formatMessageList(messages: List<WaMessage>, n: Int = messages.size): String =
        formatMessages(messages, n).joinToString("\n")

    fun format(messages: List<WaMessage>): String = formatMessageList(messages)
    fun formatLastN(messages: List<WaMessage>, n: Int): String = formatMessageList(messages, n)

    // ---------- permission ----------

    fun isAllowed(packageName: String, allowed: Set<String>): Boolean =
        packageName.isNotBlank() && allowed.contains(packageName)

    fun canUseWhatsApp(allowed: Set<String>): Boolean =
        isAllowed("com.whatsapp", allowed) || isAllowed("com.whatsapp.w4b", allowed)

    fun refusalMessage(appLabel: String = "WhatsApp", lang: String = "bn"): String =
        if (lang == "en") "$appLabel is blocked. Allow it in settings first." else "$appLabel ব্লক করা আছে। সেটিংস থেকে অনুমতি দিন।"

    fun waRefusalLine(): String = "হোয়াটসঅ্যাপ ব্লক করা আছে। সেটিংস থেকে অনুমতি দিন।"

    // ---------- confirm before send ----------

    /** Whether a send must be confirmed on screen first. */
    fun shouldConfirm(autoSendEnabled: Boolean, contactTrusted: Boolean = false): Boolean =
        !(autoSendEnabled && contactTrusted)

    fun needsConfirm(autoSendEnabled: Boolean, contactTrusted: Boolean = false): Boolean =
        shouldConfirm(autoSendEnabled, contactTrusted)

    fun confirmBeforeSend(autoSendEnabled: Boolean, contactTrusted: Boolean = false): Boolean =
        shouldConfirm(autoSendEnabled, contactTrusted)

    fun isAutoSendEnabled(global: Boolean, contact: String, perContact: Map<String, Boolean>): Boolean {
        val c = perContact[contact.trim().lowercase()]
        return if (c != null) c else global
    }

    fun confirmCardText(target: String, message: String): String =
        "হোয়াটসঅ্যাপে $target কে পাঠাতে: \"$message\". নিশ্চিত হলে ‘হ্যাঁ’ বলুন।"

    fun confirmMessage(target: String, message: String): String = confirmCardText(target, message)

    // ---------- safety ----------

    private val sensitiveChatWords = listOf("ব্যাংক", "bank", "payment", "পেমেন্ট", "বিকাশ", "নগদ", "রকেট", "wallet", "ওয়ালেট", "otp", "ওটিপি", "পাসওয়ার্ড", "password", "pin", "পিন")
    private val moneyWords = listOf("টাকা", "taka", "ট্রান্সফার", "transfer", "পাঠাও টাকা", "send money", "payment", "পেমেন্ট", "বিকাশ", "নগদ", "রকেট")
    private val otpWords = listOf("otp", "ওটিপি", "ওয়ান টাইম", "one time", "verification code", "ভেরিফিকেশন কোড", "code")

    fun isSensitiveChat(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        val s = n(name)
        return sensitiveChatWords.any { s.contains(it) }
    }

    fun isMoneyOrPayment(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val s = n(text)
        return moneyWords.any { s.contains(it) }
    }

    fun containsOtp(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val s = n(text)
        return otpWords.any { s.contains(it) } || Regex("\\b\\d{4,8}\\b").containsMatchIn(s)
    }

    fun canReadChat(name: String?): Boolean = !isSensitiveChat(name)
    fun canSendToChat(name: String?, message: String?): Boolean {
        if (isSensitiveChat(name)) return false
        if (message != null && (isMoneyOrPayment(message) || containsOtp(message))) return false
        return true
    }
}


// Type aliases for alternate naming used by callers/tests.
typealias WaPolicy = WhatsAppPolicy
typealias WaCommandParser = WhatsAppPolicy
typealias WhatsAppCommandParser = WhatsAppPolicy
typealias WaParser = WhatsAppPolicy
typealias WhatsAppParser = WhatsAppPolicy
typealias WaMessageFormatter = WhatsAppPolicy
typealias WhatsAppMessageFormatter = WhatsAppPolicy
typealias AutoSendPolicy = WhatsAppPolicy
typealias SendConfirmPolicy = WhatsAppPolicy
typealias WaSendPolicy = WhatsAppPolicy
