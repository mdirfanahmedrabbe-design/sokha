import pathlib

p = pathlib.Path("app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt")
src = p.read_text()

# Edit 1: Dashboard line - add background work state
old1 = '''                    "ড্যাশবোর্ড: দক্ষতা ${skillStore.list().size}, কাজ ${taskJournal.list().size}, মেমরি ${memoryStore.items().size}, টুল ${customToolStore.list().size}, অটোমেশন ${automationStore.list().size}, এজেন্ট ${AgentCatalog.count()}। শেষ কাজ: $lastStatus (${lastTask?.durationMs ?: 0}ms)। সীমা: ফোনে একসাথে 2-3টি এজেন্ট চলে, 1000টি অন কল।",'''
new1 = '''                    "ড্যাশবোর্ড: দক্ষতা ${skillStore.list().size}, কাজ ${taskJournal.list().size}, মেমরি ${memoryStore.items().size}, টুল ${customToolStore.list().size}, অটোমেশন ${automationStore.list().size}, এজেন্ট ${AgentCatalog.count()}। শেষ কাজ: $lastStatus (${lastTask?.durationMs ?: 0}ms)। ব্যাকগ্রাউন্ড: ${if (prefs.backgroundWorkEnabled) "চালু" else "বন্ধ"}। সীমা: ফোনে একসাথে 2-3টি এজেন্ট চলে, 1000টি অন কল।",'''
assert old1 in src, "old1 not found"
src = src.replace(old1, new1)

old1b = '''                     "Dashboard: skills ${skillStore.list().size}, tasks ${taskJournal.list().size}, memories ${memoryStore.items().size}, tools ${customToolStore.list().size}, automations ${automationStore.list().size}, agents ${AgentCatalog.count()}. Last task: $lastStatus (${lastTask?.durationMs ?: 0}ms). Limit: phone runs 2-3 agents at once, 1000 on call."'''
new1b = '''                     "Dashboard: skills ${skillStore.list().size}, tasks ${taskJournal.list().size}, memories ${memoryStore.items().size}, tools ${customToolStore.list().size}, automations ${automationStore.list().size}, agents ${AgentCatalog.count()}. Last task: $lastStatus (${lastTask?.durationMs ?: 0}ms). Background: ${if (prefs.backgroundWorkEnabled) "on" else "off"}. Limit: phone runs 2-3 agents at once, 1000 on call."'''
assert old1b in src, "old1b not found"
src = src.replace(old1b, new1b)

# Edit 2: Help command in handleStage7
old2 = '''    private fun handleStage7(text: String, gen: Long): Boolean {
        val n = OfflineCommandParser.normalize(text)
        val lower = text.lowercase()'''
new2 = '''    private fun handleStage7(text: String, gen: Long): Boolean {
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
        }'''
assert old2 in src, "old2 not found"
src = src.replace(old2, new2)

p.write_text(src)
print("Done")