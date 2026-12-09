package com.yawmi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import com.yawmi.app.logic.waterOn
import com.yawmi.app.logic.waterWeek

@Composable
fun HealthScreen(vm: MainViewModel, pad: PaddingValues, sub: Int, onSub: (Int) -> Unit, open: (Dlg?) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader(stringResource(R.string.tab_health), stringResource(R.string.health_sub)) }
        item {
            ChoiceChips(
                options = listOf(
                    0 to stringResource(R.string.health_meds),
                    1 to stringResource(R.string.health_appts),
                    2 to stringResource(R.string.water),
                ),
                selected = sub,
                onSelect = onSub,
            )
        }
        when (sub) {
            0 -> medsItems(vm, open)
            1 -> apptItems(vm, open)
            else -> waterItems(vm, open)
        }
    }
}

private fun LazyListScope.medsItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val meds = vm.data.meds.sortedBy { it.name.lowercase() }
    if (meds.isEmpty()) {
        item {
            EmptyState(
                emoji = "💊",
                title = stringResource(R.string.empty_meds_title),
                body = stringResource(R.string.empty_meds_body),
                actionLabel = stringResource(R.string.med_add),
                onAction = { open(Dlg.MedDlg(null)) },
            )
        }
        return
    }
    items(meds, key = { "med|" + it.id }) { m ->
        val times = m.times.sorted().joinToString(" · ") { Fmt.time(it) }
        val daysText = if (m.days.isEmpty()) stringResource(R.string.every_day) else weekdayShortNames(m.days)
        val stock = stockText(m)
        val low = m.pillsLeft != null && m.pillsLeft <= m.refillAt
        val subtitle = listOf(m.dosage, times, daysText).filter { it.isNotBlank() }.joinToString("\n")
        ItemRow(
            leading = { EmojiBadge("💊", MaterialTheme.colorScheme.primary) },
            title = m.name,
            subtitle = subtitle,
            onClick = { open(Dlg.MedDlg(m)) },
            trailing = {
                if (stock != null) Pill(stock, if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            },
        )
    }
    item {
        Text(
            stringResource(R.string.disclaimer_short),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun LazyListScope.apptItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val today = vm.today
    val all = vm.data.appts
    val upcoming = all.filter { !it.date.isBefore(today) }.sortedWith(compareBy({ it.date }, { it.time }))
    val past = all.filter { it.date.isBefore(today) }.sortedWith(compareByDescending<com.yawmi.app.data.Appointment> { it.date }.thenByDescending { it.time }).take(5)

    if (all.isEmpty()) {
        item {
            EmptyState(
                emoji = "📅",
                title = stringResource(R.string.empty_appts_title),
                body = stringResource(R.string.empty_appts_body),
                actionLabel = stringResource(R.string.appt_add),
                onAction = { open(Dlg.ApptDlg(null)) },
            )
        }
        return
    }
    if (upcoming.isNotEmpty()) {
        item { SectionTitle(stringResource(R.string.sec_upcoming)) }
        items(upcoming, key = { "up|" + it.id }) { a -> ApptRow(a, today) { open(Dlg.ApptDlg(a)) } }
    }
    if (past.isNotEmpty()) {
        item { SectionTitle(stringResource(R.string.sec_past)) }
        items(past, key = { "past|" + it.id }) { a -> ApptRow(a, today) { open(Dlg.ApptDlg(a)) } }
    }
}

private fun LazyListScope.waterItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val data = vm.data
    val today = vm.today
    val s = data.settings
    val ml = waterOn(data, today)
    val week = waterWeek(data, today)

    item {
        YCard {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ProgressRing(
                    progress = ml.toFloat() / s.waterGoal.toFloat(),
                    diameter = 160.dp,
                    stroke = 14.dp,
                    color = Brand.Teal,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("💧", style = MaterialTheme.typography.headlineMedium)
                        Text("$ml ml", style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.water_of_goal, s.waterGoal),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { vm.addWaterMl(-s.glass) }, enabled = ml > 0) { Text("−${s.glass}") }
                    FilledTonalButton(onClick = { vm.addWaterMl(s.glass) }) { Text(stringResource(R.string.water_add_glass, s.glass)) }
                }
                TextButton(onClick = { open(Dlg.WaterDlg) }) { Text(stringResource(R.string.water_settings)) }
            }
        }
    }
    item { SectionTitle(stringResource(R.string.sec_last_7_days)) }
    item {
        YCard {
            Column(Modifier.padding(16.dp)) {
                MiniBars(
                    values = week.map { it.second.toDouble() },
                    labels = week.map { Fmt.weekdayShort(it.first) },
                    color = Brand.Teal,
                    goal = s.waterGoal.toDouble(),
                )
                Spacer(Modifier.height(4.dp))
                val avg = week.sumOf { it.second } / week.size
                Text(
                    stringResource(R.string.water_avg, avg),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
