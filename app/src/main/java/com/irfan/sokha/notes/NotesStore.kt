package com.irfan.sokha.notes

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

class NotesStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_notes.json")
    val changes = MutableStateFlow(0)

    private var loaded = false
    private val items = mutableListOf<Note>()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(NotesPolicy.fromJson(if (file.exists()) file.readText() else null))
    }

    @Synchronized
    fun list(): List<Note> { ensureLoaded(); return items.toList() }
    fun addNote(text: String, tag: String = "", atMs: Long = System.currentTimeMillis()): Note? = add(text, tag, atMs)
    fun listNotes(): List<Note> = list()
    fun searchNotes(query: String): List<Note> = search(query)
    fun deleteById(id: String): Boolean = delete(id)
    fun deleteLastNote(): Boolean = deleteLast()

    @Synchronized
    fun add(text: String, tag: String = "", atMs: Long = System.currentTimeMillis()): Note? {
        val t = text.trim()
        if (t.isEmpty()) return null
        ensureLoaded()
        val id = "n" + System.currentTimeMillis().toString(36) + (items.size % 1000)
        val note = Note(id, t, tag.trim(), atMs)
        items.add(note)
        persist()
        return note
    }

    @Synchronized
    fun search(query: String): List<Note> { ensureLoaded(); return NotesPolicy.search(items, query) }

    @Synchronized
    fun delete(id: String): Boolean {
        ensureLoaded()
        val removed = items.removeAll { it.id == id }
        if (removed) persist()
        return removed
    }

    @Synchronized
    fun deleteLast(): Boolean {
        ensureLoaded()
        if (items.isEmpty()) return false
        items.removeAt(items.lastIndex)
        persist()
        return true
    }

    @Synchronized
    fun replaceAll(notes: List<Note>) {
        ensureLoaded()
        items.clear()
        items.addAll(notes)
        persist()
    }

    @Synchronized
    fun exportJson(): String { ensureLoaded(); return NotesPolicy.toJson(items) }

    @Synchronized
    fun importJson(raw: String?) {
        ensureLoaded()
        items.clear()
        items.addAll(NotesPolicy.fromJson(raw))
        persist()
    }

    private fun persist() {
        try { file.writeText(NotesPolicy.toJson(items)) } catch (e: Exception) { }
        changes.value = changes.value + 1
    }
}

typealias NoteStore = NotesStore