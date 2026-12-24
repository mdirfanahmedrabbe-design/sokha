package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.BuildConfig
import android.content.Intent
import com.irfan.sokha.MainActivity
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.service.ScreenCaptureService
import com.irfan.sokha.service.WakeWordService

@Composable
fun SettingsScreen(
    engine: SokhaEngine,
    lang: String,
    resumeTick: Int,
    onReplayOnboarding: () -> Unit,
) {
    val prefs = engine.prefs
    val tick by prefs.changes.collectAsState()
    val context = LocalContext.current
    val accessibilityOn = isAccessibilityOn()
    val batteryOff = isIgnoringBattery(context)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = tr(lang, "সেটিংস", "Settings"),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "ভাষা", "Language"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = prefs.language == "bn", onClick = { prefs.language = "bn" }, label = { Text("বাংলা") })
                    FilterChip(selected = prefs.language == "en", onClick = { prefs.language = "en" }, label = { Text("English") })
                }
                Spacer(Modifier.height(10.dp))
                Text(tr(lang, "সেশনের সময়সীমা", "Session time limit"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 20).forEach { min ->
                        FilterChip(
                            selected = prefs.sessionMinutes == min,
                            onClick = { prefs.sessionMinutes = min },
                            label = {
                                Text(
                                    if (lang == "en") "$min min" else com.irfan.sokha.assistant.OfflineCommandParser.toBengaliDigits(min.toString()) + " মিনিট"
                                )
                            },
                        )
                    }
                }
                Text(
                    text = tr(lang, "সময় শেষ হলে সেশন নিজে থেকেই বন্ধ হয়। দরকার হলে সেশনের মধ্যে ‘+৫ মিনিট’ চাপুন।", "When time is up the session stops by itself. Tap ‘+5 min’ inside a session if you need more."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "হালকা মোড (২ GB RAM)", "Light mode (2 GB RAM)"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            tr(
                                lang,
                                "কম মেমরির ফোনের জন্য। স্ক্রিনশট ছোট ও কম পাঠায় (৭২০px, কোয়ালিটি ৬০), স্ক্রিনে কোনো লেখা না থাকলেই কেবল ছবি পাঠায়, পুরনো কথা কম মনে রাখে আর মেমরি কম হলে ছবি পাঠানো বন্ধ করে দেয়। ৩ GB-এর কম RAM থাকলে এটি নিজে থেকেই চালু থাকে।",
                                "For low-memory phones. Smaller, rarer screenshots (720px, quality 60), screenshots only when the screen has no text, shorter chat memory, and no screenshots when free memory is low. Turns on by default when RAM is under 3 GB."
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Switch(checked = prefs.lightMode, onCheckedChange = { prefs.lightMode = it })
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "উত্তর শোনাও (TTS)", "Speak replies (TTS)"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            tr(lang, "বাংলা ভয়েস (bn-BD), না থাকলে ইংরেজি ভয়েস।", "Bengali voice (bn-BD), English fallback."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                    Switch(checked = prefs.ttsEnabled, onCheckedChange = { prefs.ttsEnabled = it })
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "স্ক্রিনশট জেমিনিকে পাঠাও (ঐচ্ছিক)", "Send a screenshot to Gemini (optional)"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            tr(
                                lang,
                                "শুধু খালি স্ক্রিনের জন্য (গেম, ছবি এডিটর)। স্ক্রিন টেক্সট খালি হলে স্ক্রিনের ছবি পাঠানো হয়। অনুমতি লাগে, ব্যাটারি ও ডেটা একটু বেশি খরচ হয়।",
                                "Only for empty screens (games, canvas apps). A screenshot is sent when the screen text is empty. Needs consent and uses a little more battery and data."
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Switch(checked = prefs.screenshotEnabled, onCheckedChange = { prefs.screenshotEnabled = it })
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "ব্যাকগ্রাউন্ড স্ব-মূল্যায়ন", "Background self-eval"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(tr(lang, "দিনে একবার কাজের সারাংশ তৈরি করে। ব্যাটারি ও নেটওয়ার্ক সীমা মেনে চলে।", "Builds a daily task summary. Respects battery and network limits."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Switch(checked = engine.prefs.backgroundWorkEnabled, onCheckedChange = { engine.scheduleBackgroundWork(it) })
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "অটো-সেন্ড (হোয়াটসঅ্যাপ)", "Auto-send (WhatsApp)"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "গ্লোবাল অটো-সেন্ড", "Global auto-send"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(tr(lang, "চালু থাকলে নির্বাচিত কন্টাক্টে সরাসরি পাঠায়।", "Sends directly to selected contacts when on."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Switch(checked = engine.autoSendStore.isGlobalEnabled(), onCheckedChange = { engine.autoSendStore.setGlobal(it) })
                }
                Spacer(Modifier.height(8.dp))
                var newContact by remember { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.OutlinedTextField(
                        value = newContact,
                        onValueChange = { newContact = it },
                        label = { Text(tr(lang, "কন্টাক্ট", "Contact")) },
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { if (newContact.isNotBlank()) { engine.autoSendStore.setContact(newContact, true); newContact = "" } }) {
                        Text(tr(lang, "যোগ", "Add"))
                    }
                }
                Spacer(Modifier.height(6.dp))
                engine.autoSendStore.contacts().forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(c, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        OutlinedButton(onClick = { engine.autoSendStore.setContact(c, false) }) { Text(tr(lang, "বন্ধ", "Off")) }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "ওয়েক ওয়ার্ড (সখা)", "Wake word (Sokha)"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            tr(lang, "চালু থাকলে স্ক্রিন অন ও অ্যাপ সামনে/চার্জে থাকলে সখা শুনবে। ব্যাটারি বেশি খরচ হয়; স্ক্রিন বন্ধ হলে থেমে যায়। ফোনের নিজস্ব বাংলা ভয়েস ডেটা থাকতে হবে।", "Listens only while the screen is on and the app is foreground or charging. Uses more battery; stops when the screen is off. The phone's own Bengali speech data must be installed."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Switch(
                        checked = prefs.wakeWordEnabled,
                        onCheckedChange = { checked ->
                            prefs.wakeWordEnabled = checked
                            if (checked) WakeWordService.start(context) else WakeWordService.stop(context)
                        }
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "পপ-আপ ও টাচ গার্ড", "Popup and touch guard"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "অবতার দেখাও", "Show avatar"), fontSize = 13.sp)
                    }
                    Switch(checked = prefs.popupAvatarEnabled, onCheckedChange = { prefs.popupAvatarEnabled = it })
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "পপ-আপ ভয়েস", "Popup voice"), fontSize = 13.sp)
                    }
                    Switch(checked = prefs.popupVoiceEnabled, onCheckedChange = { prefs.popupVoiceEnabled = it })
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "টাচ ব্লক", "Touch block"), fontSize = 13.sp)
                    }
                    Switch(checked = prefs.touchBlockEnabled, onCheckedChange = { prefs.touchBlockEnabled = it })
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "প্রতি ধাপে বলো", "Speak every step"), fontSize = 13.sp)
                    }
                    Switch(checked = prefs.speakEveryStepEnabled, onCheckedChange = { prefs.speakEveryStepEnabled = it })
                }
                Spacer(Modifier.height(6.dp))
                val camLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    prefs.cameraEnabled = granted
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "ক্যামেরা", "Camera"), fontSize = 13.sp)
                    }
                    Switch(checked = prefs.cameraEnabled, onCheckedChange = { checked ->
                        if (checked) {
                            val ctx = context
                            if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                prefs.cameraEnabled = true
                            } else {
                                camLauncher.launch(android.Manifest.permission.CAMERA)
                            }
                        } else {
                            prefs.cameraEnabled = false
                        }
                    })
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { prefs.popupX = 8; prefs.popupY = 140 }) {
                    Text(tr(lang, "অবস্থান রিসেট", "Reset position"))
                }
                Spacer(Modifier.height(4.dp))
                Text(tr(lang, "জরুরি বন্ধ: বড় লাল STOP বোতাম চাপুন বা ভলিউম-ডাউন চেপে ধরে রাখুন।", "Emergency stop: press the big red STOP button or long-press volume down."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "স্ক্রিন ক্যাপচারের অনুমতি", "Screen capture permission"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(lang, "অনুমতি না থাকলে ‘স্ক্রিনে কী আছে’ কাজ করবে না।", "Vision will not work without permission."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val i = Intent(context, MainActivity::class.java).apply {
                            action = MainActivity.ACTION_REQUEST_SCREEN_CAPTURE
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(i)
                    }) { Text(tr(lang, "অনুমতি চাই", "Request permission")) }
                    OutlinedButton(onClick = { ScreenCaptureService.stop(context) }) { Text(tr(lang, "বন্ধ", "Stop")) }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "অনুমতির অবস্থা", "Permission status"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                StatusRow(tr(lang, "অ্যাক্সেসিবিলিটি (সখা কন্ট্রোলস)", "Accessibility (Sokha Controls)"), accessibilityOn, lang)
                StatusRow(tr(lang, "ব্যাটারি অপটিমাইজেশন বন্ধ", "Battery optimization off"), batteryOff, lang)
                StatusRow(tr(lang, "মাইক্রোফোন", "Microphone"), hasPermission(context, android.Manifest.permission.RECORD_AUDIO), lang)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openAccessibilitySettings(context) }, shape = RoundedCornerShape(50)) {
                        Text(tr(lang, "অ্যাক্সেসিবিলিটি", "Accessibility"))
                    }
                    OutlinedButton(onClick = { requestIgnoreBattery(context) }, shape = RoundedCornerShape(50)) {
                        Text(tr(lang, "ব্যাটারি", "Battery"))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onReplayOnboarding, shape = RoundedCornerShape(50)) {
                    Text(tr(lang, "সেটআপ উইজার্ড আবার দেখুন", "Show setup wizard again"))
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(lang, "সকালের ব্রিফিং", "Morning briefing"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(tr(lang, "প্রতিদিন নির্ধারিত সময়ে নোটিফিকেশন।", "Daily notification at chosen time."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Switch(checked = prefs.briefingEnabled, onCheckedChange = { prefs.briefingEnabled = it; if (it) com.irfan.sokha.briefing.MorningBriefing.schedule(context) else com.irfan.sokha.briefing.MorningBriefing.cancel(context) })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 7, 8, 9).forEach { h ->
                        FilterChip(
                            selected = prefs.briefingHour == h,
                            onClick = { prefs.briefingHour = h; com.irfan.sokha.briefing.MorningBriefing.schedule(context) },
                            label = { Text(if (lang == "en") "$h:00" else com.irfan.sokha.assistant.OfflineCommandParser.toBengaliDigits(h.toString()) + "টা") }
                        )
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "সংস্করণ", "Version"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text("v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Text(tr(lang, "আপডেট চেক করতে চ্যাটে “আপডেট দেখো” বলুন।", "Say “আপডেট দেখো” in chat to check for updates."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "গলা (TTS) পরীক্ষা", "Voice (TTS) test"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(tr(lang, "তিনটি বাংলা নমুনা শুনে দেখুন।", "Listen to three Bengali samples."), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { engine.playVoiceSample(if (lang == "en") "I am happy today, thank you!" else "আজ খুব ভালো লাগছে, ধন্যবাদ!", com.irfan.sokha.voice.Emotion.HAPPY) }) {
                        Text(tr(lang, "খুশি", "Happy"))
                    }
                    Button(onClick = { engine.playVoiceSample(if (lang == "en") "Sorry, I could not do it." else "দুঃখিত, আমি পারিনি।", com.irfan.sokha.voice.Emotion.SAD) }) {
                        Text(tr(lang, "দুঃখ", "Sad"))
                    }
                    Button(onClick = { engine.playVoiceSample(if (lang == "en") "Urgent! Look now." else "জরুরি! এখনই দেখুন।", com.irfan.sokha.voice.Emotion.URGENT) }) {
                        Text(tr(lang, "জরুরি", "Urgent"))
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    tr(lang, "নিরাপত্তা সতর্কতা", "Safety warnings"),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    tr(
                        lang,
                        "• কিছু ব্যাংকিং ও পেমেন্ট অ্যাপ অ্যাক্সেসিবিলিটি সার্ভিস ব্লক করে — সেখানে সখা কাজ করবে না, নিজে করুন।\n" +
                            "• কিছু পাঠানো, অর্ডার, পেমেন্ট বা ডিলিট করার আগে সখা সবসময় স্ক্রিনে হ্যাঁ/না জিজ্ঞেস করে।\n" +
                            "• পিন, পাসওয়ার্ড বা OTP কখনও সখার কাছে বলবেন না।\n" +
                            "• কল ও হোয়াটসঅ্যাপে সখা শুধু নাম্বার/লেখা বসায়; শেষ বোতাম আপনি চাপবেন।\n" +
                            "• সেশন শেষ হলে নোটিফিকেশন ও ভাসমান STOP বোতাম সরে যায়।",
                        "• Some banking and payment apps block accessibility services — Sokha will not work there, use them yourself.\n" +
                            "• Before sending, ordering, paying or deleting, Sokha always asks yes/no on screen.\n" +
                            "• Never tell PINs, passwords or OTPs to Sokha.\n" +
                            "• For calls and WhatsApp, Sokha only fills the number/text; you press the final button.\n" +
                            "• When a session ends, the notification and floating STOP button go away."
                    ),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, lang: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(
            text = if (ok) tr(lang, "ঠিক আছে ✓", "OK ✓") else tr(lang, "দরকার", "Needed"),
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}