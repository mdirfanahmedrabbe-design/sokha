package com.irfan.sokha.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irfan.sokha.ai.ApiKey
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.data.SokhaPrefs

@Composable
fun KeysScreen(engine: SokhaEngine, lang: String) {
    val prefs = engine.prefs
    val tick by prefs.changes.collectAsState()
    val keys by prefs.keysFlow.collectAsState()
    val uriHandler = LocalUriHandler.current

    var newKey by remember { mutableStateOf("") }
    var newLabel by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf<String?>(null) }
    var testResults by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = tr(lang, "জেমিনি কী (সম্পূর্ণ ফ্রি)", "Gemini keys (fully free)"),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        text = tr(
                            lang,
                            "Google AI Studio থেকে বিনামূল্যে API কী নিন — কার্ড বা সাবস্ক্রিপশন লাগে না। কী শুধু এই ফোনে জমা থাকে। একাধিক কী যোগ করুন; একটি কী-র রেট লিমিট শেষ হলে সখা নিজেই পরের কী-তে চলে যায়। কখনও কোনো পেইড সার্ভিসে যায় না।",
                            "Get a free API key from Google AI Studio — no card or subscription. Keys stay on this phone only. Add several keys; when one hits its rate limit, Sokha rotates to the next one by itself. It never switches to a paid service."
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = { uriHandler.openUri("https://aistudio.google.com/apikey") }) {
                        Text("aistudio.google.com/apikey")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp)) {
                    Text(tr(lang, "নতুন কী যোগ করুন", "Add a new key"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newKey,
                        onValueChange = { newKey = it; addError = "" },
                        label = { Text(tr(lang, "API কী (AIza…)", "API key (AIza…)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text(tr(lang, "নাম (ঐচ্ছিক)", "Label (optional)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (addError.isNotBlank()) {
                        Text(addError, color = MaterialTheme.colorScheme.error, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val ok = engine.addKey(newKey, newLabel)
                            if (ok) {
                                newKey = ""
                                newLabel = ""
                                addError = ""
                            } else {
                                addError = tr(lang, "কীটি ঠিক নেই বা আগেই যোগ করা আছে।", "The key is not valid or is already added.")
                            }
                        },
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(tr(lang, "কী যোগ করুন", "Add key"))
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp)) {
                    Text(tr(lang, "মডেল", "Model"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                    SokhaPrefs.MODELS.forEach { model ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { prefs.model = model }.padding(vertical = 2.dp),
                        ) {
                            RadioButton(selected = prefs.model == model, onClick = { prefs.model = model })
                            Text(
                                text = model + if (model == SokhaPrefs.DEFAULT_MODEL) tr(lang, "  (প্রস্তাবিত)", "  (recommended)") else "",
                                fontSize = 14.sp,
                            )
                        }
                    }
                    Text(
                        text = tr(lang, "ফ্রি টিয়ারে প্রতিটি মডেলের আলাদা দৈনিক সীমা থাকে।", "Each model has its own daily free tier limit."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        if (keys.isEmpty()) {
            item {
                Text(
                    text = tr(lang, "এখনও কোনো কী নেই — অ্যাপটি অফলাইন মোডে চলবে।", "No keys yet — the app runs in offline mode."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
        }
        items(keys, key = { it.id }) { key ->
            KeyCard(
                key = key,
                index = keys.indexOf(key) + 1,
                selected = prefs.currentKeyId == key.id,
                testing = testing == key.id,
                testResult = testResults[key.id],
                lang = lang,
                onSelect = { engine.selectKey(key.id) },
                onTest = {
                    testing = key.id
                    testResults = testResults - key.id
                    engine.testKey(key.id) { msg ->
                        testing = null
                        testResults = testResults + (key.id to msg)
                    }
                },
                onEnabled = { engine.setKeyEnabled(key.id, it) },
                onDelete = {
                    testResults = testResults - key.id
                    engine.removeKey(key.id)
                },
            )
        }
        item {
            Text(
                text = tr(
                    lang,
                    "আপনার কী ও কথা কোথাও পাঠানো হয় না, শুধু Google Gemini API-তে যায়। কী মুছে ফেললে সেটি ফোন থেকেই সরে যায়।",
                    "Your keys and speech are not sent anywhere except the Google Gemini API. Removing a key deletes it from the phone."
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun KeyCard(
    key: ApiKey,
    index: Int,
    selected: Boolean,
    testing: Boolean,
    testResult: String?,
    lang: String,
    onSelect: () -> Unit,
    onTest: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val left = ((key.cooldownUntilMs - now) / 1000).coerceAtLeast(0)
    val statusText = when (key.status) {
        "ok" -> tr(lang, "কাজ করছে", "Working")
        "rate_limited" -> tr(lang, "রেট লিমিট — প্রায় $left সেকেন্ড বাকি", "Rate limited — about $left s left")
        "invalid" -> tr(lang, "কাজ করছে না", "Not working")
        else -> tr(lang, "এখনও টেস্ট করা হয়নি", "Not tested yet")
    }
    val statusColor = when (key.status) {
        "ok" -> MaterialTheme.colorScheme.primary
        "invalid" -> MaterialTheme.colorScheme.error
        "rate_limited" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val masked = if (key.key.length <= 10) "••••••" else key.key.take(6) + "…" + key.key.takeLast(4)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        modifier = Modifier.fillMaxWidth().clickable { onSelect() },
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = key.label.ifBlank { tr(lang, "কী $index", "Key $index") },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        )
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = tr(lang, "সক্রিয়", "Active"),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = masked,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = if (key.enabled) statusText else tr(lang, "বন্ধ রাখা হয়েছে", "Turned off"),
                        color = if (key.enabled) statusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                Switch(checked = key.enabled, onCheckedChange = onEnabled)
            }
            if (testResult != null) {
                Text(testResult, color = MaterialTheme.colorScheme.secondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTest, enabled = !testing) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(tr(lang, "টেস্ট করুন", "Test"))
                }
                TextButton(onClick = onSelect, enabled = !selected) {
                    Text(tr(lang, "সক্রিয় করুন", "Use this key"))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) {
                    Text(tr(lang, "মুছুন", "Delete"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
