package com.irfan.sokha.expense

data class Expense(
    val id: String,
    val amount: Int,
    val category: String,
    val note: String = "",
    val atMs: Long = System.currentTimeMillis(),
)

typealias ExpenseEntry = Expense