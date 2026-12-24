package com.irfan.sokha.expense

import org.json.JSONArray
import org.json.JSONObject

object ExpensePolicy {
    val CATEGORIES = listOf("খাবার", "যাতায়াত", "বিল", "ওষুধ", "কেনাকাটা", "অন্যান্য")
    const val DEFAULT_CATEGORY = "অন্যান্য"

    data class ParsedExpense(val amount: Int, val category: String, val note: String = "")

    fun parseAmount(text: String): Int? {
        val m = Regex("(\\d+)").find(text) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    fun parseCategory(text: String): String {
        val n = text.lowercase()
        for (c in CATEGORIES) {
            if (n.contains(c.lowercase())) return c
        }
        if (n.contains("food") || n.contains("lunch") || n.contains("dinner")) return "খাবার"
        if (n.contains("transport") || n.contains("bus") || n.contains("rickshaw")) return "যাতায়াত"
        if (n.contains("bill") || n.contains("electric") || n.contains("gas")) return "বিল"
        if (n.contains("medicine") || n.contains("doctor")) return "ওষুধ"
        if (n.contains("shopping") || n.contains("buy")) return "কেনাকাটা"
        return DEFAULT_CATEGORY
    }

    fun parseExpense(text: String): ParsedExpense? {
        val amount = parseAmount(text) ?: return null
        val category = parseCategory(text)
        var note = text
        note = note.replace(Regex("\\d+"), "").trim()
        for (c in CATEGORIES) note = note.replace(c, "", ignoreCase = true)
        note = note.replace(Regex("(টাকা|খরচ|যোগ\\s*করো|যোগ\\s*কর|add|expense)", RegexOption.IGNORE_CASE), "").trim()
        note = note.replace(Regex("\\s+"), " ").trim()
        return ParsedExpense(amount, category, note)
    }

    fun isExpenseCommand(text: String): Boolean {
        val n = text.lowercase()
        return n.contains("খরচ") || n.contains("expense") || n.contains("খরচে")
    }

    fun startOfDayMs(nowMs: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = nowMs
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun startOfWeekMs(nowMs: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = nowMs
        c.set(java.util.Calendar.DAY_OF_WEEK, c.firstDayOfWeek)
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun startOfMonthMs(nowMs: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = nowMs
        c.set(java.util.Calendar.DAY_OF_MONTH, 1)
        c.set(java.util.Calendar.HOUR_OF_DAY, 0)
        c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0)
        c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun todayTotal(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int =
        expenses.filter { it.atMs >= startOfDayMs(nowMs) }.sumOf { it.amount }

    fun weekTotal(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int =
        expenses.filter { it.atMs >= startOfWeekMs(nowMs) }.sumOf { it.amount }

    fun monthTotal(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int =
        expenses.filter { it.atMs >= startOfMonthMs(nowMs) }.sumOf { it.amount }

    fun categoryTotals(expenses: List<Expense>, nowMs: Long? = null): Map<String, Int> {
        val list = if (nowMs == null) expenses else expenses.filter { it.atMs >= startOfMonthMs(nowMs) }
        return list.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }
    }

    fun totalToday(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int = todayTotal(expenses, nowMs)
    fun totalWeek(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int = weekTotal(expenses, nowMs)
    fun totalMonth(expenses: List<Expense>, nowMs: Long = System.currentTimeMillis()): Int = monthTotal(expenses, nowMs)
    fun perCategory(expenses: List<Expense>, nowMs: Long? = null): Map<String, Int> = categoryTotals(expenses, nowMs)

    fun toJson(expenses: List<Expense>): String {
        val arr = JSONArray()
        for (e in expenses) {
            arr.put(JSONObject()
                .put("id", e.id)
                .put("amount", e.amount)
                .put("category", e.category)
                .put("note", e.note)
                .put("atMs", e.atMs))
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<Expense> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<Expense>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(Expense(
                    id = o.optString("id", "e$i"),
                    amount = o.optInt("amount", 0),
                    category = o.optString("category", DEFAULT_CATEGORY),
                    note = o.optString("note", ""),
                    atMs = o.optLong("atMs", System.currentTimeMillis()),
                ))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun toCsv(expenses: List<Expense>): String {
        val sb = StringBuilder()
        sb.append("id,amount,category,note,date\n")
        for (e in expenses) {
            sb.append("${e.id},${e.amount},${e.category},\"${e.note}\",${e.atMs}\n")
        }
        return sb.toString()
    }
}