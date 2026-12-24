import pathlib

# SokhaEngine.kt: add import
p = pathlib.Path("app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt")
src = p.read_text()
old_imp = "import com.irfan.sokha.task.UnknownTaskPipeline\nimport com.irfan.sokha.task.GeminiUnknownTaskGateway"
new_imp = "import com.irfan.sokha.task.UnknownTaskPipeline\nimport com.irfan.sokha.task.UpdateChecker\nimport com.irfan.sokha.task.GeminiUnknownTaskGateway"
assert old_imp in src, "imp not found"
src = src.replace(old_imp, new_imp)

old_cmd = '''                speakThenListen(reply)
            }
            return true
        }
        // Audit.'''
new_cmd = '''                speakThenListen(reply)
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
        // Audit.'''
assert old_cmd in src, "cmd not found"
src = src.replace(old_cmd, new_cmd)
p.write_text(src)
print("SokhaEngine done")

# HelpScreen.kt
hs = pathlib.Path("app/src/main/java/com/irfan/sokha/ui/HelpScreen.kt")
h = hs.read_text()
h = h.replace(
    "import androidx.compose.ui.unit.sp\n\n@Composable",
    "import androidx.compose.ui.unit.sp\nimport com.irfan.sokha.BuildConfig\n\n@Composable",
)
h = h.replace(
    "        TextButton(onClick = { uriHandler.openUri(\"https://aistudio.google.com/apikey\") }) {",
    "        Text(\n            text = \"v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})\",\n            fontSize = 12.sp,\n            color = MaterialTheme.colorScheme.onSurfaceVariant,\n        )\n        TextButton(onClick = { uriHandler.openUri(\"https://aistudio.google.com/apikey\") }) {",
)
hs.write_text(h)
print("HelpScreen done")

# SettingsScreen.kt
ss = pathlib.Path("app/src/main/java/com/irfan/sokha/ui/SettingsScreen.kt")
s = ss.read_text()
s = s.replace(
    "import com.irfan.sokha.assistant.SokhaEngine",
    "import com.irfan.sokha.BuildConfig\nimport com.irfan.sokha.assistant.SokhaEngine",
)
old_vs = '''        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(14.dp)) {
                Text(tr(lang, "গলা (TTS) পরীক্ষা", "Voice (TTS) test"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)'''
new_vs = '''        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
                Text(tr(lang, "গলা (TTS) পরীক্ষা", "Voice (TTS) test"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)'''
assert old_vs in s, "vs not found"
s = s.replace(old_vs, new_vs)
ss.write_text(s)
print("SettingsScreen done")

# README append
readme = pathlib.Path("README.md")
r = readme.read_text()
if "## আপডেট কীভাবে কাজ করে" not in r:
    r = r.rstrip() + "\n\n## আপডেট কীভাবে কাজ করে\n\n- একবার ইনস্টল করলে পরের APK সরাসরি উপরে ইনস্টল হয়, ডেটা থাকে।\n- প্রথম ফিক্সড-কী বিল্ডে একবার আনইনস্টল লাগতে পারে, কারণ আগের APK র্যান্ডম ডিবাগ কী দিয়ে সাইন করা ছিল।\n- ci/upload-keystore.b64 ও ci/keystore.properties রিপোতে কমিট করা আছে (ব্যক্তিগত ফ্রি অ্যাপ)। এই কী কখনও রোটেট করবেন না — রোটেট করলে সব ব্যবহারকারীকে একবার আনইনস্টল করতে হবে।\n"
    readme.write_text(r)
print("README done")
print("ALL DONE")
