package com.irfan.sokha.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine

private const val TOTAL_STEPS = 5

@Composable
fun OnboardingScreen(
    engine: SokhaEngine,
    lang: String,
    resumeTick: Int,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    val key = resumeTick * 31 + refresh

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    val accessibilityOn = remember(key) { isAccessibilityOn() }
    val micOn = remember(key) { hasPermission(context, Manifest.permission.RECORD_AUDIO) }
    val notifOn = remember(key) { notificationsAllowed(context) }
    val batteryOff = remember(key) { isIgnoringBattery(context) }
    val overlayOn = remember(key) { canDrawOverlay(context) }
    val contactsOn = remember(key) { hasPermission(context, Manifest.permission.READ_CONTACTS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = tr(lang, "সখা — সেটআপ", "Sokha — Setup"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { engine.prefs.language = if (lang == "bn") "en" else "bn" }) {
                Text(if (lang == "bn") "English" else "বাংলা")
            }
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (step + 1).toFloat() / TOTAL_STEPS },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            text = tr(lang, "ধাপ ${step + 1} / $TOTAL_STEPS", "Step ${step + 1} / $TOTAL_STEPS"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                0 -> {
                    StepTitle(tr(lang, "সখায় স্বাগতম", "Welcome to Sokha"))
                    StepBody(
                        tr(
                            lang,
                            "সখা একটি সম্পূর্ণ ফ্রি ভয়েস সহায়ক — কোনো সাবস্ক্রিপশন নেই, পেইড অ্যাকাউন্ট নেই।\n\nমাইক বোতামে ট্যাপ করে বাংলা বা ইংরেজিতে বলুন। সখা স্ক্রিন পড়ে, অ্যাপ খোলে, ট্যাপ করে, স্ক্রল করে, লেখে, প্রশ্নের উত্তর দেয় আর কথা বলে উত্তর দেয়।\n\nপরের ধাপগুলোতে কয়েকটি অনুমতি লাগবে। প্রতিটির জন্য নিচে বোতাম আছে।",
                            "Sokha is a completely free voice assistant — no subscription, no paid account.\n\nTap the mic button and speak in Bengali or English. Sokha reads the screen, opens apps, taps, scrolls, types, answers questions and speaks its reply.\n\nThe next steps need a few permissions. Each one has a button below."
                        )
                    )
                }
                1 -> {
                    StepTitle(tr(lang, "অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন", "Turn on the accessibility service"))
                    StepBody(
                        tr(
                            lang,
                            "সখা স্ক্রিন দেখতে এবং ট্যাপ/স্ক্রল/ব্যাক/হোম করতে ‘সখা কন্ট্রোলস’ নামের অ্যাক্সেসিবিলিটি সার্ভিস ব্যবহার করে। এটি ছাড়া স্ক্রিন নিয়ন্ত্রণ কাজ করবে না।\n\nসেটিংস খুলে ‘Installed apps’ (বা ‘Downloaded apps’) → ‘সখা কন্ট্রোলস’ খুঁজে সুইচ চালু করুন। স্যামসাং ফোনে একই পথ, উপরের সুইচটি চালু করুন।",
                            "Sokha uses the ‘Sokha Controls’ accessibility service to see the screen and to tap, scroll, go back and go home. Screen control will not work without it.\n\nOpen settings, find ‘Sokha Controls’ under Installed apps (or Downloaded apps) and turn the switch on. On Samsung phones use the top switch on the same page."
                        )
                    )
                    StatusCard(
                        ok = accessibilityOn,
                        okText = tr(lang, "চালু আছে ✓", "It is on ✓"),
                        needText = tr(lang, "এখনও বন্ধ আছে", "Still off"),
                        lang = lang,
                    )
                    Button(
                        onClick = { openAccessibilitySettings(context) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr(lang, "অ্যাক্সেসিবিলিটি সেটিংস খুলুন", "Open accessibility settings")) }
                }
                2 -> {
                    StepTitle(tr(lang, "মাইক্রোফোন ও নোটিফিকেশন", "Microphone and notifications"))
                    StepBody(
                        tr(
                            lang,
                            "কথা শোনার জন্য মাইক্রোফোনের অনুমতি দরকার। সেশন চলাকালীন STOP নোটিফিকেশন দেখাতে নোটিফিকেশনের অনুমতি দরকার।",
                            "Sokha needs microphone permission to hear you. Notification permission shows the STOP notification during a session."
                        )
                    )
                    StatusCard(micOn, tr(lang, "মাইক্রোফোন: ঠিক আছে ✓", "Microphone: OK ✓"), tr(lang, "মাইক্রোফোন: অনুমতি দরকার", "Microphone: permission needed"), lang)
                    if (!micOn) {
                        Button(
                            onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr(lang, "মাইক্রোফোনের অনুমতি দিন", "Allow microphone")) }
                    }
                    StatusCard(notifOn, tr(lang, "নোটিফিকেশন: ঠিক আছে ✓", "Notifications: OK ✓"), tr(lang, "নোটিফিকেশন: অনুমতি দরকার", "Notifications: permission needed"), lang)
                    if (!notifOn) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else openNotificationSettings(context)
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr(lang, "নোটিফিকেশনের অনুমতি দিন", "Allow notifications")) }
                    }
                }
                3 -> {
                    StepTitle(tr(lang, "ব্যাটারি অপটিমাইজেশন বন্ধ করুন", "Turn off battery optimization"))
                    StepBody(
                        tr(
                            lang,
                            "ফোনের ব্যাটারি সেভার সখাকে ঘুমিয়ে দিলে ভয়েস নিয়মমতো কাজ করবে না। সখার জন্য ব্যাটারি অপটিমাইজেশন বন্ধ করুন। এটি ব্যাটারি খুব বেশি খরচ করে না, কারণ সখা শুধু কথা বলার সময় কাজ করে।",
                            "If the phone's battery saver puts Sokha to sleep, voice control stops working. Turn off battery optimization for Sokha. This does not use much battery, because Sokha only works while you talk to it."
                        )
                    )
                    StatusCard(batteryOff, tr(lang, "বন্ধ আছে ✓", "It is off ✓"), tr(lang, "এখনও চালু আছে", "Still on"), lang)
                    Button(
                        onClick = { requestIgnoreBattery(context) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr(lang, "ব্যাটারি অপটিমাইজেশন বন্ধ করুন", "Turn off battery optimization")) }
                }
                else -> {
                    StepTitle(tr(lang, "ঐচ্ছিক অনুমতি", "Optional permissions"))
                    StepBody(
                        tr(
                            lang,
                            "ভাসমান STOP বোতাম: অন্য অ্যাপের উপরে লাল STOP বোতাম দেখাতে ‘অন্য অ্যাপের উপরে দেখানোর’ অনুমতি দিন। না দিলেও নোটিফিকেশনের STOP কাজ করবে।\n\nকন্টাক্ট: ‘মা কে কল করো’ বা ‘রাহিমকে হোয়াটসঅ্যাপ করো’র মতো নাম ধরে কল/মেসেজের জন্য কন্টাক্ট পড়ার অনুমতি দরকার। না দিলে নাম্বার বলে কাজ চালানো যাবে।",
                            "Floating STOP button: allow ‘display over other apps’ to show the red STOP button on top of other apps. Without it, STOP in the notification still works.\n\nContacts: to call or WhatsApp someone by name (for example ‘Call Maa’) Sokha needs to read contacts. Without it, say the number instead."
                        )
                    )
                    StatusCard(overlayOn, tr(lang, "ভাসমান STOP: ঠিক আছে ✓", "Floating STOP: OK ✓"), tr(lang, "ভাসমান STOP: ঐচ্ছিক", "Floating STOP: optional"), lang)
                    if (!overlayOn) {
                        OutlinedButton(
                            onClick = { openOverlaySettings(context) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr(lang, "‘অন্য অ্যাপের উপরে’ অনুমতি দিন", "Allow ‘display over other apps’")) }
                    }
                    StatusCard(contactsOn, tr(lang, "কন্টাক্ট: ঠিক আছে ✓", "Contacts: OK ✓"), tr(lang, "কন্টাক্ট: ঐচ্ছিক", "Contacts: optional"), lang)
                    if (!contactsOn) {
                        OutlinedButton(
                            onClick = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(tr(lang, "কন্টাক্টের অনুমতি দিন", "Allow contacts")) }
                    }
                    StepBody(
                        tr(
                            lang,
                            "শেষ ধাপ: ‘শুরু করুন’ চাপুন। এরপর হোম স্ক্রিনে বড় মাইক বোতাম পাবেন। কুইক সেটিংস টাইল ও হোম স্ক্রিন widget যোগ করতে চাইলে Android-এর নিজের মেনু থেকে যোগ করুন।\n\nমনে রাখবেন: কিছু ব্যাংকিং অ্যাপ অ্যাক্সেসিবিলিটি ব্লক করে — সেখানে সখা কাজ করবে না।",
                            "Last step: tap ‘Start’. You will then see the big mic button on the Home screen. Add the Quick Settings tile and the home screen widget from Android's own menu if you want them.\n\nRemember: some banking apps block accessibility — Sokha will not work there."
                        )
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) {
                TextButton(onClick = { step-- }) { Text(tr(lang, "আগে", "Back")) }
            }
            Spacer(Modifier.weight(1f))
            if (step < TOTAL_STEPS - 1) {
                Button(onClick = { step++ }, shape = RoundedCornerShape(50)) {
                    Text(tr(lang, "পরবর্তী", "Next"))
                }
            } else {
                Button(onClick = onDone, shape = RoundedCornerShape(50)) {
                    Text(tr(lang, "শুরু করুন", "Start"))
                }
            }
        }
        if (step < TOTAL_STEPS - 1) {
            TextButton(onClick = onDone, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(tr(lang, "এখনই এড়িয়ে যান", "Skip for now"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StepTitle(text: String) {
    Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
}

@Composable
private fun StepBody(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusCard(ok: Boolean, okText: String, needText: String, lang: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (ok) okText else needText,
            color = if (ok) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(12.dp),
        )
    }
}
