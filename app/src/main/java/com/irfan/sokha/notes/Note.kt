package com.irfan.sokha.notes

data class Note(
    val id: String,
    val text: String,
    val tag: String = "",
    val atMs: Long = System.currentTimeMillis(),
)

typealias NoteEntry = Note