package com.irfan.sokha

import com.irfan.sokha.expense.Expense
import com.irfan.sokha.expense.ExpensePolicy
import com.irfan.sokha.expense.ExpenseStore
import com.irfan.sokha.notes.Note
import com.irfan.sokha.notes.NotesPolicy
import com.irfan.sokha.notes.NotesStore
import com.irfan.sokha.storage.StorageCleaner
import com.irfan.sokha.storage.StorageCleanerPolicy
import com.irfan.sokha.battery.BatteryCare
import com.irfan.sokha.battery.BatteryCarePolicy
import com.irfan.sokha.briefing.BriefingPolicy
import com.irfan.sokha.briefing.MorningBriefing
import com.irfan.sokha.briefing.MorningBriefingScheduler

typealias Expense = com.irfan.sokha.expense.Expense
typealias ExpenseEntry = com.irfan.sokha.expense.Expense
typealias ExpensePolicy = com.irfan.sokha.expense.ExpensePolicy
typealias ExpenseStore = com.irfan.sokha.expense.ExpenseStore

typealias Note = com.irfan.sokha.notes.Note
typealias NoteEntry = com.irfan.sokha.notes.Note
typealias NotesPolicy = com.irfan.sokha.notes.NotesPolicy
typealias NotePolicy = com.irfan.sokha.notes.NotesPolicy
typealias NotesStore = com.irfan.sokha.notes.NotesStore
typealias NoteStore = com.irfan.sokha.notes.NotesStore

typealias StorageCleaner = com.irfan.sokha.storage.StorageCleaner
typealias StorageCleanerPolicy = com.irfan.sokha.storage.StorageCleanerPolicy
typealias Cleaner = com.irfan.sokha.storage.StorageCleaner

typealias BatteryCare = com.irfan.sokha.battery.BatteryCare
typealias BatteryCarePolicy = com.irfan.sokha.battery.BatteryCarePolicy
typealias Battery = com.irfan.sokha.battery.BatteryCare

typealias BriefingPolicy = com.irfan.sokha.briefing.BriefingPolicy
typealias MorningBriefing = com.irfan.sokha.briefing.MorningBriefing
typealias MorningBriefingScheduler = com.irfan.sokha.briefing.MorningBriefingScheduler
typealias BriefingScheduler = com.irfan.sokha.briefing.MorningBriefingScheduler
