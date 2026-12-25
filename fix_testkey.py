path = "app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt"
with open(path, "r", encoding="utf-8") as f:
    content = f.read()
old1 = '''            } catch (e: Exception) {
                -1 to ""
            }
            val msg = when {'''
new1 = '''            } catch (e: Exception) {
                -1 to ""
            }
            val models = try { withContext(Dispatchers.IO) { GeminiClient.listModels(k.key) } } catch (e: Exception) { emptyList() }
            val chosen = models.firstOrNull().orEmpty()
            val msg = when {'''
if old1 in content:
    content = content.replace(old1, new1, 1)
old2 = '''                res.first == 200 -> {
                    prefs.keys = KeyRotation.markOk(prefs.keys, id)
                    tr("works", "Works")'''
# The Bengali text is in the actual file; use a simpler match
old2 = '''                res.first == 200 -> {
                    prefs.keys = KeyRotation.markOk(prefs.keys, id)
'''
new2 = '''                res.first == 200 -> {
                    prefs.keys = KeyRotation.markOk(prefs.keys, id)
                    prefs.keys = prefs.keys.map {
                        if (it.id == id) it.copy(models = models.ifEmpty { it.models }, model = if (chosen.isNotBlank()) chosen else it.model, status = "ok") else it
                    }
'''
if old2 in content:
    content = content.replace(old2, new2, 1)
with open(path, "w", encoding="utf-8") as f:
    f.write(content)
print("patched testKey")
