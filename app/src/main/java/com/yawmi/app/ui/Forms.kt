package com.yawmi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import com.yawmi.app.data.Appointment
import com.yawmi.app.data.Category
import com.yawmi.app.data.Cycle
import com.yawmi.app.data.Expense
import com.yawmi.app.data.Habit
import com.yawmi.app.data.Ids
import com.yawmi.app.data.Medication
import com.yawmi.app.data.Payment
import com.yawmi.app.data.Priority
import com.yawmi.app.data.Task
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Everything the app can open as a dialog. */
sealed interface Dlg {
    data class MedDlg(val item: Medication?) : Dlg
    data class ApptDlg(val item: Appointment?) : Dlg
    data class PayDlg(val item: Payment?) : Dlg
    data class ExpDlg(val item: Expense?) : Dlg
    data class TaskDlg(val item: Task?) : Dlg
    data class HabitDlg(val item: Habit?) : Dlg
    object BudgetDlg : Dlg
    object WaterDlg : Dlg
    object QuickDlg : Dlg
}

@Composable
fun DialogHost(dlg: Dlg?, vm: MainViewModel, open: (Dlg?) -> Unit) {
    if (dlg == null) return
    val close = { open(null) }
    val s = vm.data.settings
    when (dlg) {
        is Dlg.MedDlg -> MedForm(
            item = dlg.item,
            onSave = { vm.saveMed(it); close() },
            onDelete = dlg.item?.let { m -> { vm.deleteMed(m.id); close() } },
            onDismiss = close,
        )
        is Dlg.ApptDlg -> ApptForm(
            item = dlg.item,
            onSave = { vm.saveAppt(it); close() },
            onDelete = dlg.item?.let { a -> { vm.deleteAppt(a.id); close() } },
            onDismiss = close,
        )
        is Dlg.PayDlg -> PayForm(
            item = dlg.item,
            currency = s.currency,
            onSave = { vm.savePayment(it); close() },
            onDelete = dlg.item?.let { p -> { vm.deletePayment(p.id); close() } },
            onDismiss = close,
        )
        is Dlg.ExpDlg -> ExpForm(
            item = dlg.item,
            currency = s.currency,
            onSave = { vm.saveExpense(it); close() },
            onDelete = dlg.item?.let { e -> { vm.deleteExpense(e.id); close() } },
            onDismiss = close,
        )
        is Dlg.TaskDlg -> TaskForm(
            item = dlg.item,
            onSave = { vm.saveTask(it); close() },
            onDelete = dlg.item?.let { t -> { vm.deleteTask(t.id); close() } },
            onDismiss = close,
        )
        is Dlg.HabitDlg -> HabitForm(
            item = dlg.item,
            onSave = { vm.saveHabit(it); close() },
            onDelete = dlg.item?.let { h -> { vm.deleteHabit(h.id); close() } },
            onDismiss = close,
        )
        is Dlg.BudgetDlg -> BudgetForm(
            current = s.budget,
            currency = s.currency,
            onSave = { v -> vm.updateSettings { it.copy(budget = v) }; close() },
            onDismiss = close,
        )
        is Dlg.WaterDlg -> WaterForm(
            goal = s.waterGoal,
            glass = s.glass,
            onSave = { g, c -> vm.updateSettings { it.copy(waterGoal = g, glass = c) }; close() },
            onDismiss = close,
        )
        is Dlg.QuickDlg -> QuickAdd(
            glass = s.glass,
            onPick = { open(it) },
            onWater = { vm.addWaterMl(s.glass); close() },
            onDismiss = close,
        )
    }
}

// ------------------------------------------------------------------------------------------
// Forms
// ------------------------------------------------------------------------------------------

@Composable
fun MedForm(item: Medication?, onSave: (Medication) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var dosage by remember { mutableStateOf(item?.dosage ?: "") }
    var times by remember { mutableStateOf(item?.times ?: listOf(LocalTime.of(8, 0))) }
    var days by remember { mutableStateOf<Set<DayOfWeek>>(item?.days ?: emptySet()) }
    var start by remember { mutableStateOf(item?.start ?: LocalDate.now()) }
    var end by remember { mutableStateOf<LocalDate?>(item?.end) }
    var pills by remember { mutableStateOf(item?.pillsLeft?.toString() ?: "") }
    var refill by remember { mutableStateOf((item?.refillAt ?: 5).toString()) }
    var remind by remember { mutableStateOf(item?.remind ?: true) }
    var notes by remember { mutableStateOf(item?.notes ?: "") }

    FormDialog(
        title = stringResource(if (item == null) R.string.med_add else R.string.med_edit),
        canSave = name.isNotBlank() && times.isNotEmpty(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            val e = end
            onSave(
                Medication(
                    id = item?.id ?: Ids.next(),
                    name = name.trim(),
                    dosage = dosage.trim(),
                    times = times.distinct().sorted(),
                    days = days,
                    start = start,
                    end = if (e != null && e.isBefore(start)) null else e,
                    notes = notes.trim(),
                    pillsLeft = if (pills.isBlank()) null else parseNumber(pills)?.toInt()?.coerceAtLeast(0),
                    refillAt = parseNumber(refill)?.toInt()?.coerceAtLeast(0) ?: 5,
                    remind = remind,
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_med_name), name, { name = it })
        Field(stringResource(R.string.f_dosage), dosage, { dosage = it })

        Text(stringResource(R.string.f_times), style = MaterialTheme.typography.labelLarge)
        times.forEachIndexed { i, t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeField(
                    label = stringResource(R.string.f_time),
                    time = t,
                    onPick = { nt -> if (nt != null) times = times.toMutableList().also { it[i] = nt } },
                    modifier = Modifier.weight(1f),
                )
                if (times.size > 1) {
                    IconButton(onClick = { times = times.filterIndexed { j, _ -> j != i } }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.delete))
                    }
                }
            }
        }
        TextButton(onClick = { times = times + LocalTime.of(20, 0) }) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.med_add_time))
        }

        Text(stringResource(R.string.f_days), style = MaterialTheme.typography.labelLarge)
        DaysPicker(days) { days = it }
        Text(
            stringResource(R.string.f_days_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        DateField(stringResource(R.string.f_start), start, { if (it != null) start = it })
        DateField(stringResource(R.string.f_end_optional), end, { end = it }, clearable = true)

        Field(stringResource(R.string.f_pills_left), pills, { pills = it }, keyboard = KeyboardType.Number)
        if (pills.isNotBlank()) {
            Field(stringResource(R.string.f_refill_at), refill, { refill = it }, keyboard = KeyboardType.Number)
        }
        LabeledSwitch(stringResource(R.string.f_remind), remind, { remind = it })
        Field(stringResource(R.string.f_notes), notes, { notes = it }, singleLine = false, imeAction = ImeAction.Default)
    }
}

@Composable
fun ApptForm(item: Appointment?, onSave: (Appointment) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(item?.title ?: "") }
    var place by remember { mutableStateOf(item?.place ?: "") }
    var date by remember { mutableStateOf(item?.date ?: LocalDate.now()) }
    var time by remember { mutableStateOf(item?.time ?: LocalTime.of(17, 0)) }
    var remind by remember { mutableStateOf(item?.remindMinutes ?: 60) }
    var notes by remember { mutableStateOf(item?.notes ?: "") }

    FormDialog(
        title = stringResource(if (item == null) R.string.appt_add else R.string.appt_edit),
        canSave = title.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                Appointment(
                    id = item?.id ?: Ids.next(),
                    title = title.trim(),
                    place = place.trim(),
                    date = date,
                    time = time,
                    notes = notes.trim(),
                    remindMinutes = remind,
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_appt_title), title, { title = it })
        Field(stringResource(R.string.f_place), place, { place = it })
        DateField(stringResource(R.string.f_date), date, { if (it != null) date = it })
        TimeField(stringResource(R.string.f_time), time, { if (it != null) time = it })
        Text(stringResource(R.string.f_remind_before), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(
            options = listOf(
                -1 to stringResource(R.string.remind_none),
                0 to stringResource(R.string.remind_on_time),
                15 to stringResource(R.string.remind_15m),
                60 to stringResource(R.string.remind_1h),
                180 to stringResource(R.string.remind_3h),
                1440 to stringResource(R.string.remind_1d),
            ),
            selected = remind,
            onSelect = { remind = it },
        )
        Field(stringResource(R.string.f_notes), notes, { notes = it }, singleLine = false, imeAction = ImeAction.Default)
    }
}

@Composable
fun PayForm(item: Payment?, currency: String, onSave: (Payment) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var amount by remember { mutableStateOf(if (item != null) plainNumber(item.amount) else "") }
    var category by remember { mutableStateOf(item?.category ?: Category.BILLS) }
    var cycle by remember { mutableStateOf(item?.cycle ?: Cycle.MONTHLY) }
    var due by remember { mutableStateOf(item?.due ?: LocalDate.now().plusDays(7)) }
    var remindDays by remember { mutableStateOf(item?.remindDays ?: 1) }
    var notes by remember { mutableStateOf(item?.notes ?: "") }
    val value = parseNumber(amount)

    FormDialog(
        title = stringResource(if (item == null) R.string.bill_add else R.string.bill_edit),
        canSave = name.isNotBlank() && value != null && value >= 0.0,
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                Payment(
                    id = item?.id ?: Ids.next(),
                    name = name.trim(),
                    amount = value ?: 0.0,
                    category = category,
                    cycle = cycle,
                    due = due,
                    anchorDay = if (item != null && item.due == due) item.anchorDay else due.dayOfMonth,
                    remindDays = remindDays,
                    notes = notes.trim(),
                    paid = if (cycle == Cycle.ONCE) (item?.paid ?: false) else false,
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_bill_name), name, { name = it })
        Field(stringResource(R.string.f_amount), amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = Fmt.currency(currency))
        Text(stringResource(R.string.f_category), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(Category.values().map { it to (it.emoji() + " " + it.label()) }, category, { category = it })
        Text(stringResource(R.string.f_repeat), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(Cycle.values().map { it to it.label() }, cycle, { cycle = it })
        DateField(stringResource(R.string.f_due), due, { if (it != null) due = it })
        Text(stringResource(R.string.f_remind_before), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(
            options = listOf(
                0 to stringResource(R.string.remind_day_of),
                1 to stringResource(R.string.remind_1d),
                3 to stringResource(R.string.remind_3d),
                7 to stringResource(R.string.remind_1w),
            ),
            selected = remindDays,
            onSelect = { remindDays = it },
        )
        Field(stringResource(R.string.f_notes), notes, { notes = it }, singleLine = false, imeAction = ImeAction.Default)
    }
}

@Composable
fun ExpForm(item: Expense?, currency: String, onSave: (Expense) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(item?.title ?: "") }
    var amount by remember { mutableStateOf(if (item != null) plainNumber(item.amount) else "") }
    var category by remember { mutableStateOf(item?.category ?: Category.FOOD) }
    var date by remember { mutableStateOf(item?.date ?: LocalDate.now()) }
    var note by remember { mutableStateOf(item?.note ?: "") }
    val value = parseNumber(amount)
    val fallbackTitle = category.label()

    FormDialog(
        title = stringResource(if (item == null) R.string.exp_add else R.string.exp_edit),
        canSave = value != null && value > 0.0,
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                Expense(
                    id = item?.id ?: Ids.next(),
                    title = title.trim().ifBlank { fallbackTitle },
                    amount = value ?: 0.0,
                    category = category,
                    date = date,
                    note = note.trim(),
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_amount), amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = Fmt.currency(currency))
        Text(stringResource(R.string.f_category), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(Category.values().map { it to (it.emoji() + " " + it.label()) }, category, { category = it })
        Field(stringResource(R.string.f_exp_title), title, { title = it })
        DateField(stringResource(R.string.f_date), date, { if (it != null) date = it })
        Field(stringResource(R.string.f_notes), note, { note = it }, singleLine = false, imeAction = ImeAction.Default)
    }
}

@Composable
fun TaskForm(item: Task?, onSave: (Task) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(item?.title ?: "") }
    var notes by remember { mutableStateOf(item?.notes ?: "") }
    var due by remember { mutableStateOf<LocalDate?>(item?.due) }
    var time by remember { mutableStateOf<LocalTime?>(item?.time) }
    var priority by remember { mutableStateOf(item?.priority ?: Priority.NORMAL) }

    FormDialog(
        title = stringResource(if (item == null) R.string.task_add else R.string.task_edit),
        canSave = title.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            val t = time
            val d = due ?: if (t != null) LocalDate.now() else null
            onSave(
                Task(
                    id = item?.id ?: Ids.next(),
                    title = title.trim(),
                    notes = notes.trim(),
                    due = d,
                    time = t,
                    priority = priority,
                    done = item?.done ?: false,
                    doneOn = item?.doneOn,
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_task_title), title, { title = it })
        DateField(stringResource(R.string.f_due_optional), due, { due = it }, clearable = true)
        TimeField(stringResource(R.string.f_time_optional), time, { time = it }, clearable = true)
        Text(stringResource(R.string.f_priority), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(Priority.values().map { it to it.label() }, priority, { priority = it })
        Field(stringResource(R.string.f_notes), notes, { notes = it }, singleLine = false, imeAction = ImeAction.Default)
    }
}

@Composable
fun HabitForm(item: Habit?, onSave: (Habit) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var icon by remember { mutableStateOf(item?.icon ?: HABIT_ICONS.first()) }
    var days by remember { mutableStateOf<Set<DayOfWeek>>(item?.days ?: emptySet()) }
    var remindTime by remember { mutableStateOf<LocalTime?>(item?.remindTime) }

    FormDialog(
        title = stringResource(if (item == null) R.string.habit_add else R.string.habit_edit),
        canSave = name.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            onSave(
                Habit(
                    id = item?.id ?: Ids.next(),
                    name = name.trim(),
                    icon = icon,
                    days = days,
                    remindTime = remindTime,
                    created = item?.created ?: LocalDate.now(),
                ),
            )
        },
    ) {
        Field(stringResource(R.string.f_habit_name), name, { name = it })
        Text(stringResource(R.string.f_icon), style = MaterialTheme.typography.labelLarge)
        ChoiceChips(HABIT_ICONS.map { it to it }, icon, { icon = it })
        Text(stringResource(R.string.f_days), style = MaterialTheme.typography.labelLarge)
        DaysPicker(days) { days = it }
        Text(
            stringResource(R.string.f_days_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TimeField(stringResource(R.string.f_remind_at_optional), remindTime, { remindTime = it }, clearable = true)
    }
}

@Composable
fun BudgetForm(current: Double, currency: String, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf(if (current > 0.0) plainNumber(current) else "") }
    val value = parseNumber(amount)
    FormDialog(
        title = stringResource(R.string.budget_title),
        canSave = value != null && value >= 0.0,
        onDismiss = onDismiss,
        onDelete = if (current > 0.0) ({ onSave(0.0) }) else null,
        onSave = { onSave(value ?: 0.0) },
    ) {
        Text(stringResource(R.string.budget_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Field(stringResource(R.string.f_monthly_budget), amount, { amount = it }, keyboard = KeyboardType.Decimal, suffix = Fmt.currency(currency))
    }
}

@Composable
fun WaterForm(goal: Int, glass: Int, onSave: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var g by remember { mutableStateOf(goal.toString()) }
    var c by remember { mutableStateOf(glass.toString()) }
    val goalV = parseNumber(g)?.toInt()
    val glassV = parseNumber(c)?.toInt()
    FormDialog(
        title = stringResource(R.string.water_settings),
        canSave = goalV != null && goalV in 250..10000 && glassV != null && glassV in 50..2000,
        onDismiss = onDismiss,
        onSave = { onSave(goalV ?: goal, glassV ?: glass) },
    ) {
        Field(stringResource(R.string.f_water_goal), g, { g = it }, keyboard = KeyboardType.Number, suffix = "ml")
        Field(stringResource(R.string.f_glass_size), c, { c = it }, keyboard = KeyboardType.Number, suffix = "ml")
    }
}

@Composable
fun QuickAdd(glass: Int, onPick: (Dlg) -> Unit, onWater: () -> Unit, onDismiss: () -> Unit) {
    @Composable
    fun Option(emoji: String, label: String, action: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = action).padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EmojiBadge(emoji, MaterialTheme.colorScheme.primary, 40.dp)
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.quick_add)) },
        text = {
            Column {
                Option("✅", stringResource(R.string.task_add)) { onPick(Dlg.TaskDlg(null)) }
                Option("💸", stringResource(R.string.exp_add)) { onPick(Dlg.ExpDlg(null)) }
                Option("💧", stringResource(R.string.water_add_glass, glass)) { onWater() }
                Option("💊", stringResource(R.string.med_add)) { onPick(Dlg.MedDlg(null)) }
                Option("📅", stringResource(R.string.appt_add)) { onPick(Dlg.ApptDlg(null)) }
                Option("🧾", stringResource(R.string.bill_add)) { onPick(Dlg.PayDlg(null)) }
                Option("🔥", stringResource(R.string.habit_add)) { onPick(Dlg.HabitDlg(null)) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
