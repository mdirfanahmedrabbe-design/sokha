package com.irfan.sokha.expense

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

class ExpenseStore(context: Context) {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "sokha_expenses.json")
    val changes = MutableStateFlow(0)

    private var loaded = false
    private val items = mutableListOf<Expense>()

    @Synchronized
    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        items.clear()
        items.addAll(ExpensePolicy.fromJson(if (file.exists()) file.readText() else null))
    }

    @Synchronized
    fun list(): List<Expense> { ensureLoaded(); return items.toList() }

    @Synchronized
    fun recent(n: Int = 20): List<Expense> { ensureLoaded(); return items.takeLast(n).reversed() }
    fun addExpense(amount: Int, category: String = ExpensePolicy.DEFAULT_CATEGORY, note: String = "", atMs: Long = System.currentTimeMillis()): Expense? = add(amount, category, note, atMs)
    fun listRecent(n: Int = 20): List<Expense> = recent(n)
    fun totalToday(nowMs: Long = System.currentTimeMillis()): Int = todayTotal(nowMs)
    fun totalWeek(nowMs: Long = System.currentTimeMillis()): Int = weekTotal(nowMs)
    fun totalMonth(nowMs: Long = System.currentTimeMillis()): Int = monthTotal(nowMs)
    fun deleteById(id: String): Boolean = delete(id)
    fun deleteLastExpense(): Boolean = deleteLast()

    @Synchronized
    fun add(amount: Int, category: String = ExpensePolicy.DEFAULT_CATEGORY, note: String = "", atMs: Long = System.currentTimeMillis()): Expense? {
        if (amount <= 0) return null
        ensureLoaded()
        val cat = if (category.isBlank()) ExpensePolicy.DEFAULT_CATEGORY else category
        val id = "e" + System.currentTimeMillis().toString(36) + (items.size % 1000)
        val e = Expense(id, amount, cat, note.trim(), atMs)
        items.add(e)
        persist()
        return e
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
    fun delete(id: String): Boolean {
        ensureLoaded()
        val removed = items.removeAll { it.id == id }
        if (removed) persist()
        return removed
    }

    @Synchronized
    fun clear() {
        ensureLoaded()
        items.clear()
        persist()
    }

    @Synchronized
    fun replaceAll(expenses: List<Expense>) {
        ensureLoaded()
        items.clear()
        items.addAll(expenses)
        persist()
    }

    @Synchronized
    fun exportJson(): String { ensureLoaded(); return ExpensePolicy.toJson(items) }

    @Synchronized
    fun importJson(raw: String?) {
        ensureLoaded()
        items.clear()
        items.addAll(ExpensePolicy.fromJson(raw))
        persist()
    }

    @Synchronized
    fun exportCsvToDownloads(): File? {
        ensureLoaded()
        return try {
            val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "Sokha")
            dir.mkdirs()
            val f = java.io.File(dir, "expenses.csv")
            f.writeText(ExpensePolicy.toCsv(items))
            f
        } catch (e: Exception) { null }
    }

    private fun persist() {
        try { file.writeText(ExpensePolicy.toJson(items)) } catch (e: Exception) { }
        changes.value = changes.value + 1
    }

    fun todayTotal(nowMs: Long = System.currentTimeMillis()): Int = ExpensePolicy.todayTotal(list(), nowMs)
    fun weekTotal(nowMs: Long = System.currentTimeMillis()): Int = ExpensePolicy.weekTotal(list(), nowMs)
    fun monthTotal(nowMs: Long = System.currentTimeMillis()): Int = ExpensePolicy.monthTotal(list(), nowMs)
    fun categoryTotals(nowMs: Long? = null): Map<String, Int> = ExpensePolicy.categoryTotals(list(), nowMs)
}