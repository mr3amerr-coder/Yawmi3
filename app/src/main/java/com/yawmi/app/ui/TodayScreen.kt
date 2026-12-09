package com.yawmi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import com.yawmi.app.logic.ApptItem
import com.yawmi.app.logic.DoseItem
import com.yawmi.app.logic.TaskItem
import com.yawmi.app.logic.lastDays
import com.yawmi.app.logic.todayModel
import com.yawmi.app.logic.waterOn
import java.time.LocalTime

@Composable
fun TodayScreen(vm: MainViewModel, pad: PaddingValues, open: (Dlg?) -> Unit) {
    val data = vm.data
    val today = vm.today
    val s = data.settings
    val model = remember(data, today) { todayModel(data, today) }
    val hour = LocalTime.now().hour
    val greeting = stringResource(
        when {
            hour < 5 -> R.string.greet_night
            hour < 12 -> R.string.greet_morning
            hour < 17 -> R.string.greet_afternoon
            else -> R.string.greet_evening
        },
    )
    val water = waterOn(data, today)
    val nothing = model.timeline.isEmpty() && model.billsDue.isEmpty() && model.tasks.isEmpty() && model.habits.isEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader(greeting, Fmt.weekdayDayMonth(today)) }

        // ---- progress ----
        item {
            YCard(container = MaterialTheme.colorScheme.primaryContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ProgressRing(
                        progress = model.progress,
                        diameter = 88.dp,
                        stroke = 10.dp,
                        color = MaterialTheme.colorScheme.primary,
                        track = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                    ) {
                        Text(
                            if (model.total == 0) "–" else "${model.done}/${model.total}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                model.total == 0 -> stringResource(R.string.today_empty_title)
                                model.done == model.total -> stringResource(R.string.today_all_done)
                                else -> stringResource(R.string.today_progress, model.done, model.total)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            when {
                                model.total == 0 -> stringResource(R.string.today_empty_sub)
                                model.done == model.total -> stringResource(R.string.today_all_done_sub)
                                else -> stringResource(R.string.today_left, model.total - model.done)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        // ---- water ----
        item {
            YCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EmojiBadge("💧", Brand.Teal, 40.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(stringResource(R.string.water), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "$water / ${s.waterGoal} ml",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(onClick = { vm.addWaterMl(s.glass) }) { Text("+${s.glass} ml") }
                    }
                    LinearProgressIndicator(
                        progress = { (water.toFloat() / s.waterGoal.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // ---- refill warnings ----
        if (model.lowStock.isNotEmpty()) {
            items(model.lowStock, key = { "stock|" + it.id }) { m ->
                YCard(container = MaterialTheme.colorScheme.errorContainer, onClick = { open(Dlg.MedDlg(m)) }) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("⚠️", fontSize = 24.sp)
                        Column {
                            Text(
                                stringResource(R.string.refill_soon, m.name),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                stringResource(R.string.stock_left, m.pillsLeft ?: 0),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }
        }

        // ---- schedule ----
        if (model.timeline.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.sec_schedule)) }
            items(model.timeline, key = { item ->
                when (item) {
                    is DoseItem -> "dose|" + item.dose.med.id + "|" + item.dose.time
                    is ApptItem -> "appt|" + item.appt.id
                    is TaskItem -> "ttask|" + item.task.id
                }
            }) { item ->
                when (item) {
                    is DoseItem -> DoseRow(
                        dose = item.dose,
                        onToggle = { vm.setDose(item.dose.med, today, item.dose.time, it) },
                        onClick = { open(Dlg.MedDlg(item.dose.med)) },
                    )
                    is ApptItem -> ApptRow(item.appt, today) { open(Dlg.ApptDlg(item.appt)) }
                    is TaskItem -> TaskRow(
                        t = item.task,
                        today = today,
                        onToggle = { vm.setTask(item.task.id, it) },
                        onClick = { open(Dlg.TaskDlg(item.task)) },
                    )
                }
            }
        }

        // ---- bills ----
        if (model.billsDue.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.sec_bills_due)) }
            items(model.billsDue, key = { "due|" + it.id }) { p ->
                BillRow(p, today, s.currency, onPay = { vm.payBill(p) }, onClick = { open(Dlg.PayDlg(p)) })
            }
        }

        // ---- tasks ----
        if (model.tasks.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.sec_tasks)) }
            items(model.tasks, key = { "task|" + it.id }) { t ->
                TaskRow(t, today, onToggle = { vm.setTask(t.id, it) }, onClick = { open(Dlg.TaskDlg(t)) })
            }
        }

        // ---- habits ----
        if (model.habits.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.sec_habits)) }
            items(model.habits, key = { "habit|" + it.habit.id }) { h ->
                HabitRow(
                    h = h,
                    marks = lastDays(h.habit, data.habitLogs, today),
                    onToggle = { vm.toggleHabitToday(h.habit.id) },
                    onClick = { open(Dlg.HabitDlg(h.habit)) },
                )
            }
        }

        // ---- coming up ----
        if (model.billsSoon.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.sec_bills_soon)) }
            items(model.billsSoon, key = { "soon|" + it.id }) { p ->
                BillRow(p, today, s.currency, onPay = { vm.payBill(p) }, onClick = { open(Dlg.PayDlg(p)) })
            }
        }

        if (nothing && model.billsSoon.isEmpty()) {
            item {
                EmptyState(
                    emoji = "🌱",
                    title = stringResource(R.string.empty_today_title),
                    body = stringResource(R.string.empty_today_body),
                    actionLabel = stringResource(R.string.quick_add),
                    onAction = { open(Dlg.QuickDlg) },
                )
            }
        }
    }
}
