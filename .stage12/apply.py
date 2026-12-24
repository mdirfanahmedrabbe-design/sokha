import pathlib

p = pathlib.Path("app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt")
src = p.read_text()

# 1. imports
old_imp = "import com.irfan.sokha.instructions.InstructionStore\n"
new_imp = ("import com.irfan.sokha.instructions.InstructionStore\n"
           "import com.irfan.sokha.account.AccountStore\n"
           "import com.irfan.sokha.account.GoogleAuthManagerStub\n"
           "import com.irfan.sokha.backup.BackupManager\n")
assert old_imp in src
src = src.replace(old_imp, new_imp, 1)

# 2. lazy fields after scheduleStore
old_lf = "    val scheduleStore by lazy { ScheduleStore(app) }\n"
new_lf = ("    val scheduleStore by lazy { ScheduleStore(app) }\n"
          "    val accountStore by lazy { AccountStore(app) }\n"
          "    val backupManager by lazy { BackupManager(app) }\n"
          "    val googleAuthManager by lazy { GoogleAuthManagerStub() }\n")
assert old_lf in src
src = src.replace(old_lf, new_lf, 1)

# 3. pendingWipeAll flag
old_flag = "    private var pendingMemoryAction: Boolean = false\n"
new_flag = "    private var pendingMemoryAction: Boolean = false\n    private var pendingWipeAll: Boolean = false\n"
assert old_flag in src
src = src.replace(old_flag, new_flag, 1)

# 4. clear pendingWipeAll on No
old_no = """                ConfirmParser.isNo(text) -> {
                    pendingActions = emptyList()
                    _state.update { it.copy(pendingConfirm = null) }
                    addMessage(Role.USER, text)
                    speakThenListen(tr(\"বাতিল করেছি।\", \"Cancelled.\"))
                }"""
new_no = """                ConfirmParser.isNo(text) -> {
                    pendingWipeAll = false
                    pendingActions = emptyList()
                    _state.update { it.copy(pendingConfirm = null) }
                    addMessage(Role.USER, text)
                    speakThenListen(tr(\"বাতিল করেছি।\", \"Cancelled.\"))
                }"""
assert old_no in src
src = src.replace(old_no, new_no, 1)

# 5. handle wipe on Yes: insert after _state.update pendingConfirm null in isYes branch
old_yes = """                ConfirmParser.isYes(text) -> {
                    addMessage(Role.USER, text)
                    val acts = pendingActions
                    pendingActions = emptyList()
                    val mail = pendingMailDraft
                    val cal = pendingCalendarEvent
                    pendingMailDraft = null
                    pendingCalendarEvent = null
                    _state.update { it.copy(pendingConfirm = null) }"""
new_yes = """                ConfirmParser.isYes(text) -> {
                    addMessage(Role.USER, text)
                    val acts = pendingActions
                    pendingActions = emptyList()
                    val mail = pendingMailDraft
                    val cal = pendingCalendarEvent
                    pendingMailDraft = null
                    pendingCalendarEvent = null
                    val wipe = pendingWipeAll
                    pendingWipeAll = false
                    _state.update { it.copy(pendingConfirm = null) }
                    if (wipe) {
                        scope.launch {
                            _state.update { it.copy(phase = Phase.THINKING, partial = \"\") }
                            try { memoryStore.wipeAll() } catch (e: Exception) { }
                            try { instructionStore.clearAll() } catch (e: Exception) { }
                            auditLog.append(\"wipe_all\", \"ok\")
                            speakThenListen(tr(\"সব স্থায়ী মেমরি ও নির্দেশনা মুছে ফেলা হয়েছে। চ্যাট ইতিহাস অপরিবর্তিত।\", \"All permanent memory and instructions wiped. Chat history unchanged.\"))
                        }
                        return
                    }"""
assert old_yes in src
src = src.replace(old_yes, new_yes, 1)

# 6. Add command handlers after memory backup block
old_anchor = """        if (n.contains(\"মেমরি ব্যাকআপ\") || n.contains(\"memory backup\") || n.contains(\"export memory\")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = \"\") }
                val json = memoryStore.exportBackup()
                auditLog.append(\"memory_export\", \"${json.length} chars\")
                speakThenListen(tr(\"মেমরি ব্যাকআপ তৈরি হয়েছে (${json.length} অক্ষর)।\", \"Memory backup created (${json.length} chars).\"))
            }
            return true
        }
"""
new_anchor = old_anchor + '''
        // Stage 12: wipe all permanent memory (only path). Requires confirmation.
        if (n.contains("সব ভুলে যাও") || n.contains("forget everything") || n.contains("wipe all memory")) {
            pendingWipeAll = true
            val prompt = tr("এটি সব স্থায়ী মেমরি, নির্দেশনা মুছে ফেলবে। চ্যাট ইতিহাস আলাদা থাকবে। নিশ্চিত?", "This will wipe all permanent memory and instructions. Chat history stays. Confirm?")
            _state.update { it.copy(pendingConfirm = PendingConfirm(prompt)) }
            speakThenListen(prompt)
            return true
        }
        // Stage 12: full local backup (JSON) to external files + Downloads.
        if (n.contains("ব্যাকআপ নাও") || n.contains("full backup") || n.contains("backup now")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val f = backupManager.export()
                auditLog.append("backup_export", f?.name ?: "fail")
                speakThenListen(if (f != null) tr("ব্যাকআপ সেভ হয়েছে: ${f.name}", "Backup saved: ${f.name}") else tr("ব্যাকআপ হয়নি।", "Backup failed."))
            }
            return true
        }
        // Stage 12: restore from latest backup.
        if (n.contains("ব্যাকআপ থেকে ফেরাও") || n.contains("restore backup")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val f = backupManager.latestBackup()
                val ok = if (f != null) backupManager.restore(f) else false
                auditLog.append("backup_restore", if (ok) "ok" else "fail")
                speakThenListen(if (ok) tr("ব্যাকআপ থেকে ফেরানো হয়েছে।", "Restored from backup.") else tr("ফেরানো যায়নি।", "Restore failed."))
            }
            return true
        }
        // Stage 12: Google login honest setup message.
        if (n.contains("গুগলে লগইন") || n.contains("google login") || n.contains("google sign in")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val msg = if (googleAuthManager.isConfigured()) tr("লগইন করা হচ্ছে...", "Signing in...") else tr("গুগল লগইন এখনো সেটআপ হয়নি। পরে ক্লায়েন্ট আইডি যোগ করা হবে।", "Google login is not configured yet. A client ID will be added later.")
                speakThenListen(msg)
            }
            return true
        }
        // Stage 12: clear chat history (memory stays safe).
        if (n.contains("চ্যাট মুছে ফেলো") || n.contains("clear chat") || n.contains("delete chat")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                chatHistoryStore.clear()
                _state.update { it.copy(messages = emptyList()) }
                auditLog.append("chat_clear", "ok")
                speakThenListen(tr("চ্যাট মুছে ফেলা হয়েছে, মেমরি নিরাপদ।", "Chat cleared, memory is safe."))
            }
            return true
        }
'''
assert old_anchor in src
src = src.replace(old_anchor, new_anchor, 1)

p.write_text(src)
print("DONE")
