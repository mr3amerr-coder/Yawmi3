package com.yawmi.app

import com.yawmi.app.data.AppData
import com.yawmi.app.data.Appointment
import com.yawmi.app.data.Category
import com.yawmi.app.data.Codec
import com.yawmi.app.data.Cycle
import com.yawmi.app.data.Expense
import com.yawmi.app.data.Habit
import com.yawmi.app.data.Json
import com.yawmi.app.data.Medication
import com.yawmi.app.data.Payment
import com.yawmi.app.data.Priority
import com.yawmi.app.data.Settings
import com.yawmi.app.data.Task
import com.yawmi.app.logic.Kind
import com.yawmi.app.logic.addWater
import com.yawmi.app.logic.advance
import com.yawmi.app.logic.briefing
import com.yawmi.app.logic.buildPlan
import com.yawmi.app.logic.byCategory
import com.yawmi.app.logic.doseKey
import com.yawmi.app.logic.dosesOn
import com.yawmi.app.logic.expensesCsv
import com.yawmi.app.logic.habitKey
import com.yawmi.app.logic.lowStock
import com.yawmi.app.logic.markPaid
import com.yawmi.app.logic.pruneOld
import com.yawmi.app.logic.setDoseTaken
import com.yawmi.app.logic.spentIn
import com.yawmi.app.logic.streak
import com.yawmi.app.logic.todayModel
import com.yawmi.app.logic.toggleHabit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

class LogicTest {
    private val today = LocalDate.of(2026, 12, 1) // a Tuesday

    @Test
    fun jsonRoundTripKeepsArabicAndEscapes() {
        val src = mapOf("a" to "مرحبا \"quote\" \n tab\t", "n" to 12L, "d" to 1.5, "l" to listOf(1L, null, true))
        val back = Json.parse(Json.write(src)) as Map<*, *>
        assertEquals(src["a"], back["a"])
        assertEquals(12L, back["n"])
        assertEquals(1.5, back["d"])
        assertEquals(listOf(1L, null, true), back["l"])
    }

    @Test
    fun codecRoundTrip() {
        val data = AppData(
            meds = listOf(Medication(1, "Panadol", "500mg", listOf(LocalTime.of(8, 0), LocalTime.of(20, 30)), setOf(DayOfWeek.MONDAY), today, null, "", 20, 5, true)),
            appts = listOf(Appointment(2, "دكتور", "عيادة", today, LocalTime.of(17, 0), "", 30)),
            payments = listOf(Payment(3, "Internet", 250.0, Category.BILLS, Cycle.MONTHLY, today, 31, 2, "", false)),
            expenses = listOf(Expense(4, "غدا", 85.5, Category.FOOD, today, "")),
            tasks = listOf(Task(5, "Call mom", "", today, LocalTime.of(18, 0), Priority.HIGH, false, null)),
            habits = listOf(Habit(6, "Read", "📖", emptySet(), LocalTime.of(21, 0), today)),
            taken = setOf(doseKey(1, today, LocalTime.of(8, 0))),
            water = mapOf(today.toString() to 750),
            settings = Settings(lang = "ar", budget = 5000.0, onboarded = true),
        )
        val back = Codec.decode(Codec.encode(data))
        assertEquals(data, back)
    }

    @Test
    fun decodeIgnoresGarbageEntries() {
        val back = Codec.decode("""{"app":"yawmi","meds":[{"name":""},{"name":"X"}],"appts":[{"title":"t"}],"tasks":[1,2]}""")
        assertEquals(1, back.meds.size)
        assertEquals(0, back.appts.size)
        assertEquals(0, back.tasks.size)
    }

    @Test
    fun monthlyBillKeepsAnchorDay() {
        var d = LocalDate.of(2026, 1, 31)
        d = advance(d, Cycle.MONTHLY, 31)
        assertEquals(LocalDate.of(2026, 2, 28), d)
        d = advance(d, Cycle.MONTHLY, 31)
        assertEquals(LocalDate.of(2026, 3, 31), d)
        assertEquals(LocalDate.of(2027, 2, 28), advance(LocalDate.of(2026, 2, 28), Cycle.YEARLY, 29))
    }

    @Test
    fun markPaidCreatesExpenseAndAdvances() {
        val p = Payment(1, "Rent", 4000.0, Category.HOME, Cycle.MONTHLY, today, 1, 3)
        val (next, exp) = markPaid(p, today)
        assertEquals(LocalDate.of(2027, 1, 1), next.due)
        assertEquals(4000.0, exp.amount, 0.0)
        val once = markPaid(p.copy(cycle = Cycle.ONCE), today).first
        assertTrue(once.paid)
    }

    @Test
    fun doseTogglingUpdatesPillCounter() {
        val m = Medication(1, "A", times = listOf(LocalTime.of(8, 0)), start = today, pillsLeft = 6, refillAt = 5)
        var d = AppData(meds = listOf(m))
        d = setDoseTaken(d, 1, today, LocalTime.of(8, 0), true)
        assertEquals(5, d.meds[0].pillsLeft)
        assertEquals(1, lowStock(d, today).size)
        d = setDoseTaken(d, 1, today, LocalTime.of(8, 0), true) // idempotent
        assertEquals(5, d.meds[0].pillsLeft)
        d = setDoseTaken(d, 1, today, LocalTime.of(8, 0), false)
        assertEquals(6, d.meds[0].pillsLeft)
        assertEquals(0, lowStock(d, today).size)
    }

    @Test
    fun medicationDaysAndEndDate() {
        val m = Medication(1, "A", times = listOf(LocalTime.of(8, 0)), days = setOf(DayOfWeek.TUESDAY), start = today, end = today.plusDays(7))
        val d = AppData(meds = listOf(m))
        assertEquals(1, dosesOn(d, today).size)
        assertEquals(0, dosesOn(d, today.plusDays(1)).size)
        assertEquals(1, dosesOn(d, today.plusDays(7)).size)
        assertEquals(0, dosesOn(d, today.plusDays(14)).size)
    }

    @Test
    fun habitStreak() {
        val h = Habit(1, "Walk", created = today.minusDays(10))
        var d = AppData(habits = listOf(h))
        assertEquals(0, streak(h, d.habitLogs, today))
        for (i in 1..3) d = toggleHabit(d, 1, today.minusDays(i.toLong()))
        assertEquals(3, streak(h, d.habitLogs, today)) // today still pending, does not break
        d = toggleHabit(d, 1, today)
        assertEquals(4, streak(h, d.habitLogs, today))
        d = toggleHabit(d, 1, today.minusDays(2)) // un-check creates a gap
        assertEquals(2, streak(h, d.habitLogs, today))
    }

    @Test
    fun spendingSummaries() {
        val d = AppData(expenses = listOf(
            Expense(1, "a", 100.0, Category.FOOD, today),
            Expense(2, "b", 50.0, Category.FOOD, today.plusDays(1)),
            Expense(3, "c", 70.0, Category.TRANSPORT, today),
            Expense(4, "old", 999.0, Category.FOOD, today.minusMonths(2)),
        ))
        val ym = YearMonth.from(today)
        assertEquals(220.0, spentIn(d, ym), 0.001)
        val cats = byCategory(d, ym)
        assertEquals(Category.FOOD, cats[0].first)
        assertEquals(150.0, cats[0].second, 0.001)
    }

    @Test
    fun todayModelProgress() {
        val med = Medication(1, "A", times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), start = today)
        val h = Habit(2, "Read", created = today)
        val t1 = Task(3, "Overdue", due = today.minusDays(2))
        val t2 = Task(4, "Timed", due = today, time = LocalTime.of(15, 0))
        val t3 = Task(5, "Done", due = today, done = true, doneOn = today)
        val t4 = Task(6, "Someday") // inbox only
        var d = AppData(meds = listOf(med), habits = listOf(h), tasks = listOf(t1, t2, t3, t4))
        d = setDoseTaken(d, 1, today, LocalTime.of(8, 0), true)
        val m = todayModel(d, today)
        assertEquals(2 + 1 + 3, m.total) // 2 doses, 1 habit, 3 dated tasks
        assertEquals(1 + 1, m.done) // 1 dose + 1 done task
        assertEquals(2, m.tasks.size) // overdue + done (the timed one lives in the timeline)
        assertTrue(m.timeline.any { it.time == LocalTime.of(15, 0) })
    }

    @Test
    fun planOnlyContainsFutureUntakenAlarms() {
        val med = Medication(1, "A", times = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), start = today)
        val now = LocalDateTime.of(2026, 12, 1, 9, 0)
        var d = AppData(meds = listOf(med), settings = Settings(briefing = false))
        val plan = buildPlan(d, now, horizonDays = 1)
        assertEquals(3, plan.size) // 20:00 today + 08:00 and 20:00 tomorrow
        assertTrue(plan.all { it.at.isAfter(now) })
        d = setDoseTaken(d, 1, today, LocalTime.of(20, 0), true)
        assertEquals(2, buildPlan(d, now, horizonDays = 1).size)
    }

    @Test
    fun planCoversAppointmentsBillsAndBriefing() {
        val now = LocalDateTime.of(2026, 12, 1, 7, 0)
        val d = AppData(
            appts = listOf(Appointment(1, "Dentist", "Clinic", today, LocalTime.of(12, 0), remindMinutes = 60)),
            payments = listOf(Payment(2, "Net", 200.0, Category.BILLS, Cycle.MONTHLY, today.plusDays(1), remindDays = 1)),
            settings = Settings(briefing = true, briefingTime = LocalTime.of(8, 0)),
        )
        val kinds = buildPlan(d, now, horizonDays = 2).map { it.kind }
        assertTrue(Kind.APPT in kinds)
        assertTrue(Kind.BILL in kinds)
        assertTrue(Kind.BRIEFING in kinds)
        val b = buildPlan(d, now, horizonDays = 2).first { it.kind == Kind.APPT }
        assertEquals(LocalDateTime.of(2026, 12, 1, 11, 0), b.at)
    }

    @Test
    fun briefingCounts() {
        val d = AppData(
            meds = listOf(Medication(1, "A", times = listOf(LocalTime.of(8, 0)), start = today)),
            payments = listOf(Payment(2, "Net", 200.0, Category.BILLS, Cycle.MONTHLY, today)),
            tasks = listOf(Task(3, "T", due = today)),
        )
        val b = briefing(d, today)
        assertEquals(1, b.doses)
        assertEquals(1, b.bills)
        assertEquals(1, b.tasks)
        assertFalse(b.isEmpty)
    }

    @Test
    fun waterAndPrune() {
        var d = AppData()
        d = addWater(d, today, 250)
        d = addWater(d, today, 250)
        assertEquals(500, d.water[today.toString()])
        d = addWater(d, today, -1000)
        assertTrue(d.water.isEmpty())
        val old = AppData(
            taken = setOf(doseKey(1, today.minusDays(500), LocalTime.of(8, 0)), doseKey(1, today, LocalTime.of(8, 0))),
            habitLogs = setOf(habitKey(1, today.minusDays(500)), habitKey(1, today)),
        )
        val pruned = pruneOld(old, today)
        assertEquals(1, pruned.taken.size)
        assertEquals(1, pruned.habitLogs.size)
    }

    @Test
    fun csvEscapesQuotes() {
        val d = AppData(expenses = listOf(Expense(1, "He said \"hi\"", 10.0, Category.FOOD, today)))
        val csv = expensesCsv(d)
        assertNotNull(csv)
        assertTrue(csv.contains("\"He said \"\"hi\"\"\""))
    }
}
