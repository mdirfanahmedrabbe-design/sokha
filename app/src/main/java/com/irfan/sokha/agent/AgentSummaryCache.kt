package com.irfan.sokha.agent

/**
 * A small LRU cache for agent run summaries.
 *
 * Keeps at most [capacity] entries; when full the least-recently-used
 * entry is evicted. Thread-safe for concurrent access.
 */
class AgentSummaryCache(private val capacity: Int = DEFAULT_CAPACITY) {

    private val map = LinkedHashMap<String, String>(capacity.coerceAtLeast(1), 0.75f, true)

    @Synchronized
    fun put(key: String, value: String) {
        if (key.isBlank()) return
        map[key] = value
        while (map.size > capacity) {
            val eldest = map.entries.iterator().next()
            map.remove(eldest.key)
        }
    }

    @Synchronized
    fun get(key: String): String? = map[key]

    @Synchronized
    fun contains(key: String): Boolean = map.containsKey(key)

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun clear() = map.clear()

    @Synchronized
    fun keys(): List<String> = map.keys.toList()

    companion object {
        const val DEFAULT_CAPACITY = 40
    }
}