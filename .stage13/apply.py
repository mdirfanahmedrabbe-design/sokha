import pathlib

p = pathlib.Path("app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt")
src = p.read_text()

# 1. imports
old_imp = "import com.irfan.sokha.backup.BackupManager\n"
new_imp = ("import com.irfan.sokha.backup.BackupManager\n"
           "import com.irfan.sokha.apps.wa.WhatsAppAutomation\n"
           "import com.irfan.sokha.apps.wa.WhatsAppPolicy\n"
           "import com.irfan.sokha.apps.wa.AutoSendStore\n"
           "import com.irfan.sokha.apps.wa.WaCommand\n")
assert old_imp in src
src = src.replace(old_imp, new_imp, 1)

# 2. lazy fields
old_lf = "    val googleAuthManager by lazy { GoogleAuthManagerStub() }\n"
new_lf = ("    val googleAuthManager by lazy { GoogleAuthManagerStub() }\n"
          "    val waAutomation by lazy { WhatsAppAutomation(app) }\n"
          "    val autoSendStore by lazy { AutoSendStore(app) }\n"
          "    val appController by lazy { AppController(app) }\n")
assert old_lf in src
src = src.replace(old_lf, new_lf, 1)

# 3. pendingWaSend flag
old_flag = "    private var pendingWipeAll: Boolean = false\n"
new_flag = "    private var pendingWipeAll: Boolean = false\n    private var pendingWaSend: Pair<String, String>? = null\n"
assert old_flag in src
src = src.replace(old_flag, new_flag, 1)

# 4. clear pendingWaSend on No
old_no = """                ConfirmParser.isNo(text) -> {
                    pendingWipeAll = false
                    pendingActions = emptyList()"""
new_no = """                ConfirmParser.isNo(text) -> {
                    pendingWipeAll = false
                    pendingWaSend = null
                    pendingActions = emptyList()"""
assert old_no in src
src = src.replace(old_no, new_no, 1)

# 5. handle pendingWaSend on Yes (after wipe block)
old_yes = """                    if (wipe) {
                        scope.launch {
                            _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                            try { memoryStore.wipeAll() } catch (e: Exception) { }
                            try { instructionStore.clearAll() } catch (e: Exception) { }
                            auditLog.append("wipe_all", "ok")
                            speakThenListen(tr("সব স্থায়ী মেমরি ও নির্দেশনা মুছে ফেলা হয়েছে। চ্যাট ইতিহাস অপরিবর্তিত।", "All permanent memory and instructions wiped. Chat history unchanged."))
                        }
                        return
                    }
"""
new_yes = old_yes + """                    val waSend = pendingWaSend
                    pendingWaSend = null
                    if (waSend != null) {
                        scope.launch {
                            _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                            val status = waAutomation.sendMessage(waSend.first, waSend.second)
                            auditLog.append("wa_send", "${waSend.first}: ${waSend.second}")
                            speakThenListen(status)
                        }
                        return
                    }
"""
assert old_yes in src
src = src.replace(old_yes, new_yes, 1)

# 6. handle pendingWaSend in confirmPending button yes branch
old_cp = """        val gen = generation
        scope.launch { executeConfirmed(acts, gen) }"""
new_cp = """        val gen = generation
        val waSend2 = pendingWaSend
        pendingWaSend = null
        if (waSend2 != null) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val status = waAutomation.sendMessage(waSend2.first, waSend2.second)
                auditLog.append("wa_send", "${waSend2.first}: ${waSend2.second}")
                speakThenListen(status)
            }
            return
        }
        scope.launch { executeConfirmed(acts, gen) }"""
assert old_cp in src
src = src.replace(old_cp, new_cp, 1)

# 7. insert Stage 13 handlers before "return false" of handleStage7.
# Anchor: the last lines of handleStage7
old_anchor = """        // Team mode.
        if (n.contains("টিম") || n.lowercase().contains("team") || n.contains("এজেন্ট") && n.contains("করো")) {"""
# We need to insert before that. Use a marker earlier: handleStage7 ends with "return false\n    }\n"
# Insert before the Team mode block instead (safe, inside handleStage7).
handlers = r'''
        val isWa = n.contains("whatsapp") || n.contains("whats app") || n.contains("হোয়াটস") || n.contains("হোয়াটস্যাপ")

        // Stage 13: read WhatsApp messages.
        if (isWa && (n.contains("পড়") || n.contains("পড়ো") || n.contains("read"))) {
            val cmd = WhatsAppPolicy.parseCommand(text)
            val target = (cmd as? WaCommand.Read)?.target
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val blocked = waAutomation.refusalIfBlocked()
                if (blocked != null) { speakThenListen(blocked); return@launch }
                if (!target.isNullOrBlank()) waAutomation.openChat(target)
                val msgs = waAutomation.readMessages(15)
                val formatted = WhatsAppPolicy.formatMessageList(msgs, 15)
                auditLog.append("wa_read", target ?: "")
                if (formatted.isBlank()) speakThenListen(tr("কোনো মেসেজ পাওয়া যায়নি।", "No messages found."))
                else speakThenListen(tr("শেষ মেসেজ:\n$formatted", "Last messages:\n$formatted"))
            }
            return true
        }

        // Stage 13: reply to last message.
        if (n.contains("উত্তর দাও") || n.contains("reply")) {
            val cmd = WhatsAppPolicy.parseCommand(text)
            val target = (cmd as? WaCommand.Reply)?.target
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val blocked = waAutomation.refusalIfBlocked()
                if (blocked != null) { speakThenListen(blocked); return@launch }
                if (!target.isNullOrBlank()) waAutomation.openChat(target)
                val last = waAutomation.lastMessageText(1)
                if (last.isBlank()) { speakThenListen(tr("শেষ মেসেজ পাওয়া যায়নি।", "No last message.")); return@launch }
                if (WhatsAppPolicy.containsOtp(last)) { speakThenListen(tr("কোড/OTP মেসেজে উত্তর দেওয়া যাবে না।", "Cannot reply to code/OTP.")); return@launch }
                val key = KeyRotation.pick(prefs.keys, prefs.currentKeyId, System.currentTimeMillis())
                if (key == null) {
                    speakThenListen(tr("শেষ মেসেজ: $last. উত্তর কী দেব, বলুন।", "Last message: $last. What should I reply?"))
                } else {
                    runGemini("", gen, followUp = "Draft a short, polite reply to this message: $last. Reply with only the reply text.")
                }
            }
            return true
        }

        // Stage 13: send image.
        if (isWa && (n.contains("ছবি") || n.contains("image") || n.contains("photo") || n.contains("picture"))) {
            val cmd = WhatsAppPolicy.parseCommand(text)
            val target = (cmd as? WaCommand.SendImage)?.target
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val blocked = waAutomation.refusalIfBlocked()
                if (blocked != null) { speakThenListen(blocked); return@launch }
                val t = target.orEmpty()
                if (t.isNotBlank() && WhatsAppPolicy.isSensitiveChat(t)) { speakThenListen(tr("এই চ্যাটে ছবি পাঠানো যাবে না।", "Cannot send image to this chat.")); return@launch }
                val status = if (t.isNotBlank()) waAutomation.sendImage(t) else tr("কাকে পাঠাব, বলুন।", "Say who to send to.")
                auditLog.append("wa_send_image", t)
                speakThenListen(status)
            }
            return true
        }

        // Stage 13: send message with confirm.
        if (isWa && (n.contains("লিখো") || n.contains("লিখে") || n.contains("মেসেজ") || n.contains("message")) && !n.contains("পড়") && !n.contains("read")) {
            val cmd = WhatsAppPolicy.parseCommand(text)
            val send = cmd as? WaCommand.Send
            if (send != null && send.target.isNotBlank() && !send.message.isNullOrBlank()) {
                val target = send.target
                val message = send.message!!
                scope.launch {
                    _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                    val blocked = waAutomation.refusalIfBlocked()
                    if (blocked != null) { speakThenListen(blocked); return@launch }
                    if (WhatsAppPolicy.isSensitiveChat(target)) { speakThenListen(tr("এই চ্যাটে মেসেজ পাঠানো যাবে না।", "Cannot send to this chat.")); return@launch }
                    if (!WhatsAppPolicy.canSendToChat(target, message)) { speakThenListen(tr("টাকা/পেমেন্ট বা কোড পাঠানো যাবে না।", "Cannot send money/payment or code.")); return@launch }
                    val auto = autoSendStore.isAutoSend(target)
                    val trusted = auto
                    if (WhatsAppPolicy.shouldConfirm(auto, trusted)) {
                        pendingWaSend = Pair(target, message)
                        val prompt = WhatsAppPolicy.confirmCardText(target, message)
                        _state.update { it.copy(pendingConfirm = PendingConfirm(prompt)) }
                        speakThenListen(prompt)
                    } else {
                        val status = waAutomation.sendMessage(target, message)
                        auditLog.append("wa_send", "$target: $message")
                        speakThenListen(status)
                    }
                }
                return true
            }
        }

        // Stage 13: general app control.
        if (n.contains("অ্যাপে") && (n.contains("করো") || n.contains("কর"))) {
            val cmd = WhatsAppPolicy.parseCommand(text)
            val ac = cmd as? WaCommand.AppControl
            if (ac != null) {
                scope.launch {
                    _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                    val status = appController.doInApp(ac.app, ac.task)
                    auditLog.append("app_control", "${ac.app}: ${ac.task}")
                    speakThenListen(status)
                }
                return true
            }
        }

'''
assert old_anchor in src
src = src.replace(old_anchor, handlers + old_anchor, 1)

p.write_text(src)
print("DONE")
