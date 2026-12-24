package com.irfan.sokha

import com.irfan.sokha.backup.BackupPolicy
import com.irfan.sokha.instructions.InstructionPolicy
import com.irfan.sokha.instructions.StandingRule
import com.irfan.sokha.memory.MemoryEntry
import com.irfan.sokha.memory.MemoryPolicy
import com.irfan.sokha.memory.SessionSummary
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupPolicyTest {

    @Test
    fun formatVersionIsOne() {
        assertEquals(1, BackupPolicy.FORMAT_VERSION)
    }

    @Test
    fun roundTripPreservesAllFields() {
        val memories = listOf(
            MemoryEntry("m1", "আমার বোনের নাম রিতা", MemoryPolicy.CATEGORY_PERSON, pinned = true,
                createdAtMs = 10, updatedAtMs = 20, topic = "family", project = "home",
                tag = "sister", source = "voice", confidence = 90),
        )
        val sessions = listOf(SessionSummary("s1", "ব্যবহারকারী: hi", 99))
        val instructions = listOf(StandingRule("r1", "সবসময় বাংলায় উত্তর দাও", enabled = true))
        val data = BackupPolicy.BackupData(
            version = BackupPolicy.FORMAT_VERSION,
            accountId = "local",
            createdAtMs = 12345L,
            memories = MemoryPolicy.memoriesToJson(memories),
            sessions = MemoryPolicy.sessionsToJson(sessions),
            instructions = InstructionPolicy.toJson(instructions),
            settings = BackupPolicy.Settings(language = "bn", model = "gemini-2.5-flash", sessionMinutes = 10, lightMode = false, ttsEnabled = true, backgroundWorkEnabled = true),
            agentEnabled = listOf("agent1", "agent2"),
            schedules = "[]",
        )
        val json = BackupPolicy.toJson(data)
        val back = BackupPolicy.fromJson(json)
        assertNotNull(back)
        assertEquals(data.version, back!!.version)
        assertEquals("local", back.accountId)
        assertEquals(12345L, back.createdAtMs)
        assertEquals(MemoryPolicy.memoriesToJson(memories), back.memories)
        assertEquals(MemoryPolicy.sessionsToJson(sessions), back.sessions)
        assertEquals(InstructionPolicy.toJson(instructions), back.instructions)
        assertEquals("bn", back.settings.language)
        assertEquals(listOf("agent1", "agent2"), back.agentEnabled)
        // verify memories survived with tags/confidence/source
        val restoredMemories = MemoryPolicy.memoriesFromJson(back.memories)
        assertEquals(1, restoredMemories.size)
        assertEquals("sister", restoredMemories[0].tag)
        assertEquals(90, restoredMemories[0].confidence)
        assertEquals("voice", restoredMemories[0].source)
        assertEquals("family", restoredMemories[0].topic)
    }

    @Test
    fun fromJsonReturnsNullForBadInput() {
        assertNull(BackupPolicy.fromJson(null))
        assertNull(BackupPolicy.fromJson(""))
        assertNull(BackupPolicy.fromJson("not json"))
        assertNull(BackupPolicy.fromJson("{\"version\":0}"))
    }

    @Test
    fun accountIdDefaultsToLocal() {
        val raw = BackupPolicy.toJson(BackupPolicy.BackupData())
        val back = BackupPolicy.fromJson(raw)
        assertNotNull(back)
        assertEquals("local", back!!.accountId)
    }

    @Test
    fun memoriesSurviveRoundTripThroughBackupContainer() {
        val memories = listOf(
            MemoryEntry("m2", "tagged memory", confidence = 50, source = "agent", tag = "important"),
        )
        val data = BackupPolicy.BackupData(memories = MemoryPolicy.memoriesToJson(memories))
        val back = BackupPolicy.fromJson(BackupPolicy.toJson(data))!!
        val restored = MemoryPolicy.memoriesFromJson(back.memories)
        assertEquals(1, restored.size)
        assertEquals("important", restored[0].tag)
        assertEquals(50, restored[0].confidence)
        assertEquals("agent", restored[0].source)
    }
}
