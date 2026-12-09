package com.yawmi.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.yawmi.app.data.AppData
import com.yawmi.app.data.Appointment
import com.yawmi.app.data.Codec
import com.yawmi.app.data.DataBus
import com.yawmi.app.data.Expense
import com.yawmi.app.data.Habit
import com.yawmi.app.data.Medication
import com.yawmi.app.data.Payment
import com.yawmi.app.data.Settings
import com.yawmi.app.data.ShoppingItem
import com.yawmi.app.data.Store
import com.yawmi.app.data.Task
import com.yawmi.app.logic.addWater
import com.yawmi.app.logic.expensesCsv
import com.yawmi.app.logic.markPaid
import com.yawmi.app.logic.pruneOld
import com.yawmi.app.logic.setDoseTaken
import com.yawmi.app.logic.setTaskDone
import com.yawmi.app.logic.toggleHabit
import com.yawmi.app.notify.Reminders
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * The stored file is the source of truth. Every change re-reads it, applies the change, writes it
 * back and reschedules reminders, so edits made by background receivers are never overwritten.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = Store(File(app.filesDir, Reminders.DATA_FILE))

    var data by mutableStateOf(store.load())
        private set

    var today by mutableStateOf(LocalDate.now())
        private set

    init {
        DataBus.listener = { reload() }
        Reminders.reschedule(app, data)
    }

    override fun onCleared() {
        DataBus.listener = null
    }

    /** Called when the app returns to the foreground or a receiver changed the file. */
    fun reload() {
        data = store.load()
        today = LocalDate.now()
    }

    private fun mutate(block: (AppData) -> AppData) {
        val now = LocalDate.now()
        val next = pruneOld(block(store.load()), now)
        store.save(next)
        data = next
        today = now
        Reminders.reschedule(getApplication(), next)
    }

    private fun <T> List<T>.upsert(item: T, id: (T) -> Long): List<T> {
        val i = indexOfFirst { id(it) == id(item) }
        return if (i >= 0) toMutableList().also { it[i] = item } else this + item
    }

    // ---- health ----
    fun saveMed(m: Medication) = mutate { it.copy(meds = it.meds.upsert(m) { x -> x.id }) }

    fun deleteMed(id: Long) = mutate { d ->
        d.copy(meds = d.meds.filterNot { it.id == id }, taken = d.taken.filterNot { it.startsWith("$id|") }.toSet())
    }

    fun setDose(med: Medication, date: LocalDate, time: LocalTime, taken: Boolean) =
        mutate { setDoseTaken(it, med.id, date, time, taken) }

    fun saveAppt(a: Appointment) = mutate { it.copy(appts = it.appts.upsert(a) { x -> x.id }) }
    fun deleteAppt(id: Long) = mutate { d -> d.copy(appts = d.appts.filterNot { it.id == id }) }

    fun addWaterMl(ml: Int) = mutate { addWater(it, LocalDate.now(), ml) }

    // ---- money ----
    fun savePayment(p: Payment) = mutate { it.copy(payments = it.payments.upsert(p) { x -> x.id }) }
    fun deletePayment(id: Long) = mutate { d -> d.copy(payments = d.payments.filterNot { it.id == id }) }

    fun payBill(p: Payment) = mutate { d ->
        val (next, expense) = markPaid(p, LocalDate.now())
        d.copy(payments = d.payments.map { if (it.id == p.id) next else it }, expenses = d.expenses + expense)
    }

    fun saveExpense(e: Expense) = mutate { it.copy(expenses = it.expenses.upsert(e) { x -> x.id }) }
    fun deleteExpense(id: Long) = mutate { d -> d.copy(expenses = d.expenses.filterNot { it.id == id }) }

    // ---- plan ----
    fun saveTask(t: Task) = mutate { it.copy(tasks = it.tasks.upsert(t) { x -> x.id }) }
    fun deleteTask(id: Long) = mutate { d -> d.copy(tasks = d.tasks.filterNot { it.id == id }) }
    fun setTask(id: Long, done: Boolean) = mutate { setTaskDone(it, id, done, LocalDate.now()) }

    fun saveShopping(s: ShoppingItem) = mutate { it.copy(shopping = it.shopping.upsert(s) { x -> x.id }) }
    fun deleteShopping(id: Long) = mutate { d -> d.copy(shopping = d.shopping.filterNot { it.id == id }) }
    fun clearDoneShopping() = mutate { d -> d.copy(shopping = d.shopping.filterNot { it.done }) }

    fun saveHabit(h: Habit) = mutate { it.copy(habits = it.habits.upsert(h) { x -> x.id }) }

    fun deleteHabit(id: Long) = mutate { d ->
        d.copy(habits = d.habits.filterNot { it.id == id }, habitLogs = d.habitLogs.filterNot { it.startsWith("$id|") }.toSet())
    }

    fun toggleHabitToday(id: Long) = mutate { toggleHabit(it, id, LocalDate.now()) }

    // ---- settings / data ----
    fun updateSettings(block: (Settings) -> Settings) {
        mutate { it.copy(settings = block(it.settings)) }
        com.yawmi.app.notify.LocaleHelper.saveLang(getApplication(), data.settings.lang)
    }

    fun exportJson(): String = Codec.encode(store.load())

    fun exportCsv(): String = expensesCsv(store.load())

    /** Returns false when the text is not a valid backup; the current data is left untouched then. */
    fun importJson(text: String): Boolean {
        val imported = try {
            Codec.decode(text)
        } catch (e: Exception) {
            return false
        }
        mutate { imported.copy(settings = imported.settings.copy(onboarded = true)) }
        com.yawmi.app.notify.LocaleHelper.saveLang(getApplication(), data.settings.lang)
        return true
    }

    fun eraseAll() {
        mutate { AppData(settings = it.settings.copy(onboarded = true, appLock = false)) }
    }
}
