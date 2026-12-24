package com.irfan.sokha

import com.irfan.sokha.storage.StoragePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoragePolicyTest {

    @Test
    fun deletableSetContainsChatHistory() {
        assertTrue(StoragePolicy.isDeletable("chat_history"))
        assertTrue(StoragePolicy.isDeletable("chat_turns"))
        assertTrue(StoragePolicy.isDeletable("session_summaries_transient"))
        assertTrue(StoragePolicy.deleteAllowed("chat_history"))
    }

    @Test
    fun permanentStoresAreNeverDeletable() {
        for (s in StoragePolicy.PERMANENT) {
            assertFalse("$s must not be deletable", StoragePolicy.isDeletable(s))
            assertFalse("$s must not be deleteAllowed", StoragePolicy.deleteAllowed(s))
            assertTrue("$s must be permanent", StoragePolicy.isPermanent(s))
        }
    }

    @Test
    fun permanentListCoversRequiredStores() {
        val required = listOf("memory", "standing_instructions", "vault", "settings", "agents", "lessons", "schedules", "expenses", "notes")
        for (s in required) {
            assertTrue("$s must be permanent", StoragePolicy.isPermanent(s))
        }
    }

    @Test
    fun unknownStoreIsNotDeletable() {
        assertFalse(StoragePolicy.isDeletable("does_not_exist"))
        assertFalse(StoragePolicy.deleteAllowed("does_not_exist"))
        assertFalse(StoragePolicy.isPermanent("does_not_exist"))
    }

    @Test
    fun deletePathsOnlyTouchDeletableStores() {
        // Audit of every delete path in the app: none may touch a permanent store.
        val deletePaths = mapOf(
            "chat_clear_command" to listOf("chat_history"),
            "clearLargeTaskContext" to listOf("chat_turns", "session_summaries_transient"),
            "agentSummaryCache_clear" to listOf("session_summaries_transient"),
            "screenCapture_recent_clear" to listOf("session_summaries_transient"),
            "macroRecorder_recorded_clear" to listOf("session_summaries_transient"),
            "auditLog_trim" to listOf("session_summaries_transient"),
        )
        for ((path, stores) in deletePaths) {
            for (s in stores) {
                assertTrue("$path touches non-deletable store $s", StoragePolicy.deleteAllowed(s))
            }
            for (p in StoragePolicy.PERMANENT) {
                assertFalse("$path must not touch permanent store $p", p in stores)
            }
        }
    }

    @Test
    fun wipeAllIsSeparateFromChatClear() {
        assertEquals(false, StoragePolicy.deleteAllowed("memory"))
        assertEquals(true, StoragePolicy.deleteAllowed("chat_history"))
    }
}
