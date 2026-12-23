package com.irfan.sokha.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.apps.AppTriggerPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledApp(val label: String, val packageName: String)

@Composable
fun AppsScreen(engine: SokhaEngine, lang: String, resumeTick: Int) {
    val context = LocalContext.current
    val store = engine.appTriggerStore
    val tick by store.changes.collectAsState()
    val apps = remember(tick) { store.items() }

    // Lazy loading: installed apps are read only when this screen is opened.
    var installed by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var appFilter by remember { mutableStateOf("") }
    LaunchedEffect(resumeTick) {
        val loaded = try {
            withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val launcher = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
                val res = try { pm.queryIntentActivities(launcher, 0) } catch (e: Exception) { emptyList() }
                res.map { ri ->
                    InstalledApp(
                        label = try { ri.loadLabel(pm).toString() } catch (e: Exception) { ri.activityInfo.packageName },
                        packageName = ri.activityInfo.packageName,
                    )
                }.filter { it.label.isNotBlank() }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
            }
        } catch (e: Exception) {
            emptyList()
        }
        installed = loaded
        loading = false
    }

    var selectedPackage by remember { mutableStateOf("") }
    var selectedLabel by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val filtered = remember(installed, appFilter, selectedPackage) {
        val q = appFilter.trim().lowercase()
        val list = if (q.isEmpty()) installed else installed.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        // Keep the selected app visible even when it does not match the filter.
        if (selectedPackage.isNotBlank() && list.none { it.packageName == selectedPackage }) {
            installed.firstOrNull { it.packageName == selectedPackage }?.let { listOf(it) + list } ?: list
        } else list
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = tr(lang, "অ্যাপ", "Apps"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = tr(
                        lang,
                        "সোশ্যাল অ্যাপ অটোমেশন সতর্কতা: ফেসবুক, মেসেঞ্জার, হোয়াটসঅ্যাপ, ইনস্টাগ্রাম, ইউটিউব, টিকটক, টেলিগ্রাম, এক্স — এগুলোতে স্বয়ংক্রিয়ভাবে পোস্ট, কমেন্ট, মেসেজ বা ফলো করলে অ্যাপ অ্যাকাউন্ট সীমাবদ্ধ (restrict/ban) করতে পারে। সখা পোস্ট, কমেন্ট, শেয়ার, পাঠানো বা ফলো করার আগে সবসময় আপনাকে জিজ্ঞেস করবে। সখা কখনও পাসওয়ার্ড বা লগইন দেখে না, রাখে না, আর পাসওয়ার্ডের ঘরে কিছু লিখতেও দেয় না।",
                        "Social app automation warning: Facebook, Messenger, WhatsApp, Instagram, YouTube, TikTok, Telegram and X can restrict or ban accounts for automated posting, commenting, messaging or following. Sokha always asks you before posting, commenting, sharing, sending or following. Sokha never sees, stores or types passwords or logins.",
                    ),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = tr(lang, "কীভাবে নতুন অ্যাপ যোগ করবেন", "How to add a new app"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = tr(
                            lang,
                            "১. নিচের তালিকা থেকে ইনস্টল করা অ্যাপ বেছে নিন (যেমন Toonova)।\n২. একটি ডাকনাম লিখুন (যেমন “স্টুডিও”)।\n৩. চাইলে ধাপ লিখুন — প্রতিটি লাইনে একটি: tap:Search, type:গান, wait:1500, scroll:down, back, home।\n৪. যোগ করুন। এরপর “স্টুডিও খোলো” বললেই সখা অ্যাপটি খুলবে ও ধাপগুলো চালাবে। অ্যাপ আপডেট ছাড়াই নতুন অ্যাপ ভয়েসে চলবে।\n\nপাসওয়ার্ড বা লগইন কখনও সংরক্ষণ করা হয় না।",
                            "1. Pick an installed app from the list below (for example Toonova).\n2. Type a trigger name (for example “স্টুডিও”).\n3. Optionally add steps, one per line: tap:Search, type:song, wait:1500, scroll:down, back, home.\n4. Tap Add. Then say “স্টুডিও খোলো” and Sokha opens the app and runs the steps. New apps work by voice without an app update.\n\nPasswords and logins are never stored.",
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        item {
            Text(
                text = tr(lang, "দ্রুত টেমপ্লেট (সোশ্যাল অ্যাপ)", "Quick templates (social apps)"),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AppTriggerPolicy.TEMPLATES.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        for (tpl in pair) {
                            OutlinedButton(
                                onClick = {
                                    store.add(tpl.trigger, tpl.packageName, tpl.appLabel, tpl.steps)
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "+ " + (if (lang == "en") tpl.titleEn else tpl.titleBn),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                        if (pair.size == 1) {
                            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.weight(1f), shape = RoundedCornerShape(50)) {
                                Text("", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = tr(lang, "নিজের অ্যাপ যোগ করুন", "Add your own app"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        label = { Text(tr(lang, "ইনস্টল করা অ্যাপ খুঁজুন", "Search installed apps")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    if (loading) {
                        Text(
                            text = tr(lang, "অ্যাপের তালিকা লোড হচ্ছে…", "Loading installed apps…"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp).padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val shown = filtered.take(30)
                            if (shown.isEmpty()) {
                                Text(
                                    text = tr(lang, "কোনো অ্যাপ পাওয়া যায়নি।", "No app found."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                )
                            }
                            shown.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (a in pair) {
                                        FilterChip(
                                            selected = selectedPackage == a.packageName,
                                            onClick = {
                                                selectedPackage = a.packageName
                                                selectedLabel = a.label
                                                if (trigger.isBlank()) trigger = a.label
                                            },
                                            label = { Text(a.label, fontSize = 12.sp, maxLines = 1) },
                                        )
                                    }
                                }
                            }
                            if (filtered.size > 30) {
                                Text(
                                    text = tr(lang, "আরও আছে — নাম লিখে খুঁজুন।", "More apps — type a name to search."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (selectedPackage.isBlank()) tr(lang, "কোনো অ্যাপ বাছাই করা হয়নি।", "No app selected.")
                        else tr(lang, "বাছাই: $selectedLabel ($selectedPackage)", "Selected: $selectedLabel ($selectedPackage)"),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    OutlinedTextField(
                        value = trigger,
                        onValueChange = { trigger = it },
                        label = { Text(tr(lang, "ডাকনাম (যেমন: স্টুডিও)", "Trigger name (e.g. স্টুডিও)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = { Text(tr(lang, "ধাপ (ঐচ্ছিক) — প্রতি লাইনে একটি", "Steps (optional) — one per line")) },
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                    if (error.isNotBlank()) {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Button(
                        onClick = {
                            if (selectedPackage.isBlank() || trigger.isBlank()) {
                                error = tr(lang, "একটি অ্যাপ বাছাই করুন এবং ডাকনাম লিখুন।", "Pick an app and type a trigger name.")
                            } else {
                                val steps = stepsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                                store.add(trigger, selectedPackage, selectedLabel, steps)
                                trigger = ""
                                stepsText = ""
                                appFilter = ""
                                error = ""
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text(tr(lang, "অ্যাপ যোগ করুন", "Add app")) }
                }
            }
        }
        item {
            Text(
                text = tr(lang, "আমার অ্যাপ (${apps.size})", "My apps (${apps.size})"),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (apps.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "এখনও কোনো অ্যাপ যোগ করা হয়নি। উপরের টেমপ্লেট বা তালিকা থেকে যোগ করুন।", "No apps added yet. Add one from the templates or the list above."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(apps, key = { it.id }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "“${app.trigger}” → ${app.appLabel}",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = app.packageName,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                            )
                            if (app.steps.isNotEmpty()) {
                                Text(
                                    text = tr(lang, "ধাপ: ", "Steps: ") + app.steps.joinToString(" · "),
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        TextButton(onClick = { store.delete(app.id) }) {
                            Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
