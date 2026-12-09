package com.yawmi.app.logic

import com.yawmi.app.data.AppData
import com.yawmi.app.data.Appointment
import com.yawmi.app.data.Category
import com.yawmi.app.data.Cycle
import com.yawmi.app.data.Expense
import com.yawmi.app.data.Habit
import com.yawmi.app.data.Ids
import com.yawmi.app.data.Medication
import com.yawmi.app.data.Payment
import com.yawmi.app.data.Task
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------------------------------------
// Keys
// ---------------------------------------------------------------------------------------------

fun hhmm(t: LocalTime): String = t.hour.toString().padStart(2, '0') + ":" + t.minute.toString().padStart(2, '0')

fun doseKey(medId: Long, date: LocalDate, time: LocalTime): String = "$medId|$date|${hhmm(time)}"

fun habitKey(habitId: Long, date: LocalDate): String = "$habitId|$date"

// ---------------------------------------------------------------------------------------------
// Medications
// ---------------------------------------------------------------------------------------------

fun Medication.dueOn(date: LocalDate): Boolean {
    if (date.isBefore(start)) return false
    val last = end
    if (last != null && date.isAfter(last)) return false
    return days.isEmpty() || date.dayOfWeek in days
}

fun Medication.activeOn(date: LocalDate): Boolean {
    val last = end
    return !date.isBefore(start) && (last == null || !date.isAfter(last))
}

data class Dose(val med: Medication, val date: LocalDate, val time: LocalTime, val taken: Boolean)

fun dosesOn(data: AppData, date: LocalDate): List<Dose> =
    data.meds
        .filter { it.dueOn(date) }
        .flatMap { m ->
            m.times.distinct().sorted().map { t -> Dose(m, date, t, doseKey(m.id, date, t) in data.taken) }
        }
        .sortedBy { it.time }

/** Marks a single dose as taken / not taken and keeps the optional pill counter in sync. */
fun setDoseTaken(d: AppData, medId: Long, date: LocalDate, time: LocalTime, taken: Boolean): AppData {
    val key = doseKey(medId, date, time)
    val already = key in d.taken
    if (already == taken) return d
    val meds = d.meds.map { m ->
        val left = m.pillsLeft
        if (m.id != medId || left == null) m
        else m.copy(pillsLeft = (if (taken) left - 1 else left + 1).coerceAtLeast(0))
    }
    return d.copy(taken = if (taken) d.taken + key else d.taken - key, meds = meds)
}

fun lowStock(data: AppData, today: LocalDate): List<Medication> =
    data.meds.filter { m ->
        val left = m.pillsLeft
        left != null && left <= m.refillAt && m.activeOn(today)
    }

// ---------------------------------------------------------------------------------------------
// Payments / money
// ---------------------------------------------------------------------------------------------

fun advance(due: LocalDate, cycle: Cycle, anchorDay: Int): LocalDate = when (cycle) {
    Cycle.ONCE -> due
    Cycle.WEEKLY -> due.plusWeeks(1)
    Cycle.MONTHLY -> {
        val ym = YearMonth.from(due).plusMonths(1)
        ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))
    }
    Cycle.YEARLY -> {
        val ym = YearMonth.from(due).plusYears(1)
        ym.atDay(minOf(anchorDay, ym.lengthOfMonth()))
    }
}

/**
 * Paying a bill logs it as an expense (so the monthly summary is complete) and either archives the
 * payment (one-time) or moves it to the next due date (recurring).
 */
fun markPaid(p: Payment, today: LocalDate): Pair<Payment, Expense> {
    val expense = Expense(Ids.next(), p.name, p.amount, p.category, today, "")
    val next = if (p.cycle == Cycle.ONCE) p.copy(paid = true) else p.copy(due = advance(p.due, p.cycle, p.anchorDay))
    return next to expense
}

fun daysUntil(today: LocalDate, date: LocalDate): Long = ChronoUnit.DAYS.between(today, date)

fun spentIn(data: AppData, month: YearMonth): Double =
    data.expenses.filter { YearMonth.from(it.date) == month }.sumOf { it.amount }

fun byCategory(data: AppData, month: YearMonth): List<Pair<Category, Double>> =
    data.expenses
        .filter { YearMonth.from(it.date) == month }
        .groupBy { it.category }
        .map { (c, list) -> c to list.sumOf { it.amount } }
        .sortedByDescending { it.second }

fun unpaidBills(data: AppData): List<Payment> =
    data.payments.filter { !it.paid }.sortedBy { it.due }

/** Sum of bills still waiting to be paid in the given month (recurring bills count once). */
fun billsRemainingIn(data: AppData, month: YearMonth): Double =
    unpaidBills(data).filter { YearMonth.from(it.due) == month }.sumOf { it.amount }

/** Net monthly cost of recurring bills (weekly bills are scaled to ~4.33 per month, yearly /12). */
fun monthlyCommitment(data: AppData): Double =
    data.payments.filter { !it.paid }.sumOf {
        when (it.cycle) {
            Cycle.ONCE -> 0.0
            Cycle.WEEKLY -> it.amount * 52.0 / 12.0
            Cycle.MONTHLY -> it.amount
            Cycle.YEARLY -> it.amount / 12.0
        }
    }

/** Last [n] months (oldest first) with the amount spent in each. */
fun monthlyTotals(data: AppData, end: YearMonth, n: Int): List<Pair<YearMonth, Double>> =
    (n - 1 downTo 0).map { k ->
        val m = end.minusMonths(k.toLong())
        m to spentIn(data, m)
    }

// ---------------------------------------------------------------------------------------------
// Habits
// ---------------------------------------------------------------------------------------------

fun Habit.scheduledOn(date: LocalDate): Boolean =
    !date.isBefore(created) && (days.isEmpty() || date.dayOfWeek in days)

fun habitDone(h: Habit, date: LocalDate, logs: Set<String>): Boolean = habitKey(h.id, date) in logs

/** Consecutive scheduled days completed, ending today (today may still be pending). */
fun streak(h: Habit, logs: Set<String>, today: LocalDate): Int {
    var d = today
    if (h.scheduledOn(today) && !habitDone(h, today, logs)) d = today.minusDays(1)
    var count = 0
    var guard = 0
    while (guard++ < 3660) {
        if (d.isBefore(h.created)) break
        if (h.scheduledOn(d)) {
            if (habitDone(h, d, logs)) count++ else break
        }
        d = d.minusDays(1)
    }
    return count
}

data class DayMark(val date: LocalDate, val scheduled: Boolean, val done: Boolean)

/** Last [n] days ending today, oldest first. */
fun lastDays(h: Habit, logs: Set<String>, today: LocalDate, n: Int = 7): List<DayMark> =
    (n - 1 downTo 0).map { k ->
        val d = today.minusDays(k.toLong())
        DayMark(d, h.scheduledOn(d), habitDone(h, d, logs))
    }

fun toggleHabit(d: AppData, habitId: Long, date: LocalDate): AppData {
    val key = habitKey(habitId, date)
    return d.copy(habitLogs = if (key in d.habitLogs) d.habitLogs - key else d.habitLogs + key)
}

// ---------------------------------------------------------------------------------------------
// Water
// ---------------------------------------------------------------------------------------------

fun waterOn(data: AppData, date: LocalDate): Int = data.water[date.toString()] ?: 0

fun addWater(d: AppData, date: LocalDate, ml: Int): AppData {
    val key = date.toString()
    val next = ((d.water[key] ?: 0) + ml).coerceIn(0, 20000)
    return d.copy(water = if (next == 0) d.water - key else d.water + (key to next))
}

fun waterWeek(data: AppData, today: LocalDate): List<Pair<LocalDate, Int>> =
    (6 downTo 0).map { k ->
        val d = today.minusDays(k.toLong())
        d to waterOn(data, d)
    }

// ---------------------------------------------------------------------------------------------
// Tasks
// ---------------------------------------------------------------------------------------------

fun setTaskDone(d: AppData, taskId: Long, done: Boolean, today: LocalDate): AppData =
    d.copy(tasks = d.tasks.map {
        if (it.id != taskId) it else it.copy(done = done, doneOn = if (done) today else null)
    })

// ---------------------------------------------------------------------------------------------
// Today
// ---------------------------------------------------------------------------------------------

sealed interface TimelineItem {
    val time: LocalTime
}

data class DoseItem(val dose: Dose) : TimelineItem {
    override val time: LocalTime get() = dose.time
}

data class ApptItem(val appt: Appointment) : TimelineItem {
    override val time: LocalTime get() = appt.time
}

data class TaskItem(val task: Task) : TimelineItem {
    override val time: LocalTime get() = task.time ?: LocalTime.MIDNIGHT
}

data class HabitState(val habit: Habit, val done: Boolean, val streak: Int)

data class TodayModel(
    val timeline: List<TimelineItem>,
    /** Unpaid bills that are overdue or due today. */
    val billsDue: List<Payment>,
    /** Unpaid bills due in the next 7 days (after today). */
    val billsSoon: List<Payment>,
    /** Tasks without a clock time (overdue, today, or completed today). */
    val tasks: List<Task>,
    val habits: List<HabitState>,
    val lowStock: List<Medication>,
    val done: Int,
    val total: Int,
) {
    val progress: Float get() = if (total == 0) 0f else done.toFloat() / total.toFloat()
}

fun todayModel(data: AppData, today: LocalDate): TodayModel {
    val doses = dosesOn(data, today)
    val appts = data.appts.filter { it.date == today }

    val todayTasks = data.tasks.filter { t ->
        if (t.done) t.doneOn == today else (t.due != null && !t.due.isAfter(today))
    }
    val timedTasks = todayTasks.filter { it.time != null && it.due == today }
    val untimedTasks = (todayTasks - timedTasks.toSet())
        .sortedWith(compareBy<Task> { it.done }.thenByDescending { it.priority.ordinal }.thenBy { it.due ?: today })

    val habits = data.habits.filter { it.scheduledOn(today) }.map {
        HabitState(it, habitDone(it, today, data.habitLogs), streak(it, data.habitLogs, today))
    }

    val items = ArrayList<TimelineItem>()
    doses.forEach { items.add(DoseItem(it)) }
    appts.forEach { items.add(ApptItem(it)) }
    timedTasks.forEach { items.add(TaskItem(it)) }
    val timeline: List<TimelineItem> = items.sortedBy { it.time }

    val bills = unpaidBills(data)
    val billsDue = bills.filter { !it.due.isAfter(today) }
    val billsSoon = bills.filter { it.due.isAfter(today) && !it.due.isAfter(today.plusDays(7)) }

    val done = doses.count { it.taken } + todayTasks.count { it.done } + habits.count { it.done }
    val total = doses.size + todayTasks.size + habits.size

    return TodayModel(timeline, billsDue, billsSoon, untimedTasks, habits, lowStock(data, today), done, total)
}

// ---------------------------------------------------------------------------------------------
// Reminders plan
// ---------------------------------------------------------------------------------------------

enum class Kind { DOSE, APPT, BILL, TASK, HABIT, BRIEFING }

/**
 * One scheduled notification. [refKey] meaning depends on [kind]:
 * DOSE = dose key, BILL = due date (ISO), others = entity id.
 * For BILL [detail] is the amount as plain text.
 */
data class Planned(
    val key: String,
    val at: LocalDateTime,
    val kind: Kind,
    val title: String,
    val detail: String,
    val refKey: String,
)

fun buildPlan(data: AppData, now: LocalDateTime, horizonDays: Int = 3, cap: Int = 180): List<Planned> {
    val out = ArrayList<Planned>()
    val today = now.toLocalDate()
    val last = today.plusDays(horizonDays.toLong())
    val s = data.settings

    for (i in 0..horizonDays) {
        val d = today.plusDays(i.toLong())

        for (m in data.meds) {
            if (!m.remind || !m.dueOn(d)) continue
            for (t in m.times.distinct()) {
                val k = doseKey(m.id, d, t)
                val at = d.atTime(t)
                if (at.isAfter(now) && k !in data.taken) out += Planned("dose|$k", at, Kind.DOSE, m.name, m.dosage, k)
            }
        }

        for (h in data.habits) {
            val rt = h.remindTime ?: continue
            if (!h.scheduledOn(d) || habitDone(h, d, data.habitLogs)) continue
            val at = d.atTime(rt)
            if (at.isAfter(now)) out += Planned("habit|${h.id}|$d", at, Kind.HABIT, h.name, h.icon, h.id.toString())
        }

        for (t in data.tasks) {
            if (t.done || t.due != d) continue
            val at = d.atTime(t.time ?: LocalTime.of(9, 0))
            if (at.isAfter(now)) out += Planned("task|${t.id}|$d", at, Kind.TASK, t.title, "", t.id.toString())
        }

        if (s.briefing) {
            val at = d.atTime(s.briefingTime)
            if (at.isAfter(now)) out += Planned("brief|$d", at, Kind.BRIEFING, "", "", "")
        }
    }

    for (a in data.appts) {
        if (a.remindMinutes < 0) continue
        val at = a.date.atTime(a.time).minusMinutes(a.remindMinutes.toLong())
        if (at.isAfter(now) && !at.toLocalDate().isAfter(last)) {
            out += Planned("appt|${a.id}", at, Kind.APPT, a.title, a.place, a.id.toString())
        }
    }

    for (p in data.payments) {
        if (p.paid) continue
        for (d in listOf(p.due.minusDays(p.remindDays.toLong()), p.due).distinct()) {
            val at = d.atTime(9, 0)
            if (at.isAfter(now) && !d.isAfter(last)) {
                out += Planned("bill|${p.id}|$d", at, Kind.BILL, p.name, p.amount.toString(), p.due.toString())
            }
        }
    }

    return out.sortedBy { it.at }.take(cap)
}

data class Briefing(val doses: Int, val bills: Int, val tasks: Int, val appts: Int, val habits: Int, val lowStock: Int) {
    val isEmpty: Boolean get() = doses + bills + tasks + appts + habits + lowStock == 0
}

fun briefing(data: AppData, today: LocalDate): Briefing {
    val t = todayModel(data, today)
    return Briefing(
        doses = t.timeline.count { it is DoseItem && !it.dose.taken },
        bills = t.billsDue.size,
        tasks = (t.tasks.count { !it.done }) + t.timeline.count { it is TaskItem && !it.task.done },
        appts = t.timeline.count { it is ApptItem },
        habits = t.habits.count { !it.done },
        lowStock = t.lowStock.size,
    )
}

// ---------------------------------------------------------------------------------------------
// Housekeeping + export
// ---------------------------------------------------------------------------------------------

/** Drops history older than [keepDays] so the data file does not grow forever. */
fun pruneOld(d: AppData, today: LocalDate, keepDays: Long = 400): AppData {
    val cutoff = today.minusDays(keepDays)
    fun keyDate(k: String): LocalDate? = try { LocalDate.parse(k.split("|").getOrNull(1) ?: "") } catch (e: Exception) { null }
    return d.copy(
        taken = d.taken.filter { k -> keyDate(k)?.let { !it.isBefore(cutoff) } ?: false }.toSet(),
        habitLogs = d.habitLogs.filter { k -> keyDate(k)?.let { !it.isBefore(cutoff) } ?: false }.toSet(),
        water = d.water.filterKeys { k -> try { !LocalDate.parse(k).isBefore(cutoff) } catch (e: Exception) { false } },
        tasks = d.tasks.filter { !(it.done && (it.doneOn?.isBefore(cutoff) ?: false)) },
        appts = d.appts.filter { !it.date.isBefore(cutoff) },
    )
}

fun expensesCsv(data: AppData): String {
    fun q(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""
    val sb = StringBuilder("Date,Title,Category,Amount,Note\n")
    for (e in data.expenses.sortedBy { it.date }) {
        sb.append(e.date).append(',').append(q(e.title)).append(',').append(e.category.name).append(',')
            .append(e.amount).append(',').append(q(e.note)).append('\n')
    }
    return sb.toString()
}
