package com.irfan.sokha.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.BuildConfig

@Composable
fun HelpScreen(lang: String) {
    val uriHandler = LocalUriHandler.current
    val sections: List<Pair<String, String>> = if (lang == "en") {
        listOf(
            "What is Sokha?" to "Sokha is a free hands-free voice assistant for Android. Tap a big mic button (or the Quick Settings tile / home screen widget / floating bubble), speak in Bengali or English, and Sokha reads the screen and controls the phone for you. No subscription, no paid account.",
            "1. Setup" to "Open the app and finish the setup wizard:\n• Turn on the ‘Sokha Controls’ accessibility service.\n• Allow microphone and notifications.\n• Allow exact alarms (for schedules and reminders).\n• Turn off battery optimization for Sokha.\n• Optional: allow ‘display over other apps’ for the floating red STOP button, and contacts so ‘call Maa’ can find the number.\nOn Samsung: Settings → Accessibility → Installed apps → Sokha Controls → turn on the top switch.",
            "2. Start and stop" to "Tap the big mic button and start speaking. The phone keeps listening hands-free after every reply. Stop in any of these ways:\n• Say ‘stop’ or ‘থামো’.\n• Tap STOP in the app, the notification, or the red floating bubble.\n• Quick Settings tile: tap again while active.\nThe session ends by itself after the time limit you chose (10 minutes by default). Tap ‘+5 min’ to extend.",
            "3. What you can say" to "Bengali: “ইউটিউব খোলো”, “নিচে স্ক্রল করো”, “সেটিংস এ ক্লিক করো”, “লেখো আমি আসছি”, “পিছনে যাও”, “হোমে যাও”, “স্ক্রিন পড়ো”, “কয়টা বাজে”, “আজকের তারিখ”, “টর্চ জ্বালাও”, “ভলিউম কমাও”, “মা কে কল করো”, “মাকে হোয়াটসঅ্যাপে মেসেজ লেখো আমি আসছি”, “সকাল ৭টায় অ্যালার্ম দাও”, “৫ মিনিটের টাইমার দাও”, “থামো”.\nEnglish: “Open YouTube”, “Scroll down”, “Tap Settings”, “Type hello”, “Go back”, “Go home”, “Read the screen”, “What time is it”, “What is today's date”, “Flashlight on”, “Volume down”, “Call Maa”, “WhatsApp Maa saying I am coming”, “Set alarm 7:30 am”, “Set a 5 minute timer”, “Stop”.",
            "4. Free Gemini key (for smart tasks and answers)" to "1. Open aistudio.google.com/apikey in a browser.\n2. Sign in with a Google account and create an API key. It is free and needs no card.\n3. In Sokha open the ‘Keys’ tab, paste the key and tap ‘Add key’.\n4. Tap ‘Test’ to check it and pick a model (gemini-2.5-flash or gemini-2.5-flash-lite).\n5. You can add several keys. When a key hits its free rate limit (HTTP 429), Sokha waits and moves to the next key. It never uses a paid provider.",
            "5. Offline mode (no key needed)" to "These work with Android's built-in speech and voice with no internet and no key: open an app by name, back, home, scroll, tap text on screen, read the screen, time and date, flashlight, volume, call by name (needs contacts permission), WhatsApp prefilled, alarm and timer. Everything else needs a Gemini key.",
            "6. Safety" to "• Sokha always asks yes/no on screen before tapping a button that sends, orders, pays, deletes or books.\n• Calls open the dialer with the number filled in; you press the call button. WhatsApp opens the chat with text filled in; you press Send.\n• Banking and payment apps often block accessibility services. Sokha cannot control them — use them yourself.\n• Never say PINs, passwords or OTPs out loud.\n• A STOP notification is always visible during a session.",
            "What Sokha cannot do on a free setup" to "• It cannot answer general questions without a Gemini key or internet.\n• The Gemini free tier has daily and per-minute limits. When all keys are limited you must wait.\n• Accessibility cannot see or control some apps, games, and canvas screens; turn on screenshot mode for empty screens.\n• It cannot place a call, send a message, or pay by itself — you confirm the last step.\n• It does not work in apps that block accessibility.",
            "About" to "Sokha is an original app. The session flow idea comes from Joyride (MIT licence, by fundotinc). No Joyride code was copied. Sokha is not affiliated with Google, OpenAI or Joyride."
        )
    } else {
        listOf(
            "সখা কী?" to "সখা একটি বিনামূল্যের হ্যান্ডস-ফ্রি ভয়েস সহায়ক। বড় মাইক বোতামে (বা কুইক সেটিংস টাইল / হোম স্ক্রিন widget / ভাসমান বাবলে) ট্যাপ করে বাংলা বা ইংরেজিতে বলুন — সখা স্ক্রিন পড়ে ফোন চালিয়ে দেয়। কোনো সাবস্ক্রিপশন বা পেইড অ্যাকাউন্ট লাগে না।",
            "১. সেটআপ" to "অ্যাপ খুলে সেটআপ উইজার্ড শেষ করুন:\n• ‘সখা কন্ট্রোলস’ অ্যাক্সেসিবিলিটি সার্ভিস চালু করুন।\n• মাইক্রোফোন ও নোটিফিকেশনের অনুমতি দিন।\n• নির্দিষ্ট সময়ে অ্যালার্মের অনুমতি দিন (শিডিউল ও রিমাইন্ডারের জন্য)।\n• সখার জন্য ব্যাটারি অপটিমাইজেশন বন্ধ করুন।\n• ঐচ্ছিক: লাল ভাসমান STOP বোতামের জন্য ‘অন্য অ্যাপের উপরে দেখানোর’ অনুমতি, আর ‘মা কে কল করো’র জন্য কন্টাক্ট অনুমতি।\nস্যামসাং ফোনে: Settings → Accessibility → Installed apps → Sokha Controls → উপরের সুইচ চালু করুন।",
            "২. শুরু ও বন্ধ" to "বড় মাইক বোতামে ট্যাপ করে কথা বলা শুরু করুন। প্রতিটি উত্তরের পরে ফোন নিজে থেকেই আবার শোনে। বন্ধ করার উপায়:\n• ‘থামো’ বা ‘stop’ বলুন।\n• অ্যাপের STOP, নোটিফিকেশনের STOP বা লাল ভাসমান STOP বোতামে চাপুন।\n• কুইক সেটিংস টাইলে সেশন চলাকালীন আবার ট্যাপ করুন।\nনির্বাচিত সময় (প্রাথমিকভাবে ১০ মিনিট) শেষ হলে সেশন নিজেই বন্ধ হয়। সময় বাড়াতে ‘+৫ মিনিট’ চাপুন।",
            "৩. কী বলতে পারেন" to "বাংলা: “ইউটিউব খোলো”, “নিচে স্ক্রল করো”, “সেটিংস এ ক্লিক করো”, “লেখো আমি আসছি”, “পিছনে যাও”, “হোমে যাও”, “স্ক্রিন পড়ো”, “কয়টা বাজে”, “আজকের তারিখ”, “টর্চ জ্বালাও”, “ভলিউম কমাও”, “মা কে কল করো”, “মাকে হোয়াটসঅ্যাপে মেসেজ লেখো আমি আসছি”, “সকাল ৭টায় অ্যালার্ম দাও”, “৫ মিনিটের টাইমার দাও”, “থামো”।\nইংরেজি: “Open YouTube”, “Scroll down”, “Tap Settings”, “Type hello”, “Go back”, “Go home”, “Read the screen”, “What time is it”, “What is today's date”, “Flashlight on”, “Volume down”, “Call Maa”, “WhatsApp Maa saying I am coming”, “Set alarm 7:30 am”, “Set a 5 minute timer”, “Stop”।",
            "৪. ফ্রি জেমিনি কী (স্মার্ট কাজ ও প্রশ্নের উত্তর)" to "১. ব্রাউজারে aistudio.google.com/apikey খুলুন।\n২. Google অ্যাকাউন্টে ঢুকে একটি API কী বানান — সম্পূর্ণ ফ্রি, কার্ড লাগে না।\n৩. সখার ‘কী’ ট্যাবে কীটি পেস্ট করে ‘কী যোগ করুন’ চাপুন।\n৪. ‘টেস্ট করুন’ চেপে দেখুন, আর মডেল বাছুন (gemini-2.5-flash বা gemini-2.5-flash-lite)।\n৫. একাধিক কী যোগ করা যায়। একটি কী-র ফ্রি রেট লিমিট (HTTP 429) শেষ হলে সখা অপেক্ষা করে পরের কী-তে যায়। কখনও পেইড সার্ভিস ব্যবহার করে না।",
            "৫. অফলাইন মোড (কী ছাড়া)" to "ইন্টারনেট ও কী ছাড়া Android-এর নিজের ভয়েস দিয়ে এগুলো কাজ করে: নাম ধরে অ্যাপ খোলা, পিছনে যাওয়া, হোম, স্ক্রল, স্ক্রিনের লেখায় ট্যাপ, স্ক্রিন পড়া, সময় ও তারিখ, টর্চ, ভলিউম, নাম ধরে কল (কন্টাক্ট অনুমতি লাগে), হোয়াটসঅ্যাপে লেখা বসানো, অ্যালার্ম ও টাইমার। বাকি সবকিছুর জন্য জেমিনি কী লাগে।",
            "৬. নিরাপত্তা" to "• পাঠানো, অর্ডার, পেমেন্ট, ডিলিট বা বুকিংয়ের বোতাম চাপার আগে সখা সবসময় স্ক্রিনে হ্যাঁ/না জিজ্ঞেস করে।\n• কল করলে ডায়ালারে নাম্বার বসে; কলের সবুজ বোতাম আপনি চাপবেন। হোয়াটসঅ্যাপে চ্যাট খুলে লেখা বসে; ‘Send’ আপনি চাপবেন।\n• ব্যাংকিং ও পেমেন্ট অ্যাপ প্রায়ই অ্যাক্সেসিবিলিটি ব্লক করে — সেখানে সখা কাজ করবে না, নিজে ব্যবহার করুন।\n• পিন, পাসওয়ার্ড বা OTP কখনও জোরে বলবেন না।\n• সেশন চলাকালীন STOP নোটিফিকেশন সবসময় থাকে।",
            "ফ্রি সেটআপে সখা কী করতে পারে না" to "• জেমিনি কী বা ইন্টারনেট ছাড়া সাধারণ প্রশ্নের উত্তর দিতে পারে না।\n• জেমিনি ফ্রি টিয়ারে দিনে ও মিনিটে সীমা আছে। সব কী সীমিত হলে অপেক্ষা করতে হয়।\n• কিছু অ্যাপ, গেম ও ছবির স্ক্রিন অ্যাক্সেসিবিলিটি দেখতে বা চালাতে পারে না; খালি স্ক্রিনের জন্য স্ক্রিনশট মোড চালু করুন।\n• নিজে থেকে কল করা, মেসেজ পাঠানো বা পেমেন্ট করা যায় না — শেষ ধাপ আপনি নিশ্চিত করবেন।\n• অ্যাক্সেসিবিলিটি ব্লক করে এমন অ্যাপে কাজ করে না।",
            "সম্পর্কে" to "সখা একটি মৌলিক অ্যাপ। সেশনের ধারণা Joyride (MIT লাইসেন্স, fundotinc) থেকে নেওয়া; Joyride-এর কোনো কোড কপি করা হয়নি। সখা Google, OpenAI বা Joyride-এর সাথে যুক্ত নয়।"
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = tr(lang, "কীভাবে ব্যবহার করবেন", "How to use Sokha"),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        sections.forEach { (title, body) ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(4.dp))
                    Text(body, fontSize = 13.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Text(
            text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") }) {
            Text(tr(lang, "ফ্রি জেমিনি কী নিন — aistudio.google.com/apikey", "Get a free Gemini key — aistudio.google.com/apikey"))
        }
        Spacer(Modifier.height(12.dp))
    }
}
