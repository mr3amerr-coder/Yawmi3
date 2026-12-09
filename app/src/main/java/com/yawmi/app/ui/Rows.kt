package com.yawmi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yawmi.app.R
import com.yawmi.app.data.Appointment
import com.yawmi.app.data.Medication
import com.yawmi.app.data.Payment
import com.yawmi.app.data.Task
import com.yawmi.app.logic.Dose
import com.yawmi.app.logic.HabitState
import com.yawmi.app.logic.daysUntil
import com.yawmi.app.logic.DayMark
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** "Due today", "Due in 3 days", "Overdue by 2 days" with a matching colour. */
@Composable
fun dueText(today: LocalDate, due: LocalDate): Pair<String, Color> {
    val d = daysUntil(today, due)
    return when {
        d < 0L -> plural(R.plurals.overdue_days, (-d).toInt()) to MaterialTheme.colorScheme.error
        d == 0L -> stringResource(R.string.due_today) to Brand.Warn
        d == 1L -> stringResource(R.string.due_tomorrow) to MaterialTheme.colorScheme.onSurfaceVariant
        else -> plural(R.plurals.due_in_days, d.toInt()) to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun DoseRow(dose: Dose, onToggle: (Boolean) -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val m = dose.med
    val sub = listOf(Fmt.time(dose.time), m.dosage).filter { it.isNotBlank() }.joinToString(" · ")
    ItemRow(
        modifier = modifier,
        leading = { EmojiBadge("💊", MaterialTheme.colorScheme.primary) },
        title = m.name,
        subtitle = sub,
        strike = dose.taken,
        onClick = onClick,
        trailing = { RoundCheck(dose.taken, onToggle) },
    )
}

@Composable
fun ApptRow(a: Appointment, today: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val whenText = when (daysUntil(today, a.date)) {
        0L -> stringResource(R.string.today)
        1L -> stringResource(R.string.tomorrow)
        else -> Fmt.dayMonth(a.date)
    }
    val sub = listOf(whenText, Fmt.time(a.time), a.place).filter { it.isNotBlank() }.joinToString(" · ")
    ItemRow(
        modifier = modifier,
        leading = { EmojiBadge("📅", Brand.Warn) },
        title = a.title,
        subtitle = sub,
        onClick = onClick,
    )
}

@Composable
fun TaskRow(t: Task, today: LocalDate, onToggle: (Boolean) -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val due = t.due
    val dueLabel = when {
        due == null -> ""
        daysUntil(today, due) == 0L -> stringResource(R.string.today)
        daysUntil(today, due) == 1L -> stringResource(R.string.tomorrow)
        else -> Fmt.dayMonth(due)
    }
    val tm = t.time
    val sub = listOf(dueLabel, if (tm != null) Fmt.time(tm) else "", t.notes).filter { it.isNotBlank() }.joinToString(" · ")
    val overdue = due != null && !t.done && due.isBefore(today)
    ItemRow(
        modifier = modifier,
        leading = { RoundCheck(t.done, onToggle, t.priority.color()) },
        title = t.title,
        subtitle = sub,
        strike = t.done,
        onClick = onClick,
        trailing = {
            if (overdue) Pill(stringResource(R.string.overdue), MaterialTheme.colorScheme.error)
            else if (t.priority == com.yawmi.app.data.Priority.HIGH && !t.done) Pill(t.priority.label(), t.priority.color())
        },
    )
}

@Composable
fun BillRow(p: Payment, today: LocalDate, currency: String, onPay: () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (text, color) = dueText(today, p.due)
    ItemRow(
        modifier = modifier,
        leading = { EmojiBadge(p.category.emoji(), p.category.color()) },
        title = p.name,
        subtitle = Fmt.money(p.amount, currency) + " · " + p.cycle.label(),
        onClick = onClick,
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(text, color)
                FilledTonalButton(onClick = onPay, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                    Text(stringResource(R.string.mark_paid), style = MaterialTheme.typography.labelMedium)
                }
            }
        },
    )
}

@Composable
fun HabitRow(h: HabitState, marks: List<DayMark>, onToggle: (Boolean) -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ItemRow(
        modifier = modifier,
        leading = { EmojiBadge(h.habit.icon, MaterialTheme.colorScheme.tertiary) },
        title = h.habit.name,
        subtitle = if (h.streak > 0) "🔥 " + plural(R.plurals.streak_days, h.streak) else stringResource(R.string.habit_start_today),
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeekDots(marks)
                RoundCheck(h.done, onToggle, MaterialTheme.colorScheme.tertiary)
            }
        },
    )
}

/** Seven small dots: filled = done, hollow = scheduled but missed, faint = not scheduled. */
@Composable
fun WeekDots(marks: List<DayMark>) {
    Row(Modifier.padding(end = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        for (m in marks) {
            val c = when {
                m.done -> MaterialTheme.colorScheme.tertiary
                m.scheduled -> MaterialTheme.colorScheme.outlineVariant
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        }
    }
}

@Composable
fun stockText(m: Medication): String? {
    val left = m.pillsLeft ?: return null
    return stringResource(R.string.stock_left, left)
}

fun weekdayShortNames(days: Set<java.time.DayOfWeek>): String =
    days.sortedBy { it.value }.joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
