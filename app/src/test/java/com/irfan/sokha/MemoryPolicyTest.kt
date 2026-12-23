package com.irfan.sokha

import com.irfan.sokha.memory.MemoryEntry
import com.irfan.sokha.memory.MemoryPolicy
import com.irfan.sokha.memory.SessionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryPolicyTest {

    @Test
    fun parseRememberHandlesBengaliAndEnglish() {
        assertEquals("আমার বোনের নাম রিতা", MemoryPolicy.parseRemember("মনে রাখো আমার বোনের নাম রিতা"))
        assertEquals("my sister is Rina", MemoryPolicy.parseRemember("Remember that my sister is Rina"))
        assertEquals("আমার প্রিয় রং নীল", MemoryPolicy.parseRemember("মনে রাখো, আমার প্রিয় রং নীল"))
        assertNull(MemoryPolicy.parseRemember("মনে করাও"))
        assertNull(MemoryPolicy.parseRemember("আজ কী তারিখ"))
        assertNull(MemoryPolicy.parseRemember("মনে রাখো"))
    }

    @Test
    fun guessCategoryFindsPeopleAppsAndHabits() {
        assertEquals(MemoryPolicy.CATEGORY_PERSON, MemoryPolicy.guessCategory("আমার বোনের নাম রিতা"))
        assertEquals(MemoryPolicy.CATEGORY_APP, MemoryPolicy.guessCategory("স্টুডিও অ্যাপটা Toonova"))
        assertEquals(MemoryPolicy.CATEGORY_HABIT, MemoryPolicy.guessCategory("প্রতিদিন সকালে হাঁটতে যাই"))
        assertEquals(MemoryPolicy.CATEGORY_GENERAL, MemoryPolicy.guessCategory("আমার প্রিয় রং নীল"))
    }

    @Test
    fun relevancePutsPinnedAndKeywordMatchesFirst() {
        val items = listOf(
            MemoryEntry("1", "আমার বোনের নাম রিতা", MemoryPolicy.CATEGORY_PERSON, pinned = false, updatedAtMs = 1),
            MemoryEntry("2", "আমার প্রিয় রং নীল", MemoryPolicy.CATEGORY_GENERAL, pinned = false, updatedAtMs = 2),
            MemoryEntry("3", "প্রতিদিন সকালে হাঁটতে যাই", MemoryPolicy.CATEGORY_HABIT, pinned = true, updatedAtMs = 3),
        )
        val lines = MemoryPolicy.promptLines(items, "আমার বোনের নাম কী", lightMode = true)
        assertTrue(lines.any { it.contains("রিতা") })
        assertTrue(lines.any { it.contains("হাঁটতে") })
        assertFalse(lines.any { it.contains("নীল") })
        // Pinned comes first.
        assertEquals("প্রতিদিন সকালে হাঁটতে যাই", lines.first())
    }

    @Test
    fun relevanceWorksForEnglishQueries() {
        val items = listOf(
            MemoryEntry("1", "My sister's name is Rita", pinned = false, updatedAtMs = 1),
            MemoryEntry("2", "My favourite colour is blue", pinned = false, updatedAtMs = 2),
        )
        val lines = MemoryPolicy.promptLines(items, "what is my sister name", lightMode = false)
        assertTrue(lines.any { it.contains("Rita") })
        assertFalse(lines.any { it.contains("blue") })
    }

    @Test
    fun promptLinesStayWithinLightModeLimit() {
        val many = (1..40).map {
            MemoryEntry("id$it", "বোনের নাম রিতা নম্বর $it " + "ক".repeat(80), pinned = true, updatedAtMs = it.toLong())
        }
        val lines = MemoryPolicy.promptLines(many, "বোনের নাম", lightMode = true)
        val total = lines.sumOf { it.length }
        assertTrue("Expected <= 800 chars, got $total", total <= MemoryPolicy.LIGHT_PROMPT_MEMORY_CHARS)
        assertTrue(lines.size < many.size)
    }

    @Test
    fun promptLinesEmptyWhenNothingRelevant() {
        val items = listOf(MemoryEntry("1", "আমার প্রিয় রং নীল", updatedAtMs = 1))
        assertTrue(MemoryPolicy.promptLines(items, "আজ আবহাওয়া কেমন", lightMode = true).isEmpty())
    }

    @Test
    fun trimMemoriesKeepsCountAndPinnedItems() {
        val items = (1..260).map { i ->
            MemoryEntry(
                id = "m$i",
                text = "মেমরি নম্বর $i " + "খ".repeat(40),
                pinned = i == 1,
                updatedAtMs = i.toLong(),
            )
        }
        val trimmed = MemoryPolicy.trimMemories(items)
        assertEquals(MemoryPolicy.MAX_MEMORIES, trimmed.size)
        assertTrue(trimmed.any { it.pinned })
        assertTrue(trimmed.all { it.text.length <= MemoryPolicy.MAX_MEMORY_CHARS })
        val totalChars = trimmed.sumOf { it.text.length }
        assertTrue(totalChars <= MemoryPolicy.MAX_MEMORY_STORE_CHARS)
    }

    @Test
    fun trimSessionsKeepsLast50() {
        val sessions = (1..70).map { SessionSummary("s$it", "সেশন $it", it.toLong()) }
        val trimmed = MemoryPolicy.trimSessions(sessions)
        assertEquals(MemoryPolicy.MAX_SESSIONS, trimmed.size)
        assertEquals("সেশন 21", trimmed.first().text)
        assertEquals("সেশন 70", trimmed.last().text)
    }

    @Test
    fun sessionSummaryIsCapped() {
        val summary = MemoryPolicy.buildSessionSummary(
            listOf("ইউটিউব খোলো", "গান বাজাও " + "গ".repeat(400)),
            "বাজাচ্ছি " + "উ".repeat(400),
        )
        assertTrue(summary.length <= MemoryPolicy.MAX_SESSION_CHARS)
        assertTrue(summary.contains("ইউটিউব খোলো"))
    }

    @Test
    fun jsonRoundTripKeepsMemoriesAndSessions() {
        val items = listOf(
            MemoryEntry("m1", "আমার বোনের নাম রিতা", MemoryPolicy.CATEGORY_PERSON, pinned = true, createdAtMs = 10, updatedAtMs = 20),
            MemoryEntry("m2", "প্রতিদিন সকালে হাঁটতে যাই", MemoryPolicy.CATEGORY_HABIT, pinned = false, createdAtMs = 30, updatedAtMs = 40),
        )
        val back = MemoryPolicy.memoriesFromJson(MemoryPolicy.memoriesToJson(items))
        assertEquals(items, back)

        val sessions = listOf(SessionSummary("s1", "ব্যবহারকারী: সময় কত | সখা: ১০টা", 99))
        assertEquals(sessions, MemoryPolicy.sessionsFromJson(MemoryPolicy.sessionsToJson(sessions)))
        assertTrue(MemoryPolicy.memoriesFromJson("not json").isEmpty())
        assertNotNull(MemoryPolicy.memoriesFromJson(MemoryPolicy.memoriesToJson(items)).firstOrNull())
    }
}
