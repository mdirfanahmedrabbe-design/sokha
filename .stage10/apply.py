# SokhaEngine.kt changes
path = "app/src/main/java/com/irfan/sokha/assistant/SokhaEngine.kt"
with open(path, "r", encoding="utf-8") as f:
    src = f.read()

# single agent mode
old_single = """                speakThenListen(result.finalAnswer + missingLine)
            }
            return true
        }
        // Team mode."""
new_single = """                speakThenListen(result.finalAnswer + missingLine)
                try { clearLargeTaskContext() } catch (e: Exception) { }
            }
            return true
        }
        // Team mode."""
assert old_single in src, "single not found"
src = src.replace(old_single, new_single, 1)

# team mode
old_team = """                speakThenListen(result.finalAnswer + missingLine)
            }
            return true
        }
        return false"""
new_team = """                speakThenListen(result.finalAnswer + missingLine)
                try { clearLargeTaskContext() } catch (e: Exception) { }
            }
            return true
        }
        return false"""
assert old_team in src, "team not found"
src = src.replace(old_team, new_team, 1)

# runOffline end
old_offline = """        if (gen != generation || !_state.value.sessionActive) return
        speakThenListen(reply)
    }

    private fun offlineNoBrain"""
new_offline = """        if (gen != generation || !_state.value.sessionActive) return
        speakThenListen(reply)
        try { clearLargeTaskContext() } catch (e: Exception) { }
    }

    private fun offlineNoBrain"""
assert old_offline in src, "offline not found"
src = src.replace(old_offline, new_offline, 1)

# runUnknownTask catch block
old_unknown = """        } catch (e: Exception) {
            speakThenListen(tr("কাজটি সম্পন্ন করা যায়নি।", "The task could not be completed."))
        }
    }"""
new_unknown = """        } catch (e: Exception) {
            speakThenListen(tr("কাজটি সম্পন্ন করা যায়নি।", "The task could not be completed."))
        }
        try { clearLargeTaskContext() } catch (e: Exception) { }
    }"""
assert old_unknown in src, "unknown not found"
src = src.replace(old_unknown, new_unknown, 1)

# runGemini end
idx = src.rfind("        speakThenListen(lastSay)\n    }")
assert idx != -1, "gemini end not found"
src = src[:idx] + "        speakThenListen(lastSay)\n        try { clearLargeTaskContext() } catch (e: Exception) { }\n    }" + src[idx + len("        speakThenListen(lastSay)\n    }"):]

with open(path, "w", encoding="utf-8") as f:
    f.write(src)

# Agent.kt change
path2 = "app/src/main/java/com/irfan/sokha/agent/Agent.kt"
with open(path2, "r", encoding="utf-8") as f:
    src2 = f.read()
old2 = """        try { engine?.setLastTeamResult(result) } catch (e: Exception) { }
        return result"""
new2 = """        try { engine?.setLastTeamResult(result) } catch (e: Exception) { }
        try { engine?.clearLargeTaskContext() } catch (e: Exception) { }
        return result"""
assert old2 in src2, "agent not found"
src2 = src2.replace(old2, new2, 1)
with open(path2, "w", encoding="utf-8") as f:
    f.write(src2)

print("Done")
