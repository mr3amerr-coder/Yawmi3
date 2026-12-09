package com.yawmi.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicLong

/** Monotonic unique ids (millisecond based, never repeats inside one process). */
object Ids {
    private val last = AtomicLong(0L)

    fun next(): Long {
        val now = System.currentTimeMillis()
        while (true) {
            val prev = last.get()
            val candidate = if (now > prev) now else prev + 1
            if (last.compareAndSet(prev, candidate)) return candidate
        }
    }
}

enum class Category { FOOD, GROCERIES, TRANSPORT, HOME, BILLS, HEALTH, EDUCATION, FUN, SHOPPING, SUBSCRIPTIONS, FAMILY, OTHER }

enum class Cycle { ONCE, WEEKLY, MONTHLY, YEARLY }

enum class Priority { LOW, NORMAL, HIGH }

data class Medication(
    val id: Long,
    val name: String,
    val dosage: String = "",
    val times: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    /** Empty set means every day. */
    val days: Set<DayOfWeek> = emptySet(),
    val start: LocalDate = LocalDate.now(),
    val end: LocalDate? = null,
    val notes: String = "",
    /** Null means stock is not tracked. */
    val pillsLeft: Int? = null,
    val refillAt: Int = 5,
    val remind: Boolean = true,
)

data class Appointment(
    val id: Long,
    val title: String,
    val place: String = "",
    val date: LocalDate,
    val time: LocalTime,
    val notes: String = "",
    /** Minutes before the appointment; negative means no reminder. */
    val remindMinutes: Int = 60,
)

data class Payment(
    val id: Long,
    val name: String,
    val amount: Double,
    val category: Category = Category.BILLS,
    val cycle: Cycle = Cycle.MONTHLY,
    val due: LocalDate,
    /** Original day of month, so a bill due on the 31st does not drift to the 28th forever. */
    val anchorDay: Int = due.dayOfMonth,
    val remindDays: Int = 1,
    val notes: String = "",
    /** Only used for one-time payments. */
    val paid: Boolean = false,
)

data class Expense(
    val id: Long,
    val title: String,
    val amount: Double,
    val category: Category = Category.OTHER,
    val date: LocalDate,
    val note: String = "",
)

data class ShoppingItem(
    val id: Long,
    val name: String,
    val qty: String = "",
    val done: Boolean = false,
)

data class Task(
    val id: Long,
    val title: String,
    val notes: String = "",
    val due: LocalDate? = null,
    val time: LocalTime? = null,
    val priority: Priority = Priority.NORMAL,
    val done: Boolean = false,
    val doneOn: LocalDate? = null,
)

data class Habit(
    val id: Long,
    val name: String,
    val icon: String = "✨",
    /** Empty set means every day. */
    val days: Set<DayOfWeek> = emptySet(),
    val remindTime: LocalTime? = null,
    val created: LocalDate = LocalDate.now(),
)

data class Settings(
    val lang: String = "system",
    val theme: String = "system",
    val currency: String = "EGP",
    val budget: Double = 0.0,
    val waterGoal: Int = 2000,
    val glass: Int = 250,
    val briefing: Boolean = true,
    val briefingTime: LocalTime = LocalTime.of(8, 0),
    val appLock: Boolean = false,
    val onboarded: Boolean = false,
)

data class AppData(
    val meds: List<Medication> = emptyList(),
    val appts: List<Appointment> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val shopping: List<ShoppingItem> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val habits: List<Habit> = emptyList(),
    /** Keys built by [com.yawmi.app.logic.doseKey]. */
    val taken: Set<String> = emptySet(),
    /** Keys built by [com.yawmi.app.logic.habitKey]. */
    val habitLogs: Set<String> = emptySet(),
    /** ISO date -> millilitres. */
    val water: Map<String, Int> = emptyMap(),
    val settings: Settings = Settings(),
)
