package com.irfan.sokha.storage

/**
 * Single source of truth for what is deletable (chat history) vs permanent
 * (memory, standing instructions, vault, settings, agents, lessons).
 * Delete paths must only ever touch the deletable set.
 */
object StoragePolicy {
    val DELETABLE = setOf("chat_history", "chat_turns", "session_summaries_transient")
    val PERMANENT = setOf("memory", "standing_instructions", "vault", "settings", "agents", "lessons", "schedules", "expenses", "notes")

    fun isDeletable(storeName: String): Boolean = storeName in DELETABLE
    fun isPermanent(storeName: String): Boolean = storeName in PERMANENT

    /** Returns true if a delete path is allowed to touch the given store. */
    fun deleteAllowed(storeName: String): Boolean = isDeletable(storeName)
}
