package com.irfan.sokha

import com.irfan.sokha.task.TaskEntry
import com.irfan.sokha.task.TaskJournal
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskJournalStatusTest {
    @Test
    fun roundTripsStatusAndDuration() {
        val entry = TaskEntry(id = "t1", asked = "কাজ", result = "done", durationMs = 1234, status = "done")
        val json = TaskJournal.tasksToJson(listOf(entry))
        val back = TaskJournal.tasksFromJson(json)
        assertEquals(1, back.size)
        assertEquals("done", back[0].status)
        assertEquals(1234L, back[0].durationMs)
    }
}