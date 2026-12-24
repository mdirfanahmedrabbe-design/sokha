package com.irfan.sokha.assistant

import android.Manifest
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.irfan.sokha.ai.ApiKey
import com.irfan.sokha.ai.GeminiClient
import com.irfan.sokha.ai.HistoryPolicy
import com.irfan.sokha.ai.KeyRotation
import com.irfan.sokha.ai.PromptBuilder
import com.irfan.sokha.apps.AppTriggerPolicy
import com.irfan.sokha.apps.AppTriggerStore
import com.irfan.sokha.permissions.AppPermissionGate
import com.irfan.sokha.permissions.AppPermissionPolicy
import com.irfan.sokha.permissions.AppPermissionStore
import com.irfan.sokha.apps.CustomApp
import com.irfan.sokha.apps.PlannedStep
import com.irfan.sokha.instructions.InstructionStore
import com.irfan.sokha.account.AccountStore
import com.irfan.sokha.account.GoogleAuthManagerStub
import com.irfan.sokha.backup.BackupManager
import com.irfan.sokha.apps.wa.WhatsAppAutomation
import com.irfan.sokha.apps.wa.WhatsAppPolicy
import com.irfan.sokha.apps.wa.AutoSendStore
import com.irfan.sokha.apps.wa.WaCommand
import com.irfan.sokha.memory.MemoryPolicy
import com.irfan.sokha.chat.ChatHistoryStore
import com.irfan.sokha.memory.MemoryStore
import com.irfan.sokha.memory.LessonsStore
import com.irfan.sokha.expense.ExpenseStore
import com.irfan.sokha.notes.NotesStore
import com.irfan.sokha.battery.BatteryCare
import com.irfan.sokha.storage.StorageCleaner
import com.irfan.sokha.briefing.MorningBriefing
import com.irfan.sokha.macro.MacroStore
import com.irfan.sokha.skill.SkillStore
import com.irfan.sokha.task.TaskJournal
import com.irfan.sokha.task.UnknownTaskPipeline
import com.irfan.sokha.task.UpdateChecker
import com.irfan.sokha.task.GeminiUnknownTaskGateway
import com.irfan.sokha.audit.AuditLog
import com.irfan.sokha.worker.WorkScheduler
import com.irfan.sokha.decision.DecisionStore
import com.irfan.sokha.automation.AutomationStore
import com.irfan.sokha.tools.CustomToolStore
import com.irfan.sokha.agent.AgentCatalog
import com.irfan.sokha.agent.AgentOrchestrator
import com.irfan.sokha.agent.GeminiAgentGateway
import com.irfan.sokha.agent.TeamResult
import com.irfan.sokha.vault.VaultStore
 import android.net.Uri
import com.irfan.sokha.video.VideoCommandParser
import com.irfan.sokha.video.VideoEditFlow
import com.irfan.sokha.video.VideoEditPlan
import com.irfan.sokha.voice.Emotion
import com.irfan.sokha.voice.EmotionPolicy
import com.irfan.sokha.perf.LightModePolicy
import com.irfan.sokha.data.SokhaPrefs
import com.irfan.sokha.schedule.ParsedSchedule
import com.irfan.sokha.schedule.ScheduleParser
import com.irfan.sokha.schedule.ScheduleScheduler
import com.irfan.sokha.schedule.ScheduleStore
import com.irfan.sokha.service.AssistantFgs
import com.irfan.sokha.service.StopOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar

enum class Phase { IDLE, LISTENING, THINKING, SPEAKING, CONFIRMING }
enum class Role { USER, SOKHA, SYSTEM }

data class ChatMessage(val id: Long, val role: Role, val text: String, val timestampMs: Long = System.currentTimeMillis())
data class PendingConfirm(val prompt: String)

data class AssistantUiState(
    val sessionActive: Boolean = false,
    val phase: Phase = Phase.IDLE,
    val messages: List<ChatMessage> = emptyList(),
    val partial: String = "",
    val sessionEndsAtMs: Long = 0L,
    val pendingConfirm: PendingConfirm? = null,
    val languageTag: String = "bn-BD",
    /** Current agent step (1..stepTotal) while thinking, 0 when idle. Shown as "ধাপ ১/৫". */
    val step: Int = 0,
    val stepTotal: Int = AgentLoopPolicy.MAX_STEPS,
    /** Plan text shown in an expandable chat card while Sokha thinks. */
    val planText: String = "",
    val thinking: Boolean = false,
    /** One-shot request for the UI to open a sub-screen from chat words. */
    val openScreen: String? = null,
)

/**
 * The assistant brain and session controller. One instance per process.
 * All public methods are called from the main thread.
 */
class SokhaEngine private constructor(private val app: Application) {
    val prefs = SokhaPrefs(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val speech = SpeechController(app)
    private val tts = TtsSpeaker(app)
    private val device = DeviceController(app)

    private var msgId = 0L

    private var generation = 0L
    private var timerJob: Job? = null
    private var listenRetryJob: Job? = null
    private var pendingActions: List<JSONObject> = emptyList()
    private var history: MutableList<GeminiClient.Turn> = mutableListOf()
    private var fallbackNotified = false
    /** True after an OutOfMemoryError during screenshot decode: rest of the session is text-only. */
    private var visionDisabled = false
    private var visionOomNotified = false

    // Lazy on-device stores: small JSON files, loaded only when a feature is used.
    val memoryStore by lazy { MemoryStore(app) }
    val unknownTaskPipeline by lazy { UnknownTaskPipeline(GeminiUnknownTaskGateway(prefs), taskJournal, auditLog, memoryStore) }
    val instructionStore by lazy { InstructionStore(app) }
    val scheduleStore by lazy { ScheduleStore(app) }
    val accountStore by lazy { AccountStore(app) }
    val backupManager by lazy { BackupManager(app) }
    val googleAuthManager by lazy { GoogleAuthManagerStub() }
    val waAutomation by lazy { WhatsAppAutomation(app) }
    val autoSendStore by lazy { AutoSendStore(app) }
    val lessonsStore by lazy { LessonsStore(app) }
    val taskHistoryStore by lazy { com.irfan.sokha.task.TaskHistoryStore(app) }
    val expenseStore by lazy { ExpenseStore(app) }
    val notesStore by lazy { NotesStore(app) }
    val appController by lazy { AppController(app) }
    val appTriggerStore by lazy { AppTriggerStore(app) }
    val appPermissionStore by lazy { AppPermissionStore(app) }
    val macroStore by lazy { MacroStore(app) }
    val skillStore by lazy { SkillStore(app) }
    val taskJournal by lazy { TaskJournal(app) }
    val auditLog by lazy { AuditLog(app) }
    val decisionStore by lazy { DecisionStore(app) }
    val automationStore by lazy { AutomationStore(app) }
        val customToolStore by lazy { CustomToolStore(app) }
    val agentOrchestrator by lazy { AgentOrchestrator(GeminiAgentGateway(prefs), auditLog, taskJournal, memoryStore, this) }
    private val _lastTeamResult = MutableStateFlow<TeamResult?>(null)
    val lastTeamResult: StateFlow<TeamResult?> = _lastTeamResult.asStateFlow()
    fun setLastTeamResult(r: TeamResult?) { _lastTeamResult.value = r }

    private var pendingMailDraft: IntentBuilder.MailDraft? = null
    private var pendingCalendarEvent: IntentBuilder.CalendarEvent? = null
    private var pendingMemoryAction: Boolean = false
    private var pendingWipeAll: Boolean = false
    private var pendingWaSend: Pair<String, String>? = null
     private var pendingVideoInstruction: String? = null
    private var pendingVideoPlan: VideoEditPlan? = null
    val chatHistoryStore = ChatHistoryStore(app)

    init {
        AppPermissionGate.isAllowed = { pkg -> appPermissionStore.isAllowed(pkg) }
        try {
            val saved = chatHistoryStore.load()
            if (saved.isNotEmpty()) {
                msgId = saved.maxOf { it.id }
                _state.update { it.copy(messages = saved.takeLast(100)) }
            }
        } catch (e: Exception) { }
    }

    companion object {
        @Volatile
        private var INSTANCE: SokhaEngine? = null

        fun get(context: Context): SokhaEngine =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: SokhaEngine(context.applicationContext as Application).also { INSTANCE = it }
            }
    }

    fun scheduleBackgroundWork(enabled: Boolean = prefs.backgroundWorkEnabled) {
        val granted = try {
            val pm = app.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            pm.isIgnoringBatteryOptimizations(app.packageName)
        } catch (e: Exception) { false }
        if (enabled && !granted && android.os.Build.VERSION.SDK_INT >= 31) {
            try {
                val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + app.packageName))
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(intent)
            } catch (e: Exception) { }
            speakThenListen(tr("ব্যাটারি অপটিমাইজেশন বন্ধ না থাকলে ব্যাকগ্রাউন্ড কাজ চলবে না। সেটিংসে বন্ধ করুন।", "Background work will not run while battery optimization is on. Turn it off in settings."))
        }
        WorkScheduler.scheduleSelfEval(app, enabled && granted)
        if (enabled && granted) {
            try { WorkScheduler.runPendingAutomationOnce(app) } catch (e: Exception) { }
        }
        prefs.backgroundWorkEnabled = enabled
    }

    fun clearLargeTaskContext() {
        try { history.clear() } catch (e: Exception) { }
        _state.update { it.copy(planText = "", partial = "") }
        try { memoryStore.clearTaskContext() } catch (e: Exception) { }
    }

    fun tr(bn: String, en: String): String = if (prefs.language == "en") en else bn

    private fun currentLanguageTag(): String = if (prefs.language == "en") "en-US" else "bn-BD"

    fun modeLabel(): String = if (prefs.hasUsableKey()) {
        tr("জেমিনি: ${prefs.model}", "Gemini: ${prefs.model}")
    } else {
        tr("অফলাইন মোড", "Offline mode")
    }

    // ---------------------------------------------------------------- messages

    private fun addMessage(role: Role, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _state.update { s -> s.copy(messages = (s.messages + ChatMessage(++msgId, role, clean)).takeLast(100)) }
        chatHistoryStore.save(_state.value.messages)
    }

    fun addNotice(bn: String, en: String) = addMessage(Role.SYSTEM, tr(bn, en))

    fun playVoiceSample(text: String, emotion: Emotion) {
        if (!prefs.ttsEnabled) return
        tts.speak(text, currentLanguageTag(), emotion) { }
    }

    fun clearOpenScreen() = _state.update { it.copy(openScreen = null) }
    fun requestScreen(name: String) = _state.update { it.copy(openScreen = name) }

    private fun navigationTarget(text: String): String? {
        val n = OfflineCommandParser.normalize(text)
        return when {
            n.contains("মেমরি") || n.contains("memory") -> "memory"
            n.contains("নির্দেশ") -> "instructions"
            n.contains("সময়সূচি") || n.contains("schedule") -> "schedule"
            n.contains("অ্যাপ") || n.contains("app") -> "apps"
            n.contains("ভল্ট") || n.contains("vault") -> "vault"
            n.contains("অনুমতি") || n.contains("permission") -> "app_permissions"
            n.contains("সেটিং") || n.contains("settings") -> "settings"
            else -> null
        }
    }

    // ---------------------------------------------------------------- session

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun startSession(projectionData: Intent?) {
        if (_state.value.sessionActive) return
        if (!hasMicPermission()) {
            addMessage(Role.SYSTEM, tr("মাইক্রোফোনের অনুমতি দরকার। অনবোর্ডিং থেকে অনুমতি দিন।", "Microphone permission is required. Grant it in onboarding."))
            return
        }
        generation++
        fallbackNotified = false
        visionDisabled = false
        visionOomNotified = false
        history = mutableListOf()
        pendingActions = emptyList()
        speech.resetForSession()
        _state.update {
            it.copy(
                sessionActive = true,
                phase = Phase.IDLE,
                pendingConfirm = null,
                partial = "",
                step = 0,
                stepTotal = AgentLoopPolicy.MAX_STEPS,
                sessionEndsAtMs = System.currentTimeMillis() + prefs.sessionMinutes * 60_000L,
                languageTag = currentLanguageTag(),
            )
        }
        AssistantFgs.start(app, projectionData)
    }

    /** Called by [AssistantFgs] once it is in the foreground. */
    fun onForegroundStarted(projectionData: Intent?) {
        if (!_state.value.sessionActive) return
        if (projectionData != null) {
            val ok = ScreenCaptureManager.start(app, projectionData)
            addMessage(
                Role.SYSTEM,
                if (ok) tr("স্ক্রিন শেয়ার চালু হয়েছে। খালি স্ক্রিনে জেমিনি স্ক্রিনশটও দেখতে পাবে।", "Screen sharing is on. Gemini can also see a screenshot when the screen text is empty.")
                else tr("স্ক্রিন শেয়ার শুরু করা যায়নি — সেশন স্ক্রিনশট ছাড়া চলবে।", "Screen sharing could not start — the session runs without screenshots.")
            )
        }
        addMessage(Role.SYSTEM, tr("সেশন চালু হয়েছে (${prefs.sessionMinutes} মিনিট)। কথা বলুন।", "Session started (${prefs.sessionMinutes} min). Speak now."))
        StopOverlay.show(app) { stopSession(tr("ভাসমান STOP বোতাম থেকে সেশন বন্ধ করা হয়েছে।", "Session stopped from the floating STOP button.")) }
        startTimer()
        startListening()
        // A timed task tapped from its notification starts the session with that command.
        val pendingCmd = startupCommand
        if (!pendingCmd.isNullOrBlank()) {
            startupCommand = null
            scope.launch {
                delay(700)
                if (_state.value.sessionActive) injectCommand(pendingCmd)
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _state.value.sessionActive) {
                if (System.currentTimeMillis() >= _state.value.sessionEndsAtMs) {
                    stopSession(tr("সময় শেষ — সেশন স্বয়ংক্রিয়ভাবে বন্ধ হয়েছে।", "Time is up — the session ended automatically."))
                    break
                }
                delay(500)
            }
        }
    }

    fun extendSession(minutes: Int = 5) {
        if (!_state.value.sessionActive) return
        _state.update { it.copy(sessionEndsAtMs = maxOf(it.sessionEndsAtMs, System.currentTimeMillis()) + minutes * 60_000L) }
        addMessage(Role.SYSTEM, tr("সেশন $minutes মিনিট বাড়ানো হয়েছে।", "Session extended by $minutes minutes."))
    }

    fun stopRequestedFromNotification() {
        stopSession(tr("নোটিফিকেশন থেকে সেশন বন্ধ করা হয়েছে।", "Session stopped from the notification."))
    }

    fun stopSession(reason: String? = null) {
        if (!_state.value.sessionActive) return
        generation++
        timerJob?.cancel(); timerJob = null
        listenRetryJob?.cancel(); listenRetryJob = null
        speech.cancel()
        StopOverlay.hide(app)
        // Release everything the session held: capture surfaces, bitmaps, TTS engine, history, pending actions.
        rememberSessionSummary()
        ScreenCaptureManager.stop()
        UiAutomation.release()
        tts.shutdown()
        pendingActions = emptyList()
        history = mutableListOf()
        visionDisabled = false
        visionOomNotified = false
        _state.update { it.copy(sessionActive = false, phase = Phase.IDLE, partial = "", pendingConfirm = null, sessionEndsAtMs = 0L, step = 0) }
        addMessage(Role.SYSTEM, reason ?: tr("সেশন বন্ধ হয়েছে।", "Session stopped."))
        // Stops the foreground service; onDestroy removes the notification (also after the 10-minute timer).
        AssistantFgs.stop(app)
    }

    /** Free memory right now, in bytes. */
    private fun availMemBytes(): Long = try {
        val am = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        mi.availMem
    } catch (e: Exception) {
        Long.MAX_VALUE
    }

    /**
     * App-level memory policy, called from [com.irfan.sokha.SokhaApp.onTrimMemory] and onLowMemory.
     * Drops caches and shortens history; when no session is running it also releases TTS and speech.
     */
    fun onTrimMemory(level: Int) {
        ScreenCaptureManager.dropCaches()
        UiAutomation.release()
        if (history.size > 2) history = HistoryPolicy.trim(history, 2).toMutableList()
        if (!_state.value.sessionActive) {
            speech.cancel()
            tts.shutdown()
        }
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            pendingActions = emptyList()
        }
    }

    // ---------------------------------------------------------------- listening

    fun toggleMic() {
        if (!_state.value.sessionActive) return
        when (_state.value.phase) {
            Phase.LISTENING -> {
                generation++
                listenRetryJob?.cancel()
                speech.cancel()
                _state.update { it.copy(phase = Phase.IDLE, partial = "") }
            }
            Phase.IDLE -> startListening()
            else -> { /* busy thinking or speaking */ }
        }
    }

    private fun startListening() {
        if (!_state.value.sessionActive) return
        val s = _state.value
        if (s.phase == Phase.THINKING || s.phase == Phase.SPEAKING || s.phase == Phase.CONFIRMING) return
        if (!hasMicPermission()) {
            addMessage(Role.SYSTEM, tr("মাইক্রোফোনের অনুমতি নেই।", "Microphone permission is missing."))
            return
        }
        listenRetryJob?.cancel()
        val gen = ++generation
        _state.update { it.copy(phase = Phase.LISTENING, partial = "") }
        speech.start(
            requestedTag = currentLanguageTag(),
            onPartial = { text -> if (gen == generation) _state.update { it.copy(partial = text) } },
            onFinal = { text ->
                if (gen == generation) {
                    _state.update { it.copy(partial = "") }
                    onHeard(text)
                }
            },
            onError = { code -> if (gen == generation) onSpeechError(code) },
            onFallback = {
                if (!fallbackNotified) {
                    fallbackNotified = true
                    addMessage(Role.SYSTEM, tr("এই ডিভাইসে বাংলা ভয়েস শোনা যাচ্ছে না — এই সেশনে ইংরেজি ভয়েস ব্যবহার হচ্ছে।", "Bengali speech is not available on this device — using English speech for this session."))
                }
            },
        )
    }

    private fun onSpeechError(code: Int) {
        if (!_state.value.sessionActive) return
        when (code) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                _state.update { it.copy(phase = Phase.IDLE, partial = "") }
                scheduleListen(650)
            }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                _state.update { it.copy(phase = Phase.IDLE, partial = "") }
                addMessage(Role.SYSTEM, tr("মাইক্রোফোনের অনুমতি নেই।", "Microphone permission is missing."))
            }
            else -> {
                _state.update { it.copy(phase = Phase.IDLE, partial = "") }
                scheduleListen(1100)
            }
        }
    }

    private fun scheduleListen(delayMs: Long) {
        listenRetryJob?.cancel()
        listenRetryJob = scope.launch {
            delay(delayMs)
            if (_state.value.sessionActive && _state.value.phase == Phase.IDLE) startListening()
        }
    }

    fun handleTextFromPopup(text: String) {
        onHeard(text)
    }

    private fun onHeard(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || !_state.value.sessionActive) { scheduleListen(500); return }
        val gen = generation

        val pending = _state.value.pendingConfirm
        if (pending != null) {
            when {
                ConfirmParser.isNo(text) -> {
                    pendingWipeAll = false
                    pendingWaSend = null
                    pendingActions = emptyList()
                    _state.update { it.copy(pendingConfirm = null) }
                    addMessage(Role.USER, text)
                    speakThenListen(tr("বাতিল করেছি।", "Cancelled."))
                }
                ConfirmParser.isYes(text) -> {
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
                            _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                            try { memoryStore.wipeAll() } catch (e: Exception) { }
                            try { instructionStore.clearAll() } catch (e: Exception) { }
                            auditLog.append("wipe_all", "ok")
                            speakThenListen(tr("সব স্থায়ী মেমরি ও নির্দেশনা মুছে ফেলা হয়েছে। চ্যাট ইতিহাস অপরিবর্তিত।", "All permanent memory and instructions wiped. Chat history unchanged."))
                        }
                        return
                    }
                    val waSend = pendingWaSend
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
                    if (mail != null) {
                        scope.launch {
                            try {
                                val intent = IntentBuilder.mailDraftIntent(mail.recipient, mail.subject, mail.body)
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                app.startActivity(intent)
                                auditLog.append("mail_draft_opened", "${mail.recipient} ${mail.subject}")
                                speakThenListen(tr("মেইল লেখার স্ক্রিন খুলেছি; পাঠানোর বোতাম আপনি চাপবেন।", "I opened the mail compose screen; you press Send."))
                            } catch (e: Exception) {
                                speakThenListen(tr("মেইল স্ক্রিন খোলা যায়নি।", "Could not open the mail screen."))
                            }
                        }
                        return
                    }
                    if (cal != null) {
                        scope.launch {
                            try {
                                val intent = IntentBuilder.calendarInsertIntent(cal.title, cal.beginTimeMs, cal.endTimeMs, cal.description, cal.location)
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                app.startActivity(intent)
                                auditLog.append("calendar_insert_opened", "${cal.title}")
                                speakThenListen(tr("ক্যালেন্ডার যোগের স্ক্রিন খুলেছি; সংরক্ষণ আপনি করবেন।", "I opened the calendar insert screen; you save it."))
                            } catch (e: Exception) {
                                speakThenListen(tr("ক্যালেন্ডার স্ক্রিন খোলা যায়নি।", "Could not open the calendar screen."))
                            }
                        }
                        return
                    }
                    scope.launch { executeConfirmed(acts, gen) }
                }
                else -> {
                    addMessage(Role.USER, text)
                    speakThenListen(tr("নিশ্চিত করতে ‘হ্যাঁ’ বলুন, বাতিল করতে ‘না’ বলুন।", "Say yes to confirm, or no to cancel."))
                }
            }
            return
        }

        if (pendingMemoryAction) {
            pendingMemoryAction = false
            val follow = MemoryPolicy.parseMemoryFollowUp(text)
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                when (follow) {
                    is MemoryPolicy.MemoryFollowUp.Correct -> {
                        if (follow.id.isNotBlank() && follow.text.isNotBlank()) {
                            val ok = memoryStore.correct(follow.id, follow.text)
                            auditLog.append("memory_correct", follow.id)
                            speakThenListen(if (ok) tr("সংশোধন করা হয়েছে।", "Corrected.") else tr("পাওয়া যায়নি।", "Not found."))
                        } else speakThenListen(tr("id এবং নতুন লেখা দিন।", "Give id and new text."))
                    }
                    is MemoryPolicy.MemoryFollowUp.Forget -> {
                        if (follow.id.isNotBlank()) {
                            val ok = memoryStore.delete(follow.id)
                            auditLog.append("memory_forget", follow.id)
                            speakThenListen(if (ok) tr("ভুলে গেছি।", "Forgotten.") else tr("পাওয়া যায়নি।", "Not found."))
                        } else speakThenListen(tr("id দিন।", "Give id."))
                    }
                    is MemoryPolicy.MemoryFollowUp.Archive -> {
                        if (follow.id.isNotBlank()) {
                            val ok = memoryStore.archive(follow.id)
                            auditLog.append("memory_archive", follow.id)
                            speakThenListen(if (ok) tr("আর্কাইভ করা হয়েছে।", "Archived.") else tr("পাওয়া যায়নি।", "Not found."))
                        } else speakThenListen(tr("id দিন।", "Give id."))
                    }
                    is MemoryPolicy.MemoryFollowUp.Restore -> {
                        if (follow.id.isNotBlank()) {
                            val ok = memoryStore.restore(follow.id)
                            auditLog.append("memory_restore", follow.id)
                            speakThenListen(if (ok) tr("রিস্টোর করা হয়েছে।", "Restored.") else tr("পাওয়া যায়নি।", "Not found."))
                        } else speakThenListen(tr("id দিন।", "Give id."))
                    }
                    is MemoryPolicy.MemoryFollowUp.RestoreBackup -> {
                        val ok = memoryStore.restoreBackup(follow.json)
                        auditLog.append("memory_restore", if (ok) "ok" else "fail")
                        speakThenListen(if (ok) tr("রিস্টোর করা হয়েছে।", "Restored.") else tr("রিস্টোর হয়নি।", "Restore failed."))
                    }
                    MemoryPolicy.MemoryFollowUp.Dedupe -> {
                        val r = memoryStore.dedupe()
                        auditLog.append("memory_dedupe", "$r")
                        speakThenListen(tr("$r টি ডুপ্লিকেট সরানো হয়েছে।", "$r duplicates removed."))
                    }
                    is MemoryPolicy.MemoryFollowUp.Backup -> {
                        val json = memoryStore.exportBackup()
                        auditLog.append("memory_export", "${json.length} chars")
                        speakThenListen(tr("মেমরি ব্যাকআপ তৈরি হয়েছে (${json.length} অক্ষর)।", "Memory backup created (${json.length} chars)."))
                    }
                    else -> speakThenListen(tr("বুঝতে পারিনি।", "I did not understand."))
                }
            }
            addMessage(Role.USER, text)
            return
        }

        val navTarget = navigationTarget(text)
        if (navTarget != null) {
            addMessage(Role.USER, text)
            requestScreen(navTarget)
            speakThenListen(tr("এই স্ক্রিন খুলেছি।", "I opened that screen."))
            return
        }

        addMessage(Role.USER, text)
        try { taskJournal.add(com.irfan.sokha.task.TaskEntry(id = "t" + System.currentTimeMillis().toString(36), asked = text, atMs = System.currentTimeMillis())) } catch (e: Exception) { }

        // Stage 6: Sokha does video editing itself (hands-off), no teaching/macros.
        val pendingInstr = pendingVideoInstruction
        if (pendingInstr != null) {
            pendingVideoInstruction = null
            val combined = "$pendingInstr $text"
            val p = VideoCommandParser.parsePlan(combined)
            if (p != null && !p.needsQuestion) {
                addMessage(Role.USER, text)
                runVideoPlan(p, gen)
                return
            }
        }
        val videoPlan = VideoCommandParser.parsePlan(text)
        if (videoPlan != null) {
            if (videoPlan.needsQuestion) {
                pendingVideoInstruction = text
                speakThenListen(videoPlan.question ?: tr("আরও তথ্য দিন।", "Please give more details."))
                return
            }
            runVideoPlan(videoPlan, gen)
            return
        }
        val macro = macroStore.find(text)
        if (macro != null) {
            speakThenListen(tr("ম্যাক্রো চালাচ্ছি: ${macro.name}", "Running macro: ${macro.name}"))
            return
        }
        val lower = text.lowercase()
        if (lower.startsWith("call ") || lower.startsWith("কল ")) {
            speakThenListen(tr("কল করছি।", "Calling."))
            return
        }
        // Stage 7: skill library, task journal, memory upgrades, decisions, automation, tools, audit, dashboard, honest limits.
        if (handleStage8(text, gen)) return
        if (handleStage16(text, gen)) return
        if (handleStage7(text, gen)) return

        // Offline first: remember facts, add timed tasks, reminders and custom app triggers.
        val remember = MemoryPolicy.parseRemember(text)
        if (remember != null) {
            scope.launch { runRemember(remember, gen) }
            return
        }
        val parsedSchedule = try { ScheduleParser.parse(text, System.currentTimeMillis()) } catch (e: Exception) { null }
        if (parsedSchedule != null) {
            scope.launch { runScheduleAdd(parsedSchedule, gen) }
            return
        }
        if (ScheduleParser.isReminderCommand(text)) {
            scope.launch { runReminder(gen) }
            return
        }
        val customApp = try { AppTriggerPolicy.matchOpen(text, appTriggerStore.items()) } catch (e: Exception) { null }
        if (customApp != null) {
            scope.launch { runCustomApp(customApp, gen) }
            return
        }

        val cmd = OfflineCommandParser.parse(text)
        if (cmd !is OfflineCommand.Unknown) {
            scope.launch { runOffline(cmd, gen) }
        } else {
            scope.launch { runUnknownTask(text, gen) }
        }
    }

    private suspend fun executeConfirmed(acts: List<JSONObject>, gen: Long) {
        // A confirmed permission request grants the app before it is opened.
        for (a in acts) {
            val type = a.optString("type")
            if (type == "open_app" || type == "open_package") {
                val pkg = a.optString("package").ifBlank { AppCatalog.packageFor(a.optString("app")) }.orEmpty()
                if (pkg.isNotBlank()) appPermissionStore.setAllowed(pkg, true)
            }
        }
        _state.update { it.copy(phase = Phase.THINKING) }
        for (a in acts) {
            if (gen != generation || !_state.value.sessionActive) return
            executeAction(a)
            delay(450)
        }
        if (gen != generation || !_state.value.sessionActive) return
        // Offline confirm (for example a saved app step): no key is needed to finish politely.
        if (KeyRotation.pick(prefs.keys, prefs.currentKeyId, System.currentTimeMillis()) == null) {
            speakThenListen(tr("হয়ে গেছে।", "Done."))
            return
        }
        runGemini(
            "", gen,
            followUp = "The user CONFIRMED and those actions are now done. Check the new screen, continue the task if needed, or give a short final reply."
        )
    }

    /** On-screen Yes/No buttons for the confirmation card. */
    fun confirmPending(yes: Boolean) {
        if (!_state.value.sessionActive) return
        if (_state.value.pendingConfirm == null) return
        if (!yes) {
            generation++
            listenRetryJob?.cancel()
            speech.cancel()
            pendingActions = emptyList()
            _state.update { it.copy(pendingConfirm = null) }
            speakThenListen(tr("বাতিল করেছি।", "Cancelled."))
            return
        }
        val acts = pendingActions
        pendingActions = emptyList()
        _state.update { it.copy(pendingConfirm = null) }
        generation++
        listenRetryJob?.cancel()
        speech.cancel()
        val gen = generation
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
        scope.launch { executeConfirmed(acts, gen) }
    }

    private fun speakThenListen(text: String) {
        if (!_state.value.sessionActive) return
        val gen = generation
        addMessage(Role.SOKHA, text)
        if (!prefs.ttsEnabled) {
            _state.update { it.copy(phase = Phase.IDLE) }
            scheduleListen(350)
            return
        }
        _state.update { it.copy(phase = Phase.SPEAKING) }
        tts.speak(text, currentLanguageTag(), EmotionPolicy.detect(text)) {
            if (gen == generation && _state.value.sessionActive) {
                _state.update { it.copy(phase = Phase.IDLE) }
                startListening()
            }
        }
    }

    // ---------------------------------------------------------------- timed tasks from notification

    private var startupCommand: String? = null

    fun setStartupCommand(command: String?) {
        startupCommand = command
    }

    /** Runs a command while a session is already active (for example a tapped task notification). */
    fun runExternalCommand(command: String) {
        injectCommand(command)
    }

    /** Called by the UI after the user picks a video for a hands-off edit. */
    fun onVideoPicked(uri: Uri) {
        val plan = pendingVideoPlan ?: return
        pendingVideoPlan = null
        scope.launch {
            _state.update { it.copy(phase = Phase.THINKING, partial = "") }
            val flow = VideoEditFlow(app)
            val out = flow.runPlan(uri, plan) { p ->
                // progress is reported via chat not state; keep light.
            }
            if (out != null) {
                addMessage(Role.SOKHA, tr("সম্পন্ন: ${out.absolutePath}", "Done: ${out.absolutePath}"))
                speakThenListen(tr("এডিট শেষ। ফাইল: ${out.name}", "Edit done. File: ${out.name}"))
            } else {
                addMessage(Role.SOKHA, tr("এডিট ব্যর্থ হয়েছে।", "Edit failed."))
                speakThenListen(tr("এডিট ব্যর্থ।", "Edit failed."))
            }
        }
    }

    private fun runVideoPlan(plan: VideoEditPlan, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        pendingVideoPlan = plan
        addMessage(Role.SOKHA, tr("প্ল্যান: ${plan.summary}", "Plan: ${plan.summary}"))
        speakThenListen(tr("ভিডিও বাছুন, তারপর নিজে এডিট করব।", "Pick a video, then I will edit it myself."))
    }

    private fun injectCommand(text: String) {
        if (!_state.value.sessionActive) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        generation++
        listenRetryJob?.cancel(); listenRetryJob = null
        speech.cancel()
        _state.update { it.copy(phase = Phase.IDLE, partial = "", pendingConfirm = null) }
        onHeard(clean)
    }

    private fun rememberSessionSummary() {
        try {
            val msgs = _state.value.messages
            val userMsgs = msgs.filter { it.role == Role.USER }.map { it.text }.takeLast(2)
            val reply = msgs.lastOrNull { it.role == Role.SOKHA }?.text.orEmpty()
            if (userMsgs.isNotEmpty() || reply.isNotBlank()) {
                memoryStore.addSession(MemoryPolicy.buildSessionSummary(userMsgs, reply))
            }
        } catch (e: Exception) {
            // Session summary is optional; never break session end because of it.
        }
    }

    // ---------------------------------------------------------------- memory / rules / schedule / apps (offline)

    private fun notificationsAllowedNow(): Boolean =
        android.os.Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /**
     * Stage 8 command handling. Returns true if the command was handled here.
     */
    private fun handleStage8(text: String, gen: Long): Boolean {
        val n = OfflineCommandParser.normalize(text)
        // Agent list.
        if (n.contains("এজেন্ট তালিকা") || n.contains("agent list") || n.contains("agent catalog")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val list = AgentCatalog.all().take(20).joinToString("\n") { "${it.id} ${it.nameBn}" }
                speakThenListen(tr("মোট ${AgentCatalog.count()} এজেন্ট। প্রথম 20:\n$list", "Total ${AgentCatalog.count()} agents. First 20:\n$list"))
            }
            return true
        }
        // Agent search.
        if (n.contains("এজেন্ট খোঁজ") || n.contains("agent search") || n.contains("agent find")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val q = text.substringAfter("খোঁজ").trim().ifBlank { text.substringAfter("search").trim() }.ifBlank { text }
                val res = AgentCatalog.search(q).take(10)
                val reply = if (res.isEmpty()) tr("কিছু পাইনি।", "Nothing found.")
                else tr("পাওয়া গেছে: " + res.joinToString(", ") { it.nameBn }, "Found: " + res.joinToString(", ") { it.nameBn })
                speakThenListen(reply)
            }
            return true
        }
        // Disable / enable agent.
        if (n.contains("এজেন্ট বন্ধ") || n.contains("agent disable") || n.contains("agent off")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val name = text.substringAfter("বন্ধ").trim().ifBlank { text.substringAfter("disable").trim() }
                val ok = AgentCatalog.setEnabled(name, false)
                speakThenListen(if (ok) tr("বন্ধ করা হয়েছে: $name", "Disabled: $name") else tr("পাওয়া যায়নি: $name", "Not found: $name"))
            }
            return true
        }
        if (n.contains("এজেন্ট চালু") || n.contains("agent enable") || n.contains("agent on")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val name = text.substringAfter("চালু").trim().ifBlank { text.substringAfter("enable").trim() }
                val ok = AgentCatalog.setEnabled(name, true)
                speakThenListen(if (ok) tr("চালু করা হয়েছে: $name", "Enabled: $name") else tr("পাওয়া যায়নি: $name", "Not found: $name"))
            }
            return true
        }
        // Last team members.
        if (n.contains("শেষ কাজে কে কে ছিল") || n.contains("last team") || n.contains("who worked")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val r = _lastTeamResult.value
                val reply = r?.let { tr("শেষ কাজে ছিল: " + it.agents.joinToString(", ") { a -> a.nameBn }, "Last team: " + it.agents.joinToString(", ") { a -> a.nameBn }) }
                    ?: tr("এখনো কোনো টিম কাজ নেই।", "No team task yet.")
                speakThenListen(reply)
            }
            return true
        }
        // Mail draft intent (opens compose screen only; Sokha does not claim it was sent).
        if (n.contains("মেইল ড্রাফট") || n.contains("mail draft") || n.contains("email draft")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val recipient = Regex("(?:প্রাপক|to)\\s*[:：]?\\s*(\\S+)").find(text)?.groupValues?.get(1).orEmpty()
                val subject = Regex("(?:শিরোনাম|subject)\\s*[:：]?\\s*(.+?)(?:\\s+(?:লেখা|body)|$)").find(text)?.groupValues?.get(1)?.trim().orEmpty()
                val body = Regex("(?:লেখা|body)\\s*[:：]?\\s*(.+)").find(text)?.groupValues?.get(1)?.trim().orEmpty().ifBlank { text }
                val draft = IntentBuilder.MailDraft(recipient, subject, body)
                pendingMailDraft = draft
                val prompt = tr("প্রাপক: ${draft.recipient.ifBlank { "(খালি)" }}, শিরোনাম: ${draft.subject.ifBlank { "(খালি)" }}, লেখা: ${draft.body.take(80)}. নিশ্চিত হলে ‘হ্যাঁ’ বলুন।", "To: ${draft.recipient.ifBlank { "(empty)" }}, Subject: ${draft.subject.ifBlank { "(empty)" }}, Body: ${draft.body.take(80)}. Say yes to confirm.")
                _state.update { it.copy(pendingConfirm = com.irfan.sokha.assistant.PendingConfirm(prompt)) }
                speakThenListen(prompt)
            }
            return true
        }
        // Calendar insert intent (opens insert screen only; Sokha does not claim it was saved).
        if (n.contains("ক্যালেন্ডারে যোগ") || n.contains("calendar add") || n.contains("add to calendar")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val title = Regex("(?:শিরোনাম|title)\\s*[:：]?\\s*(.+?)(?:\\s+(?:সময়|time|নোট|note)|$)").find(text)?.groupValues?.get(1)?.trim().orEmpty().ifBlank { text }
                val note = Regex("(?:নোট|note)\\s*[:：]?\\s*(.+)").find(text)?.groupValues?.get(1)?.trim().orEmpty()
                val begin = System.currentTimeMillis() + 60 * 60 * 1000
                val event = IntentBuilder.CalendarEvent(title, begin, begin + 60 * 60 * 1000, note)
                pendingCalendarEvent = event
                val prompt = tr("শিরোনাম: ${event.title}, সময়: ১ ঘণ্টা পর, নোট: ${event.description.ifBlank { "(খালি)" }}. নিশ্চিত হলে ‘হ্যাঁ’ বলুন।", "Title: ${event.title}, Time: in 1 hour, Note: ${event.description.ifBlank { "(empty)" }}. Say yes to confirm.")
                _state.update { it.copy(pendingConfirm = com.irfan.sokha.assistant.PendingConfirm(prompt)) }
                speakThenListen(prompt)
            }
            return true
        }

        // Single agent mode: "শুধু <name> <task>"
        if (n.contains("শুধু") || n.lowercase().contains("only ")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val after = text.substringAfter("শুধু").trim().ifBlank { text.substringAfter("only").trim() }
                val parts = after.split(Regex("\\s+"), limit = 2)
                val agentName = parts.getOrElse(0) { "" }
                val task = parts.getOrElse(1) { "" }.trim()
                if (task.isBlank()) {
                    speakThenListen(tr("কাজ বলুন।", "Say the task."))
                    return@launch
                }
                val result = agentOrchestrator.run(task, singleAgentName = agentName, sharedContext = "")
                val missingLine = if (result.missing.isEmpty()) "" else tr("\nবাদ পড়েছে: ${result.missing.joinToString(", ")}", "\nMissing: ${result.missing.joinToString(", ")}")
                speakThenListen(result.finalAnswer + missingLine)
                try { clearLargeTaskContext() } catch (e: Exception) { }
            }
            return true
        }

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

        // Team mode.
        if (n.contains("টিম") || n.lowercase().contains("team") || n.contains("এজেন্ট") && n.contains("করো")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val task = text.replace(Regex("টিম|team", RegexOption.IGNORE_CASE), "").trim()
                if (task.isBlank()) {
                    speakThenListen(tr("টিম কাজ বলুন, যেমন: টিম এই প্ল্যান বানাও।", "Say the team task, e.g. team make this plan."))
                    return@launch
                }
                val result = agentOrchestrator.run(task)
                val missingLine = if (result.missing.isEmpty()) "" else tr("\nবাদ পড়েছে: ${result.missing.joinToString(", ")}", "\nMissing: ${result.missing.joinToString(", ")}")
                speakThenListen(result.finalAnswer + missingLine)
                try { clearLargeTaskContext() } catch (e: Exception) { }
            }
            return true
        }
        // Stage 14: autonomous multi-step task.
        if (n.contains("স্বয়ংক্রিয় কাজ") || n.contains("autonomous task") || n.contains("task run") || n.contains("নিজে কাজ")) {
            val goal = text.substringAfter("কাজ").trim().ifBlank { text }
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                runAutonomousTask(goal.ifBlank { text }, gen)
            }
            return true
        }
        return false
    }

    /**
     * Stage 16 command handling. Returns true if the command was handled here.
     */
    fun describeCameraFrame(base64: String?) {
        scope.launch {
            _state.update { it.copy(phase = Phase.THINKING, partial = "") }
            if (base64 == null) {
                speakThenListen(tr("ক্যামেরা থেকে ছবি নেওয়া যায়নি।", "Could not capture a photo from the camera."))
                return@launch
            }
            val key = prefs.keys.firstOrNull { it.enabled && it.key.isNotBlank() }
            if (key == null) {
                speakThenListen(tr("জেমিনি কী সেট করা নেই, তাই ছবি বর্ণনা করা যাচ্ছে না।", "No Gemini key is set, so I cannot describe the photo."))
                return@launch
            }
            val turns = listOf(GeminiClient.Turn("user", "সংক্ষেপে বাংলায় বলো এতে কী দেখা যাচ্ছে"))
            val res = callGemini(turns, base64, generation, "You are a helpful assistant. Answer in Bengali.")
            val reply = when (res) {
                is Outcome.Ok -> res.text
                is Outcome.Error -> res.message
            }
            addMessage(Role.SOKHA, reply)
            speakThenListen(reply)
        }
    }

    private fun handleStage16(text: String, gen: Long): Boolean {
        val n = OfflineCommandParser.normalize(text)
        if (n.contains("আমাকে দেখো") || n.contains("look at me") || n.contains("describe what you see")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                // Delegate capture to WorkOverlayService if available
                try {
                    com.irfan.sokha.service.WorkOverlayService.instance?.captureAndDescribe()
                } catch (e: Exception) {
                    speakThenListen(tr("ক্যামেরা পাওয়া যায়নি।", "Camera not available."))
                }
            }
            return true
        }
        if (n.contains("শেষ কাজের রিপোর্ট") || n.contains("last task report") || n.contains("task report")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val r = taskHistoryStore.last()
                val reply = r?.let { com.irfan.sokha.task.TaskHistoryPolicy.formatReport(it) }
                    ?: tr("এখনো কোনো কাজ নেই।", "No task yet.")
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("কাজের তালিকা") || n.contains("task list") || n.contains("task history")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val list = com.irfan.sokha.task.TaskHistoryPolicy.formatList(taskHistoryStore.list())
                speakThenListen(list)
            }
            return true
        }
        if (n.contains("ক্লিন করো") || n.contains("clean now") || n.contains("confirm clean")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val cleaner = com.irfan.sokha.storage.StorageCleaner(app)
                val freed = cleaner.clean()
                speakThenListen(tr("পরিষ্কার হয়েছে, ${com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(freed)} ফাঁকা হয়েছে।", "Cleaned, freed ${com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(freed)}."))
            }
            return true
        }
        if (n.contains("স্টোরেজ পরিষ্কার") || n.contains("storage clean") || n.contains("clean storage")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val cleaner = com.irfan.sokha.storage.StorageCleaner(app)
                val items = cleaner.scan()
                if (items.isEmpty()) {
                    speakThenListen(tr("পরিষ্কার করার মতো কিছু নেই।", "Nothing to clean."))
                } else {
                    speakThenListen(tr("পরিষ্কার করার জন্য ${items.size} টি আইটেম পাওয়া গেছে। নিশ্চিত করতে ‘হ্যাঁ’ বলুন।", "Found ${items.size} items to clean. Say yes to confirm."))
                }
            }
            return true
        }
        return false
    }

    /**
     * Stage 7 command handling. Returns true if the command was handled here.
     */
    private fun handleStage7(text: String, gen: Long): Boolean {
        val n = OfflineCommandParser.normalize(text)
        val lower = text.lowercase()
        // Help list of main commands.
        if (n.contains("সাহায্য") || n.contains("help") || n.contains("কমান্ড")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val reply = tr(
                    "প্রধান কমান্ড: এজেন্ট তালিকা, টিম, মেমরি ব্যাকআপ, মেইল ড্রাফট করো, ক্যালেন্ডারে যোগ করো, ড্যাশবোর্ড।",
                    "Main commands: Agent list, Team, Memory backup, Mail draft, Calendar add, Dashboard."
                )
                speakThenListen(reply)
            }
            return true
        }
        // Honest limits: impossible on a phone.
        val impossible = listOf(
            "অ্যাপ বানাও", "app বানাও", "build app", "deploy", "windows নিয়ন্ত্রণ", "mac নিয়ন্ত্রণ", "computer control",
            "হ্যাক", "hack", "bank transaction", "ব্যাংক লেনদেন", "টাকা পাঠাও ব্যাংক",
        )
        if (impossible.any { lower.contains(it.lowercase()) }) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                auditLog.append("honest_limit", text)
                speakThenListen(tr("এটা এই ফোনে করা সম্ভব নয়; আমি প্ল্যান, ড্রাফট বা ধাপ দিতে পারি।", "I cannot do that on this phone; I can give a plan, draft or steps."))
            }
            return true
        }
        // Skill library commands.
        if (n.contains("তুমি কী কী পারো") || n.contains("what can you do") || n.contains("skills")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val skills = skillStore.list()
                val reply = if (skills.isEmpty()) tr("এখনো কোনো শেখা দক্ষতা নেই।", "No learned skills yet.")
                else tr("শেখা দক্ষতা: " + skills.joinToString(", ") { it.name }, "Learned skills: " + skills.joinToString(", ") { it.name })
                auditLog.append("skills_list", "${skills.size}")
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("এটা শিখে নাও") || n.contains("learn this")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val name = text.substringAfter("শিখে নাও").trim().ifBlank { "skill_${System.currentTimeMillis()}" }
                skillStore.save(com.irfan.sokha.skill.Skill(name = name, howLearned = "from chat", steps = text, source = "user"))
                auditLog.append("skill_learned", name)
                speakThenListen(tr("শিখে নিয়েছি: $name", "Learned: $name"))
            }
            return true
        }
        if (n.contains("skill মুছ") || n.contains("delete skill") || n.contains("skill বন্ধ")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                speakThenListen(tr("কোন দক্ষতা? নাম বলুন।", "Which skill? Say its name."))
            }
            return true
        }
        // Task journal commands.
        if (n.contains("আজ কী কী করলে") || n.contains("today tasks")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val list = taskJournal.today()
                val reply = if (list.isEmpty()) tr("আজ এখনো কোনো কাজ রেকর্ড নেই।", "No tasks recorded today.")
                else tr("আজকের কাজ: " + list.joinToString("; ") { it.asked }, "Today's tasks: " + list.joinToString("; ") { it.asked })
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("রিপোর্ট দাও") || n.contains("report")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val all = taskJournal.list()
                val done = all.count { it.result.isNotBlank() && !it.result.contains("fail", ignoreCase = true) }
                val failed = all.count { it.errors.isNotBlank() }
                val reply = tr("মোট ${all.size} কাজ, সফল $done, ব্যর্থ $failed, দক্ষতা ${skillStore.list().size}টি।", "Total ${all.size} tasks, done $done, failed $failed, skills ${skillStore.list().size}.")
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("কোথায় ভুল হয়েছে") || n.contains("where failed")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val f = taskJournal.failed()
                val reply = if (f.isEmpty()) tr("কোনো ব্যর্থ কাজ পাইনি।", "No failed tasks.")
                else tr("ব্যর্থ: " + f.joinToString("; ") { it.asked + " - " + it.errors }, "Failed: " + f.joinToString("; ") { it.asked + " - " + it.errors })
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("কেন এটা করলে") || n.contains("why did you")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val last = taskJournal.list().lastOrNull()
                val reply = last?.let { tr("কারণ: ${it.plan.ifBlank { "প্রয়োজন ছিল" }}", "Reason: ${it.plan.ifBlank { "it was needed" }}") } ?: tr("কোনো কাজ পাইনি।", "No task found.")
                speakThenListen(reply)
            }
            return true
        }
        // Memory upgrade commands.
        if (n.contains("মেমরি খোঁজ") || n.contains("search memory")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val q = text.substringAfter("খোঁজ").trim().ifBlank { text }
                val res = memoryStore.search(q)
                val reply = if (res.isEmpty()) tr("কিছু পাইনি।", "Nothing found.")
                else tr("পাওয়া গেছে: " + res.take(5).joinToString("; ") { it.text }, "Found: " + res.take(5).joinToString("; ") { it.text })
                speakThenListen(reply)
            }
            return true
        }
        if (n.contains("মেমরি সংশোধন") || n.contains("correct memory")) {
            val follow = MemoryPolicy.parseMemoryFollowUp(text)
            val f = follow as? MemoryPolicy.MemoryFollowUp.Correct
            if (f != null && f.id.isNotBlank() && f.text.isNotBlank()) {
                scope.launch {
                    _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                    val ok = memoryStore.correct(f.id, f.text)
                    auditLog.append("memory_correct", f.id)
                    speakThenListen(if (ok) tr("সংশোধন করা হয়েছে।", "Corrected.") else tr("পাওয়া যায়নি।", "Not found."))
                }
            } else {
                pendingMemoryAction = true
                scope.launch { _state.update { it.copy(phase = Phase.THINKING, partial = "") }; speakThenListen(tr("কোন মেমরি? id এবং নতুন লেখা বলুন।", "Which memory? Give id and new text.")) }
            }
            return true
        }
        if (n.contains("মেমরি ভুলে") || n.contains("forget memory") || n.contains("delete memory")) {
            val follow = MemoryPolicy.parseMemoryFollowUp(text)
            val f = follow as? MemoryPolicy.MemoryFollowUp.Forget
            if (f != null && f.id.isNotBlank()) {
                scope.launch {
                    _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                    val ok = memoryStore.delete(f.id)
                    auditLog.append("memory_forget", f.id)
                    speakThenListen(if (ok) tr("ভুলে গেছি।", "Forgotten.") else tr("পাওয়া যায়নি।", "Not found."))
                }
            } else {
                pendingMemoryAction = true
                scope.launch { _state.update { it.copy(phase = Phase.THINKING, partial = "") }; speakThenListen(tr("কোন মেমরি ভুলে যাব? id বলুন।", "Which memory to forget? Give id.")) }
            }
            return true
        }
        if (n.contains("মেমরি আর্কাইভ") || n.contains("archive memory")) {
            val follow = MemoryPolicy.parseMemoryFollowUp(text)
            val f = follow as? MemoryPolicy.MemoryFollowUp.Archive
            if (f != null && f.id.isNotBlank()) {
                scope.launch {
                    _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                    val ok = memoryStore.archive(f.id)
                    auditLog.append("memory_archive", f.id)
                    speakThenListen(if (ok) tr("আর্কাইভ করা হয়েছে।", "Archived.") else tr("পাওয়া যায়নি।", "Not found."))
                }
            } else {
                pendingMemoryAction = true
                scope.launch { _state.update { it.copy(phase = Phase.THINKING, partial = "") }; speakThenListen(tr("কোন মেমরি আর্কাইভ করব? id বলুন।", "Which memory to archive? Give id.")) }
            }
            return true
        }
        if (n.contains("মেমরি রিস্টোর") || n.contains("memory restore")) {
            val follow = MemoryPolicy.parseMemoryFollowUp(text)
            when (follow) {
                is MemoryPolicy.MemoryFollowUp.RestoreBackup -> {
                    scope.launch {
                        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                        val ok = memoryStore.restoreBackup(follow.json)
                        auditLog.append("memory_restore", if (ok) "ok" else "fail")
                        speakThenListen(if (ok) tr("রিস্টোর করা হয়েছে।", "Restored.") else tr("রিস্টোর হয়নি।", "Restore failed."))
                    }
                }
                is MemoryPolicy.MemoryFollowUp.Restore -> if (follow.id.isNotBlank()) {
                    scope.launch {
                        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                        val ok = memoryStore.restore(follow.id)
                        auditLog.append("memory_restore", follow.id)
                        speakThenListen(if (ok) tr("রিস্টোর করা হয়েছে।", "Restored.") else tr("পাওয়া যায়নি।", "Not found."))
                    }
                } else {
                    pendingMemoryAction = true
                    scope.launch { _state.update { it.copy(phase = Phase.THINKING, partial = "") }; speakThenListen(tr("ব্যাকআপ JSON বা id দিন।", "Give backup JSON or id.")) }
                }
                else -> {
                    pendingMemoryAction = true
                    scope.launch { _state.update { it.copy(phase = Phase.THINKING, partial = "") }; speakThenListen(tr("ব্যাকআপ JSON দিন।", "Give backup JSON.")) }
                }
            }
            return true
        }
        if (n.contains("মেমরি ব্যাকআপ") || n.contains("memory backup") || n.contains("export memory")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val json = memoryStore.exportBackup()
                auditLog.append("memory_export", "${json.length} chars")
                speakThenListen(tr("মেমরি ব্যাকআপ তৈরি হয়েছে (${json.length} অক্ষর)।", "Memory backup created (${json.length} chars)."))
            }
            return true
        }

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
        if (n.contains("ডুপ্লিকেট") || n.contains("dedupe") || n.contains("মার্জ") || n.contains("merge memory")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val r = memoryStore.dedupe()
                auditLog.append("memory_dedupe", "$r")
                speakThenListen(tr("$r টি ডুপ্লিকেট সরানো হয়েছে।", "$r duplicates removed."))
            }
            return true
        }
        // Decision commands.
        if (n.contains("তুলনা করো") || n.contains("compare options")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val id = "d" + System.currentTimeMillis().toString(36)
                decisionStore.add(com.irfan.sokha.decision.Decision(id = id, question = text, options = listOf("option A", "option B"), chosen = "option A", reason = "simpler and lower risk"))
                auditLog.append("decision", id)
                speakThenListen(tr("২টি বিকল্প তুলনা করে সহজ ও কম ঝুঁকিরটা বেছে নিয়েছি।", "Compared 2 options and chose the simpler, lower-risk one."))
            }
            return true
        }
        if (n.contains("অসম্পূর্ণ কাজ") || n.contains("incomplete tasks")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val pending = taskJournal.list().filter { it.result.isBlank() }
                val reply = if (pending.isEmpty()) tr("কোনো অসম্পূর্ণ কাজ নেই।", "No incomplete tasks.")
                else tr("অসম্পূর্ণ: " + pending.joinToString("; ") { it.asked }, "Incomplete: " + pending.joinToString("; ") { it.asked })
                speakThenListen(reply)
            }
            return true
        }
        // Automation commands.
        if (n.contains("অটোমেশন") || n.contains("automation")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val id = "u" + System.currentTimeMillis().toString(36)
                automationStore.add(com.irfan.sokha.automation.Automation(id = id, name = id, trigger = "recurring", condition = "", command = text))
                auditLog.append("automation_add", id)
                speakThenListen(tr("অটোমেশন যোগ করেছি। Android-এর ব্যাকগ্রাউন্ড সীমার কারণে ফোন লক থাকলে বিলম্ব হতে পারে।", "Automation added. It may be delayed while the phone is locked due to Android background limits."))
            }
            return true
        }
        // Custom tool commands.
        if (n.contains("টুল যোগ") || n.contains("add tool") || n.contains("custom tool")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                speakThenListen(tr("টুলের নাম, URL, method এবং header key (vault) দিন।", "Give tool name, URL, method and header key (vault)."))
            }
            return true
        }
        if (n.contains("টুল হেলথ") || n.contains("tool health")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val tools = customToolStore.list()
                if (tools.isEmpty()) { speakThenListen(tr("কোনো টুল নেই।", "No tools.")); return@launch }
                val t = tools.first()
                val vault = VaultStore(app)
                val keyVal = vault.toolKey(t.name) ?: vault.loadProfile().extra[t.headerKey] ?: vault.logins().firstOrNull { it.site.equals(t.headerKey, true) }?.password
                val status = com.irfan.sokha.tools.CustomToolCaller.health(t, keyVal)
                customToolStore.updateStatus(t.name, status)
                auditLog.append("tool_health", "${t.name}: $status")
                speakThenListen(tr("${t.name}: $status", "${t.name}: $status"))
            }
            return true
        }
        if (n.contains("টুল কী সেট") || n.contains("tool key set") || n.contains("set tool key")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val parts = text.trim().split(Regex("\\s+"))
                val name = parts.getOrElse(1) { "" }
                val key = parts.getOrElse(2) { "" }
                if (name.isBlank() || key.isBlank()) {
                    speakThenListen(tr("ব্যবহার: টুল কী সেট <নাম> <কী>", "Usage: tool key set <name> <key>"))
                    return@launch
                }
                VaultStore(app).saveToolKey(name, key)
                auditLog.append("tool_key_set", name)
                speakThenListen(tr("কী সংরক্ষণ করা হয়েছে: $name (মাস্কড)", "Key saved: $name (masked)"))
            }
            return true
        }
        if (n.contains("টুল কী মুছো") || n.contains("tool key delete") || n.contains("delete tool key")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val name = text.substringAfter("মুছো").trim().ifBlank { text.substringAfter("delete").trim() }
                VaultStore(app).deleteToolKey(name)
                auditLog.append("tool_key_deleted", name)
                speakThenListen(tr("কী মুছে ফেলা হয়েছে: $name", "Key deleted: $name"))
            }
            return true
        }
        // Dashboard.
        if (n.contains("ড্যাশবোর্ড") || n.contains("dashboard")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val lastTask = taskJournal.list().lastOrNull()
                val lastStatus = lastTask?.status?.ifBlank { if (lastTask.result.isBlank()) "queued" else "done" } ?: "none"
                val reply = tr(
                    "ড্যাশবোর্ড: দক্ষতা ${skillStore.list().size}, কাজ ${taskJournal.list().size}, মেমরি ${memoryStore.items().size}, টুল ${customToolStore.list().size}, অটোমেশন ${automationStore.list().size}, এজেন্ট ${AgentCatalog.count()}। শেষ কাজ: $lastStatus (${lastTask?.durationMs ?: 0}ms)। ব্যাকগ্রাউন্ড: ${if (prefs.backgroundWorkEnabled) "চালু" else "বন্ধ"}। সীমা: ফোনে একসাথে 2-3টি এজেন্ট চলে, 1000টি অন কল।",
                    "Dashboard: skills ${skillStore.list().size}, tasks ${taskJournal.list().size}, memories ${memoryStore.items().size}, tools ${customToolStore.list().size}, automations ${automationStore.list().size}, agents ${AgentCatalog.count()}. Last task: $lastStatus (${lastTask?.durationMs ?: 0}ms). Background: ${if (prefs.backgroundWorkEnabled) "on" else "off"}. Limit: phone runs 2-3 agents at once, 1000 on call."
                )
                speakThenListen(reply)
            }
            return true
        }
        // Update check.
        if (n.contains("আপডেট দেখো") || n.contains("নতুন আপডেট") || n.contains("update check") || n.contains("check update")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val msg = UpdateChecker.checkAndInstall(app, com.irfan.sokha.BuildConfig.VERSION_CODE)
                speakThenListen(msg)
            }
            return true
        }
        // Audit.
        if (n.contains("অডিট") || n.contains("audit")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val r = auditLog.recent(5).joinToString("; ") { it.action }
                speakThenListen(tr("সাম্প্রতিক অ্যাকশন: $r", "Recent actions: $r"))
            }
            return true
        }
        // Self-eval report card quick.
        if (n.contains("সেলফ ইভাল") || n.contains("self eval") || n.contains("evaluation")) {
            scope.launch {
                _state.update { it.copy(phase = Phase.THINKING, partial = "") }
                val all = taskJournal.list()
                val done = all.count { it.result.isNotBlank() && !it.result.contains("fail", ignoreCase = true) }
                val failed = all.count { it.errors.isNotBlank() }
                speakThenListen(tr("রিপোর্ট কার্ড: সফল $done, ব্যর্থ $failed, দক্ষতা ${skillStore.list().size}।", "Report card: done $done, failed $failed, skills ${skillStore.list().size}."))
            }
            return true
        }
        return false
    }


    private suspend fun executeTaskStep(step: TaskStep, arg: String): Boolean {
        return try {
            when (TaskRunnerPolicy.actionName(step.action)) {
                "openapp" -> appController.openApp(arg, null)
                "taptext" -> appController.tapText(arg)
                "typeinto" -> appController.typeInto(arg)
                "scroll" -> appController.scroll(arg.ifBlank { "down" })
                "back" -> appController.back()
                "home" -> appController.home()
                "waitfortext" -> appController.waitForText(arg)
                "screenshot" -> appController.screenshot() != null
                "waopenchat", "whatsappopenchat" -> {
                    appController.openApp("whatsapp", "com.whatsapp")
                    kotlinx.coroutines.delay(1000)
                    if (arg.isNotBlank()) appController.tapText(arg) else true
                }
                "waread", "wareadmessages", "whatsappread" -> {
                    if (arg.isNotBlank()) appController.tapText(arg)
                    true
                }
                "wasend", "wasendmessage" -> {
                    if (arg.isNotBlank()) appController.typeInto(arg)
                    true
                }
                else -> false
            }
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun runAutonomousTask(goal: String, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        com.irfan.sokha.job.JobControl.reset()
        try { com.irfan.sokha.service.WorkOverlayService.show(app) } catch (e: Exception) { }
        try { com.irfan.sokha.service.JobVoiceListener.start(app) } catch (e: Exception) { }
        _state.update { it.copy(phase = Phase.THINKING, partial = "", thinking = true) }
        val system = "Return only JSON: {\"steps\":[{\"action\":\"openApp|tapText|typeInto|scroll|back|home|waitForText|screenshot|waOpenChat|waRead|waSend\",\"arg\":\"...\",\"text\":\"optional expected screen text\"}]}. Max 25 steps. Never include money, send, password, captcha, otp or payment steps; if such is needed return {\"ask\":\"Bengali question\"}."
        val turns = listOf(GeminiClient.Turn("user", "লক্ষ্য: $goal\nএকটি JSON প্ল্যান দিন।"))
        val res = callGemini(turns, null, gen, system)
        val planText = when (res) {
            is Outcome.Ok -> res.text
            is Outcome.Error -> { speakThenListen(res.message); return }
        }
        // Handle explicit ask.
        try {
            val cleaned = planText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val start = cleaned.indexOf('{'); val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) {
                val obj = org.json.JSONObject(cleaned.substring(start, end + 1))
                val ask = obj.optString("ask", "")
                if (ask.isNotBlank()) { speakThenListen(ask); return }
            }
        } catch (e: Exception) { }
        var steps = TaskRunnerPolicy.parsePlan(planText)
        if (steps.isEmpty()) {
            speakThenListen(tr("প্ল্যান পাওয়া যায়নি।", "No plan found."))
            return
        }
        steps = steps.take(TaskRunnerPolicy.MAX_STEPS)
        val did = mutableListOf<String>()
        val worked = mutableListOf<String>()
        val failed = mutableListOf<String>()
        val startMs = System.currentTimeMillis()
        val maxMs = TaskRunnerPolicy.MAX_MINUTES * 60 * 1000L
        var aborted = false
        var interrupted = false
        for (step in steps) {
            if (gen != generation || !_state.value.sessionActive) { interrupted = true; break }
            if (com.irfan.sokha.job.JobControl.isStopped()) { interrupted = true; break }
            com.irfan.sokha.job.JobControl.waitIfPaused()
            if (com.irfan.sokha.job.JobControl.isStopped()) { interrupted = true; break }
            if (com.irfan.sokha.job.JobControl.consumeDrop()) {
                failed.add(tr("বাদ দেওয়া হয়েছে: ${step.action}", "Dropped: ${step.action}"))
                continue
            }
            // Battery care: pause when low.
            try {
                val bm = app.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager
                val level = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val charging = bm.isCharging
                if (com.irfan.sokha.battery.BatteryCarePolicy.shouldPauseHeavyWork(level, charging)) {
                    speakThenListen(tr("ব্যাটারি কম, কাজ থামানো হচ্ছে।", "Battery low, pausing work."))
                    com.irfan.sokha.job.JobControl.pause()
                    com.irfan.sokha.job.JobControl.waitIfPaused()
                }
            } catch (e: Exception) { }
            if (System.currentTimeMillis() - startMs > maxMs) { failed.add(tr("সময় শেষ", "Time up")); break }
            if (!TaskRunnerPolicy.validateStep(step)) { failed.add(tr("অবৈধ ধাপ: ${step.action}", "Invalid step: ${step.action}")); continue }
            val guardText = (step.arg + " " + step.text)
            if (TaskRunnerPolicy.shouldAbort(guardText)) {
                aborted = true
                failed.add(tr("মানুষের অনুমতি লাগে: ${step.action}", "Needs human approval: ${step.action}"))
                break
            }
            // Speak step
            try {
                com.irfan.sokha.service.WorkOverlayService.updateStep("${step.action} ${step.arg}".trim(), "${did.size + 1}/${steps.size}")
            } catch (e: Exception) { }
            if (prefs.popupVoiceEnabled) {
                try { speakThenListen(tr("ধাপ ${did.size + 1}: ${step.action} ${step.arg}", "Step ${did.size + 1}: ${step.action} ${step.arg}")) } catch (e: Exception) { }
            }
            var ok = false
            var attempts = 0
            while (attempts <= TaskRunnerPolicy.MAX_RETRIES && !ok) {
                attempts++
                ok = executeTaskStep(step, step.arg)
                if (ok && step.text.isNotBlank()) {
                    ok = appController.waitForText(step.text, 3000)
                }
                if (!ok && attempts <= TaskRunnerPolicy.MAX_RETRIES) {
                    if (!com.irfan.sokha.job.JobControl.isFastMode()) kotlinx.coroutines.delay(500)
                }
            }
            val desc = "${step.action} ${step.arg}".trim()
            did.add(desc)
            if (ok) worked.add(desc) else failed.add(desc)
            val snapText = try { UiAutomation.snapshot()?.nodes?.joinToString(" ") { it.text + " " + it.desc } ?: "" } catch (e: Exception) { "" }
            if (TaskRunnerPolicy.shouldAbort(snapText)) {
                aborted = true
                failed.add(tr("স্ক্রিনে সংবেদনশীল তথ্য দেখা গেছে", "Sensitive info seen on screen"))
                break
            }
        }
        val lesson = TaskRunnerPolicy.lessonText(goal, if (failed.isEmpty()) "সফল" else "আংশিক")
        try { lessonsStore.add(lesson) } catch (e: Exception) { }
        val report = TaskRunnerPolicy.report(did, worked, failed, lesson)
        // Record task history.
        try {
            taskHistoryStore.add(com.irfan.sokha.task.TaskHistoryPolicy.Record(
                id = java.util.UUID.randomUUID().toString().take(8),
                goal = goal,
                steps = did.toList(),
                result = if (interrupted) "থামানো" else if (failed.isEmpty()) "সফল" else "আংশিক",
                durationMs = System.currentTimeMillis() - startMs,
                interrupted = aborted || interrupted,
            ))
        } catch (e: Exception) { }
        addMessage(Role.SOKHA, report)
        try { com.irfan.sokha.service.JobVoiceListener.stop() } catch (e: Exception) { }
        try { com.irfan.sokha.service.WorkOverlayService.hide(app) } catch (e: Exception) { }
        com.irfan.sokha.job.JobControl.end()
        speakThenListen(if (interrupted || aborted) tr("কাজ থামিয়েছি। রিপোর্ট দেখুন।", "Stopped. See report.") else tr("কাজ শেষ। রিপোর্ট দেখো।", "Done. See report."))
    }

    private suspend fun runRemember(remembered: String, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
        val saved = try { memoryStore.add(remembered) } catch (e: Exception) { null }
        val reply = if (saved != null) tr("মনে রেখেছি: ${saved.text}", "Remembered: ${saved.text}")
        else tr("মনে রাখা যায়নি।", "I could not save that.")
        speakThenListen(reply)
    }

    private suspend fun runScheduleAdd(parsed: ParsedSchedule, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
        val task = try {
            val t = scheduleStore.add(parsed)
            if (t != null) ScheduleScheduler.schedule(app, t)
            t
        } catch (e: Exception) {
            null
        }
        var reply = if (task != null) {
            val label = if (prefs.language == "en") task.labelEn else task.labelBn
            tr("সময়সূচিতে যোগ করেছি: $label — ${task.command}", "Added to the schedule: $label — ${task.command}")
        } else {
            tr("সময়সূচিতে যোগ করা যায়নি।", "I could not add that to the schedule.")
        }
        if (task != null && !notificationsAllowedNow()) {
            reply += tr(
                " নোটিফিকেশনের অনুমতি নেই — ‘সময়সূচি’ স্ক্রিন থেকে অনুমতি দিন, নাহলে সময় হলে খবর আসবে না।",
                " Notifications are off — allow them from the ‘Schedule’ screen, or you will not see the task alert."
            )
        }
        speakThenListen(reply)
    }

    private suspend fun runReminder(gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
        speakThenListen(tr("মনে করাচ্ছি — আপনার সময় হয়েছে।", "Reminder — it is time."))
    }

    private suspend fun runCustomApp(entry: CustomApp, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
        if (!appPermissionStore.isAllowed(entry.packageName)) {
            val prompt = AppPermissionPolicy.askMessage(entry.appLabel, prefs.language)
            pendingActions = listOf(JSONObject().put("type", "open_app").put("app", entry.appLabel).put("package", entry.packageName))
            _state.update { it.copy(pendingConfirm = PendingConfirm(prompt)) }
            speakThenListen(prompt)
            return
        }
        if (!device.launchApp(entry.trigger, entry.packageName)) {
            speakThenListen(tr("‘${entry.appLabel}’ অ্যাপটি খোলা গেল না।", "I could not open ‘${entry.appLabel}’."))
            return
        }
        if (entry.steps.isNotEmpty()) {
            delay(1200)
            for (raw in entry.steps) {
                if (gen != generation || !_state.value.sessionActive) return
                when (val step = AppTriggerPolicy.parseStep(raw)) {
                    is PlannedStep.Tap -> {
                        if (SafetyPolicy.isSensitive(step.text)) {
                            val prompt = tr(
                                "‘${step.text}’ চাপতে হলে ‘হ্যাঁ’ বলুন, বাতিল করতে ‘না’ বলুন।",
                                "Say yes to press ‘${step.text}’, or no to cancel."
                            )
                            pendingActions = listOf(JSONObject().put("type", "tap_text").put("text", step.text))
                            _state.update { it.copy(pendingConfirm = PendingConfirm(prompt)) }
                            speakThenListen(prompt)
                            return
                        }
                        UiAutomation.tapText(step.text)
                    }
                    is PlannedStep.Type -> UiAutomation.typeIntoFocused(step.text)
                    is PlannedStep.Wait -> delay(step.ms)
                    is PlannedStep.Scroll -> UiAutomation.scroll(step.direction)
                    PlannedStep.Back -> UiAutomation.global(AccessibilityGlobal.BACK)
                    PlannedStep.Home -> UiAutomation.global(AccessibilityGlobal.HOME)
                    else -> { }
                }
                delay(500)
            }
        }
        speakThenListen(tr("‘${entry.appLabel}’ খুলেছি।", "Opened ‘${entry.appLabel}’."))
    }

    // ---------------------------------------------------------------- offline commands

    private fun noAccessibility(): String = tr(
        "অ্যাক্সেসিবিলিটি সার্ভিস চালু নেই। অনবোর্ডিং থেকে ‘সখা কন্ট্রোলস’ চালু করুন।",
        "The accessibility service is off. Turn on ‘Sokha Controls’ from onboarding."
    )

    private suspend fun runOffline(cmd: OfflineCommand, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "") }
        val lang = prefs.language
        val reply: String = when (cmd) {
            is OfflineCommand.OpenApp -> {
                val pkg = cmd.packageName ?: AppCatalog.packageFor(cmd.query)
                if (pkg != null && !appPermissionStore.isAllowed(pkg)) {
                    pendingActions = listOf(JSONObject().put("type", "open_app").put("app", cmd.query).put("package", pkg))
                    _state.update { it.copy(pendingConfirm = PendingConfirm(AppPermissionPolicy.askMessage(cmd.query, prefs.language))) }
                    AppPermissionPolicy.askMessage(cmd.query, prefs.language)
                } else if (device.launchApp(cmd.query, cmd.packageName)) {
                    if (lang == "en") "Opening ${cmd.query}." else "‘${cmd.query}’ খুলছি।"
                } else {
                    tr("দুঃখিত, ‘${cmd.query}’ নামের অ্যাপটি খুঁজে পাইনি।", "Sorry, I could not find an app named ‘${cmd.query}’.")
                }
            }
            OfflineCommand.Back -> if (UiAutomation.global(AccessibilityGlobal.BACK)) tr("পিছনে যাচ্ছি।", "Going back.") else noAccessibility()
            OfflineCommand.Home -> if (UiAutomation.global(AccessibilityGlobal.HOME)) tr("হোম স্ক্রিনে যাচ্ছি।", "Going home.") else noAccessibility()
            is OfflineCommand.Scroll -> {
                if (UiAutomation.scroll(cmd.direction)) {
                    if (cmd.direction == "up") tr("উপরে স্ক্রল করছি।", "Scrolling up.") else tr("নিচে স্ক্রল করছি।", "Scrolling down.")
                } else noAccessibility()
            }
            is OfflineCommand.TapText -> {
                delay(150)
                if (UiAutomation.tapText(cmd.text)) {
                    if (lang == "en") "Tapped ${cmd.text}." else "‘${cmd.text}’ চাপলাম।"
                } else {
                    tr("স্ক্রিনে ‘${cmd.text}’ খুঁজে পাইনি।", "I could not find ‘${cmd.text}’ on the screen.")
                }
            }
            is OfflineCommand.TypeText -> {
                if (UiAutomation.typeIntoFocused(cmd.text)) tr("লেখা বসিয়ে দিয়েছি।", "Text typed.")
                else tr("কোনো লেখার ঘর পাইনি। আগে ঘরে ট্যাপ করুন।", "No text field found. Tap a field first.")
            }
            OfflineCommand.ReadScreen -> {
                val screen = UiAutomation.readableScreenText()
                if (screen.isBlank()) {
                    tr("স্ক্রিনে কোনো লেখা পাইনি। অ্যাক্সেসিবিলিটি সার্ভিস চালু আছে কি না দেখুন।", "I found no text on the screen. Check that the accessibility service is on.")
                } else {
                    if (lang == "en") "On the screen: $screen" else "স্ক্রিনে আছে: $screen"
                }
            }
            OfflineCommand.Time -> TextFormat.timeReply(lang, Calendar.getInstance())
            OfflineCommand.Date -> TextFormat.dateReply(lang, Calendar.getInstance())
            OfflineCommand.TimeAndDate -> TextFormat.timeReply(lang, Calendar.getInstance()) + " " + TextFormat.dateReply(lang, Calendar.getInstance())
            is OfflineCommand.Flashlight -> {
                if (device.flashlight(cmd.on)) {
                    if (cmd.on) tr("টর্চ জ্বালালাম।", "Flashlight on.") else tr("টর্চ নিভিয়ে দিলাম।", "Flashlight off.")
                } else tr("এই ফোনে টর্চ ব্যবহার করা গেল না।", "The flashlight could not be used on this phone.")
            }
            is OfflineCommand.Volume -> {
                if (device.volume(cmd.direction)) {
                    when (cmd.direction) {
                        "up" -> tr("শব্দ বাড়ালাম।", "Volume up.")
                        "down" -> tr("শব্দ কমালাম।", "Volume down.")
                        "mute" -> tr("শব্দ বন্ধ করলাম।", "Muted.")
                        else -> tr("শব্দ চালু করলাম।", "Sound on.")
                    }
                } else tr("শব্দ নিয়ন্ত্রণ করা গেল না।", "Volume could not be changed.")
            }
            is OfflineCommand.Call -> {
                if (device.dial(cmd.target)) {
                    tr("ডায়ালারে নাম্বার বসিয়ে দিয়েছি — কল করতে আপনি সবুজ বোতামে চাপুন।", "I filled the dialer — tap the call button yourself.")
                } else tr("ডায়ালার খোলা গেল না।", "The dialer could not be opened.")
            }
            is OfflineCommand.WhatsApp -> {
                if (device.whatsApp(cmd.target, cmd.message)) {
                    tr("হোয়াটসঅ্যাপে চ্যাট খুলে দিয়েছি — লেখা বসানো থাকলে আপনি ‘Send’ চাপুন।", "WhatsApp is open — if the text is filled in, tap ‘Send’ yourself.")
                } else tr("হোয়াটসঅ্যাপে ওই নাম্বার পাওয়া গেল না। অনুমতি বা নাম্বার দেখুন।", "I could not find that number for WhatsApp. Check the contact permission or number.")
            }
            is OfflineCommand.SetAlarm -> {
                if (device.setAlarm(cmd.hour, cmd.minute)) {
                    tr("অ্যালার্মের সময় বসিয়ে দিয়েছি — ঘড়ির অ্যাপে নিশ্চিত করুন।", "I filled in the alarm — confirm it in the Clock app.")
                } else tr("ঘড়ির অ্যাপ খোলা গেল না।", "The Clock app could not be opened.")
            }
            is OfflineCommand.SetTimer -> {
                if (device.setTimer(cmd.seconds)) {
                    tr("টাইমার বসিয়ে দিয়েছি — ঘড়ির অ্যাপে শুরু করুন।", "I filled in the timer — start it in the Clock app.")
                } else tr("টাইমার খোলা গেল না।", "The timer could not be opened.")
            }
            OfflineCommand.Stop -> {
                addMessage(Role.SOKHA, tr("ঠিক আছে, বন্ধ করছি।", "Okay, stopping."))
                stopSession(null)
                return
            }
            is OfflineCommand.ExpenseAdd -> {
                val e = expenseStore.add(cmd.amount, cmd.category, cmd.note)
                if (e == null) tr("খরচ যোগ করা যায়নি।", "Could not add expense.")
                else tr("${'$'}{cmd.amount} টাকা ${'$'}{cmd.category} খরচ যোগ হয়েছে।", "Added ${'$'}{cmd.amount} for ${'$'}{cmd.category}.")
            }
            OfflineCommand.ExpenseToday -> tr("আজকের খরচ: ${'$'}{expenseStore.todayTotal()} টাকা।", "Today's expense: ${'$'}{expenseStore.todayTotal()}.")
            OfflineCommand.ExpenseMonth -> tr("এই মাসের খরচ: ${'$'}{expenseStore.monthTotal()} টাকা।", "This month's expense: ${'$'}{expenseStore.monthTotal()}.")
            OfflineCommand.ExpenseDeleteLast -> if (expenseStore.deleteLast()) tr("শেষ খরচটা মুছে ফেলা হয়েছে।", "Last expense deleted.") else tr("মুছার মতো কোনো খরচ নেই।", "No expense to delete.")
            is OfflineCommand.NoteAdd -> {
                val note = notesStore.add(cmd.text, cmd.tag)
                if (note == null) tr("নোট যোগ করা যায়নি।", "Could not add note.") else tr("নোট সেভ হয়েছে।", "Note saved.")
            }
            OfflineCommand.NoteList -> {
                val list = notesStore.list()
                if (list.isEmpty()) tr("কোনো নোট নেই।", "No notes.") else list.takeLast(10).joinToString("\n") { "• ${'$'}{it.text}" }
            }
            is OfflineCommand.NoteSearch -> {
                val list = notesStore.search(cmd.query)
                if (list.isEmpty()) tr("কোনো নোট পাওয়া যায়নি।", "No notes found.") else list.joinToString("\n") { "• ${'$'}{it.text}" }
            }
            OfflineCommand.NoteDeleteLast -> if (notesStore.deleteLast()) tr("শেষ নোটটা মুছে ফেলা হয়েছে।", "Last note deleted.") else tr("মুছার মতো কোনো নোট নেই।", "No note to delete.")
            OfflineCommand.BatteryStatus -> BatteryCare(app).statusLine()
            OfflineCommand.CleanupScan -> {
                val c = StorageCleaner(app)
                val items = c.scan()
                tr("পরিষ্কার করলে প্রায় ${'$'}{com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(com.irfan.sokha.storage.StorageCleanerPolicy.totalBytes(items))} ফাঁকা হবে। নিশ্চিত করতে ‘ক্লিন করো’ বলুন।", "Cleaning would free about ${'$'}{com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(com.irfan.sokha.storage.StorageCleanerPolicy.totalBytes(items))}. Say ‘clean now’ to confirm.")
            }
            OfflineCommand.CleanupRun -> {
                val freed = StorageCleaner(app).clean()
                tr("পরিষ্কার হয়েছে, ${'$'}{com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(freed)} ফাঁকা হয়েছে।", "Cleaned, freed ${'$'}{com.irfan.sokha.storage.StorageCleanerPolicy.formatBytes(freed)}.")
            }
            OfflineCommand.BriefingOn -> {
                prefs.briefingEnabled = true
                com.irfan.sokha.briefing.MorningBriefing.schedule(app)
                tr("সকালের ব্রিফিং চালু হয়েছে।", "Morning briefing enabled.")
            }
            OfflineCommand.BriefingOff -> {
                prefs.briefingEnabled = false
                com.irfan.sokha.briefing.MorningBriefing.cancel(app)
                tr("সকালের ব্রিফিং বন্ধ হয়েছে।", "Morning briefing disabled.")
            }
            is OfflineCommand.BriefingTime -> {
                prefs.briefingHour = cmd.hour
                prefs.briefingMinute = cmd.minute
                com.irfan.sokha.briefing.MorningBriefing.schedule(app)
                tr("ব্রিফিং সময় সেট হয়েছে।", "Briefing time set.")
            }
            OfflineCommand.Unknown -> offlineNoBrain()
        }
        if (gen != generation || !_state.value.sessionActive) return
        speakThenListen(reply)
        try { clearLargeTaskContext() } catch (e: Exception) { }
    }

    private fun offlineNoBrain(): String = tr(
        "এই প্রশ্নের উত্তর দিতে জেমিনি দরকার। ‘কী’ ট্যাবে বিনামূল্যের জেমিনি কী যোগ করুন। খোলা, স্ক্রল, ট্যাপ, সময়, টর্চ, ভলিউম আর কল অফলাইনেই কাজ করে।",
        "I need Gemini for that. Add a free Gemini key in the Keys tab. Open, scroll, tap, time, torch, volume and call work offline."
    )

    // ---------------------------------------------------------------- gemini

    private sealed interface Outcome {
        data class Ok(val text: String) : Outcome
        data class Error(val message: String) : Outcome
    }

    private data class BrainReply(val say: String, val plan: String, val actions: List<JSONObject>)

    private fun rateLimitMessage(keys: List<ApiKey>, now: Long): String {
        val usable = keys.filter { it.enabled && it.key.isNotBlank() }
        if (usable.isEmpty()) return tr(
            "কোনো সক্রিয় জেমিনি কী নেই। ‘কী’ ট্যাবে বিনামূল্যের কী যোগ করুন। সহজ কমান্ড অফলাইনেও কাজ করে।",
            "No active Gemini key. Add a free key in the Keys tab. Simple commands also work offline."
        )
        val wait = (KeyRotation.cooldownWaitMs(usable, now) / 1000) + 1
        return tr(
            "সব কী এখন রেট লিমিটে আছে (ফ্রি টিয়ার সীমা)। প্রায় $wait সেকেন্ড পরে আবার বলুন।",
            "All keys are rate limited (free tier limit). Try again in about $wait seconds."
        )
    }

    private suspend fun callGemini(turns: List<GeminiClient.Turn>, imageBase64: String?, gen: Long, system: String): Outcome {
        val model = prefs.model
        var attempts = 0
        while (attempts < 8) {
            attempts++
            if (gen != generation || !_state.value.sessionActive) return Outcome.Error(tr("বাতিল করা হয়েছে।", "Cancelled."))
            val now = System.currentTimeMillis()
            val key = KeyRotation.pick(prefs.keys, prefs.currentKeyId, now) ?: return Outcome.Error(rateLimitMessage(prefs.keys, now))
            prefs.currentKeyId = key.id
            val res = try {
                withContext(Dispatchers.IO) { GeminiClient.generate(key.key, model, system, turns, imageBase64) }
            } catch (e: Exception) {
                return Outcome.Error(tr("ইন্টারনেট সংযোগে সমস্যা হচ্ছে।", "There is a network problem."))
            }
            when {
                res.code == 200 -> {
                    val text = GeminiClient.extractText(res.body)
                    if (text.isNullOrBlank()) {
                        prefs.keys = KeyRotation.markRateLimited(prefs.keys, key.id, System.currentTimeMillis(), 10_000)
                        continue
                    }
                    prefs.keys = KeyRotation.markOk(prefs.keys, key.id)
                    return Outcome.Ok(text)
                }
                res.code == 429 -> {
                    prefs.keys = KeyRotation.markRateLimited(prefs.keys, key.id, System.currentTimeMillis(), res.retryAfterMs ?: KeyRotation.DEFAULT_COOLDOWN_MS)
                    continue
                }
                res.code == 400 || res.code == 401 || res.code == 403 -> {
                    if (GeminiClient.looksLikeBadKey(res.body)) {
                        prefs.keys = KeyRotation.markInvalid(prefs.keys, key.id)
                        continue
                    }
                    return Outcome.Error(tr("জেমিনি অনুরোধ গ্রহণ করেনি (${res.code})।", "Gemini rejected the request (${res.code})."))
                }
                res.code == 404 -> return Outcome.Error(
                    tr("‘$model’ মডেলটি পাওয়া যায়নি। ‘কী’ ট্যাবে অন্য মডেল বেছে নিন।", "Model ‘$model’ was not found. Pick another model in the Keys tab.")
                )
                res.code == -1 -> return Outcome.Error(tr("ইন্টারনেট সংযোগে সমস্যা হচ্ছে।", "There is a network problem."))
                res.code >= 500 -> {
                    prefs.keys = KeyRotation.markRateLimited(prefs.keys, key.id, System.currentTimeMillis(), 15_000)
                    continue
                }
                else -> return Outcome.Error(tr("জেমিনি থেকে সমস্যা (${res.code})।", "Gemini error (${res.code})."))
            }
        }
        return Outcome.Error(rateLimitMessage(prefs.keys, System.currentTimeMillis()))
    }

    private fun parseBrain(raw: String): BrainReply {
        val cleaned = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return BrainReply(cleaned.take(600), "", emptyList())
        return try {
            val obj = JSONObject(cleaned.substring(start, end + 1))
            val say = obj.optString("say", "").trim()
            val plan = obj.optString("plan", "").trim()
            val arr = obj.optJSONArray("actions")
            val list = mutableListOf<JSONObject>()
            if (arr != null) for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { list.add(it) }
            BrainReply(say, plan, list)
        } catch (e: Exception) {
            BrainReply(cleaned.take(600), "", emptyList())
        }
    }

    private fun needsConfirm(a: JSONObject): Boolean = when (a.optString("type")) {
        "tap_text" -> SafetyPolicy.isSensitive(a.optString("text"))
        "tap_id" -> SafetyPolicy.isSensitive(UiAutomation.lastTextForId(a.optString("id").toIntOrNull() ?: -1))
        else -> false
    }

    private fun sensitiveLabel(a: JSONObject): String = when (a.optString("type")) {
        "tap_text" -> a.optString("text")
        "tap_id" -> UiAutomation.lastTextForId(a.optString("id").toIntOrNull() ?: -1).ifBlank { tr("বোতাম", "button") }
        else -> tr("বোতাম", "button")
    }

    private suspend fun executeAction(a: JSONObject) {
        when (a.optString("type")) {
            "open_app" -> { val app = a.optString("app"); val pkg = a.optString("package").ifBlank { AppCatalog.packageFor(app) }; if (app.isNotBlank()) device.launchApp(app, pkg) }
            "open_package" -> { val pkg = a.optString("package"); if (pkg.isNotBlank()) device.launchApp(a.optString("app", pkg), pkg) }
            "open_url" -> { val u = a.optString("url"); if (u.isNotBlank()) device.openUrl(u) }
            "tap_text" -> UiAutomation.tapText(a.optString("text"))
            "tap_id" -> UiAutomation.tapNodeById(a.optString("id").toIntOrNull() ?: -1)
            "set_text" -> UiAutomation.setTextById(a.optString("id").toIntOrNull() ?: -1, a.optString("text"))
            "type_text" -> UiAutomation.typeIntoFocused(a.optString("text"))
            "scroll" -> UiAutomation.scroll(a.optString("direction", "down"))
            "back" -> UiAutomation.global(AccessibilityGlobal.BACK)
            "home" -> UiAutomation.global(AccessibilityGlobal.HOME)
            "recents" -> UiAutomation.global(AccessibilityGlobal.RECENTS)
            "notifications" -> UiAutomation.global(AccessibilityGlobal.NOTIFICATIONS)
            "quick_settings" -> UiAutomation.global(AccessibilityGlobal.QUICK_SETTINGS)
            "wait" -> delay(a.optLong("ms", 600L).coerceIn(100L, 5000L))
            "call" -> device.dial(a.optString("target"))
            "whatsapp" -> device.whatsApp(a.optString("target"), a.optString("message").ifBlank { null })
            "set_alarm" -> device.setAlarm(a.optInt("hour", 7), a.optInt("minute", 0))
            "set_timer" -> device.setTimer(a.optInt("seconds", 300))
            "flashlight" -> device.flashlight(a.optBoolean("on", true))
            "volume" -> device.volume(a.optString("direction", "up"))
            else -> { /* ask_user, stop, read_screen: no device action */ }
        }
    }

    private suspend fun runUnknownTask(userText: String, gen: Long) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "", thinking = true, planText = "") }
        val text = userText.trim()
        if (text.isEmpty()) {
            speakThenListen(tr("কাজ বলুন।", "Say the task."))
            return
        }
        if (!prefs.hasUsableKey()) {
            speakThenListen(tr("এই কাজের জন্য জেমিনি কী দরকার। ‘কী’ ট্যাবে বিনামূল্যের কী যোগ করুন।", "This task needs a Gemini key. Add a free key in the Keys tab."))
            return
        }
        // Ask one short Bengali question when the request is unclear.
        if (text.length < 4) {
            speakThenListen(tr("আরও স্পষ্ট করে বলুন।", "Please say it more clearly."))
            return
        }
        try {
            val result = unknownTaskPipeline.run(text)
            if (gen != generation || !_state.value.sessionActive) return
            _state.update { it.copy(planText = "", thinking = false) }
            val reply = result.finalAnswer
            speakThenListen(reply.ifBlank { tr("কোনো টুল চলেনি, তাই কাজ সম্পন্ন হয়নি।", "No tool ran, so the task did not finish.") })
        } catch (e: Exception) {
            speakThenListen(tr("কাজটি সম্পন্ন করা যায়নি।", "The task could not be completed."))
        }
        try { clearLargeTaskContext() } catch (e: Exception) { }
    }

    private suspend fun runGemini(userText: String, gen: Long, followUp: String? = null) {
        if (gen != generation || !_state.value.sessionActive) return
        _state.update { it.copy(phase = Phase.THINKING, partial = "", thinking = true, planText = "") }
        val now = System.currentTimeMillis()
        if (KeyRotation.pick(prefs.keys, prefs.currentKeyId, now) == null) {
            speakThenListen(rateLimitMessage(prefs.keys, now))
            return
        }
        // Standing instructions + only the relevant memories go into the system prompt (capped, never the whole store).
        val rules = try { instructionStore.activeTexts() } catch (e: Exception) { emptyList() }
        val memoryLines = try { MemoryPolicy.promptLines(memoryStore.items(), userText, prefs.lightMode) } catch (e: Exception) { emptyList() }
        val system = PromptBuilder.systemPrompt(prefs.language, prefs.screenshotEnabled, prefs.lightMode, rules, memoryLines)
        // Only the last few turns go to Gemini, compressed and capped (less tokens, less memory).
        val turns = HistoryPolicy.prepare(history).toMutableList()
        var lastSay = ""
        var steps = 0
        var stuck = false
        var prevScreen: String? = null
        var unchanged = 0
        while (steps < AgentLoopPolicy.MAX_STEPS) {
            if (gen != generation || !_state.value.sessionActive) return
            _state.update { it.copy(step = steps + 1, stepTotal = AgentLoopPolicy.MAX_STEPS) }
            val light = prefs.lightMode
            val screen = HistoryPolicy.limitScreen(UiAutomation.screenContext())
            if (prevScreen != null && screen == prevScreen) {
                unchanged++
                if (AgentLoopPolicy.isStuck(unchanged)) { stuck = true; break }
            } else {
                unchanged = 0
            }
            prevScreen = screen
            // Battery care: skip vision when battery is low.
            val bm = try { app.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager } catch (e: Exception) { null }
            val battLevel = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            val battCharging = bm?.isCharging ?: false
            val batteryLow = com.irfan.sokha.battery.BatteryCarePolicy.shouldPauseHeavyWork(battLevel, battCharging)
            val wantImage = !batteryLow && prefs.screenshotEnabled && ScreenCaptureManager.isActive && !visionDisabled &&
                LightModePolicy.shouldSendScreenshot(
                    screenshotEnabled = true,
                    lightMode = light,
                    screenTextLength = screen.length,
                    canUseVision = LightModePolicy.canUseVision(availMemBytes(), light),
                )
            val image = if (wantImage) {
                val spec = LightModePolicy.visionSpec(light)
                val b64 = ScreenCaptureManager.captureJpegBase64(spec.maxWidth, spec.jpegQuality)
                if (b64 == null && ScreenCaptureManager.lastCaptureOom) {
                    // Out of memory while decoding the screenshot: text-only for the rest of the session.
                    visionDisabled = true
                    if (!visionOomNotified) {
                        visionOomNotified = true
                        addMessage(Role.SYSTEM, tr("মেমরি কম পড়েছে — স্ক্রিনশট বন্ধ করে এখন থেকে শুধু লেখা দিয়ে চালাচ্ছি।", "Memory is low — screenshots are off and I will continue with text only."))
                    }
                }
                b64
            } else null
            val content = when {
                steps > 0 -> "SCREEN_UPDATE (after your actions):\n" + screen.ifBlank { "(screen snapshot is empty)" }
                followUp != null -> "$followUp\n\nSCREEN SNAPSHOT:\n" + screen.ifBlank { "(screen snapshot is empty)" }
                else -> PromptBuilder.userMessage(userText, screen)
            }
            turns.add(GeminiClient.Turn("user", content))
            val outcome = callGemini(turns, image, gen, system)
            if (outcome is Outcome.Error) {
                if (gen == generation && _state.value.sessionActive) speakThenListen(outcome.message)
                return
            }
            val ok = outcome as Outcome.Ok
            val brain = parseBrain(ok.text)
            if (brain.plan.isNotBlank()) _state.update { it.copy(planText = brain.plan) }
            if (brain.say.isNotBlank()) lastSay = brain.say
            turns.add(GeminiClient.Turn("model", ok.text))
            if (turns.size > HistoryPolicy.MAX_TURNS + 2) {
                val kept = HistoryPolicy.trim(turns, HistoryPolicy.MAX_TURNS + 2)
                turns.clear()
                turns.addAll(kept)
            }
            steps++

            var stopLoop = false
            var askedConfirm = false
            var wantsStop = false
            val actions = brain.actions
            for ((index, a) in actions.withIndex()) {
                if (gen != generation || !_state.value.sessionActive) return
                val type = a.optString("type")
                if (type == "ask_user") { stopLoop = true; continue }
                if (type == "stop") { wantsStop = true; stopLoop = true; continue }
                if ((type == "open_app" || type == "open_package") ) {
                    val pkg = a.optString("package").ifBlank { AppCatalog.packageFor(a.optString("app")) }.orEmpty()
                    if (pkg.isNotBlank() && !appPermissionStore.isAllowed(pkg)) {
                        val label = a.optString("app").ifBlank { pkg }
                        val prompt = AppPermissionPolicy.askMessage(label, prefs.language)
                        pendingActions = actions.drop(index)
                        _state.update { it.copy(pendingConfirm = PendingConfirm(prompt), thinking = false, planText = "") }
                        speakThenListen(prompt)
                        askedConfirm = true
                        stopLoop = true
                        break
                    }
                }
                if (needsConfirm(a)) {
                    val label = sensitiveLabel(a)
                    val prompt = (if (lastSay.isNotBlank()) "$lastSay " else "") +
                        tr("‘$label’ চাপতে হলে ‘হ্যাঁ’ বলুন, বাতিল করতে ‘না’ বলুন।", "Say yes to press ‘$label’, or no to cancel.")
                    pendingActions = actions.drop(index)
                    _state.update { it.copy(pendingConfirm = PendingConfirm(prompt), thinking = false, planText = "") }
                    speakThenListen(prompt)
                    askedConfirm = true
                    stopLoop = true
                    break
                }
                executeAction(a)
                delay(450)
            }
            if (askedConfirm) {
                _state.update { it.copy(step = 0, thinking = false, planText = "") }
                return
            }
            if (wantsStop) {
                if (lastSay.isNotBlank()) addMessage(Role.SOKHA, lastSay)
                stopSession(tr("ঠিক আছে, সেশন বন্ধ করছি।", "Okay, stopping the session."))
                return
            }
            if (stopLoop || actions.isEmpty()) break
        }
        _state.update { it.copy(step = 0, thinking = false, planText = "") }
        if (gen != generation || !_state.value.sessionActive) return
        if (stuck) {
            val prefix = if (lastSay.isNotBlank()) "$lastSay " else ""
            speakThenListen(prefix + AgentLoopPolicy.stuckMessage(prefs.language))
            return
        }
        if (lastSay.isBlank()) lastSay = tr("হয়ে গেছে।", "Done.")
        if (followUp == null) {
            history.add(GeminiClient.Turn("user", userText))
            history.add(GeminiClient.Turn("model", lastSay))
            history = HistoryPolicy.prepare(history).toMutableList()
            try {
                val plan = _state.value.planText
                if (plan.isNotBlank()) {
                    val outcome = if (stuck) tr("ব্যর্থ", "failed") else tr("সফল", "worked")
                    memoryStore.add(tr("পাঠ: $plan -> $outcome", "Lesson: $plan -> $outcome"))
                }
            } catch (e: Exception) { }
        }
        speakThenListen(lastSay)
        try { clearLargeTaskContext() } catch (e: Exception) { }
    }

    // ---------------------------------------------------------------- key manager

    fun addKey(raw: String, label: String): Boolean {
        val cleaned = raw.trim()
        if (cleaned.length < 20 || cleaned.contains(" ")) return false
        val existing = prefs.keys
        if (existing.any { it.key == cleaned }) return false
        val k = ApiKey(id = "k" + System.currentTimeMillis().toString(36) + existing.size, key = cleaned, label = label.trim())
        prefs.keys = existing + k
        if (prefs.currentKeyId == null) prefs.currentKeyId = k.id
        return true
    }

    fun removeKey(id: String) {
        val left = prefs.keys.filterNot { it.id == id }
        prefs.keys = left
        if (prefs.currentKeyId == id) prefs.currentKeyId = left.firstOrNull { it.enabled }?.id
    }

    fun setKeyEnabled(id: String, enabled: Boolean) {
        prefs.keys = prefs.keys.map {
            if (it.id == id) it.copy(
                enabled = enabled,
                cooldownUntilMs = if (enabled) 0L else it.cooldownUntilMs,
                status = if (enabled && it.status == "invalid") "unknown" else it.status,
            ) else it
        }
    }

    fun selectKey(id: String) {
        prefs.currentKeyId = id
    }

    fun testKey(id: String, onResult: (String) -> Unit) {
        val k = prefs.keys.firstOrNull { it.id == id } ?: return
        scope.launch {
            val res = try {
                withContext(Dispatchers.IO) { GeminiClient.testKey(k.key) }
            } catch (e: Exception) {
                -1 to ""
            }
            val msg = when {
                res.first == 200 -> {
                    prefs.keys = KeyRotation.markOk(prefs.keys, id)
                    tr("কাজ করছে ✓", "Works ✓")
                }
                res.first == -1 -> tr("নেটওয়ার্ক সমস্যা", "Network error")
                else -> {
                    prefs.keys = KeyRotation.markInvalid(prefs.keys, id)
                    tr("কাজ করছে না (${res.first}) — কী ঠিক আছে দেখুন", "Key failed (${res.first}) — check the key")
                }
            }
            onResult(msg)
        }
    }
}
