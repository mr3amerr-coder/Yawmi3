package com.yawmi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import com.yawmi.app.logic.billsRemainingIn
import com.yawmi.app.logic.byCategory
import com.yawmi.app.logic.monthlyCommitment
import com.yawmi.app.logic.monthlyTotals
import com.yawmi.app.logic.spentIn
import com.yawmi.app.logic.unpaidBills
import java.time.YearMonth

@Composable
fun MoneyScreen(vm: MainViewModel, pad: PaddingValues, sub: Int, onSub: (Int) -> Unit, open: (Dlg?) -> Unit) {
    // Month offset (0 = this month, -1 = last month...) is shared by the Overview and Expenses tabs.
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    val month = YearMonth.from(vm.today).plusMonths(monthOffset.toLong())

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader(stringResource(R.string.tab_money), stringResource(R.string.money_sub)) }
        item {
            ChoiceChips(
                options = listOf(
                    0 to stringResource(R.string.money_overview),
                    1 to stringResource(R.string.money_bills),
                    2 to stringResource(R.string.money_expenses),
                ),
                selected = sub,
                onSelect = onSub,
            )
        }
        if (sub != 1) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { monthOffset -= 1 }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = stringResource(R.string.prev_month))
                    }
                    Text(
                        Fmt.monthYear(month.atDay(1)),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    IconButton(onClick = { monthOffset += 1 }, enabled = monthOffset < 0) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = stringResource(R.string.next_month))
                    }
                }
            }
        }
        when (sub) {
            0 -> overviewItems(vm, month, open)
            1 -> billItems(vm, open)
            else -> expenseItems(vm, month, open)
        }
    }
}

private fun LazyListScope.overviewItems(vm: MainViewModel, month: YearMonth, open: (Dlg?) -> Unit) {
    val data = vm.data
    val s = data.settings
    val spent = spentIn(data, month)
    val budget = s.budget
    val cats = byCategory(data, month)
    val isCurrent = month == YearMonth.from(vm.today)

    item {
        YCard(container = MaterialTheme.colorScheme.secondaryContainer) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.spent_this_month),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
                Text(
                    Fmt.money(spent, s.currency),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (budget > 0.0) {
                    val ratio = (spent / budget).toFloat()
                    val barColor = when {
                        ratio >= 1f -> MaterialTheme.colorScheme.error
                        ratio >= 0.8f -> Brand.Warn
                        else -> MaterialTheme.colorScheme.primary
                    }
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f),
                    )
                    val left = budget - spent
                    Text(
                        if (left >= 0.0) stringResource(R.string.budget_left, Fmt.money(left, s.currency), Fmt.money(budget, s.currency))
                        else stringResource(R.string.budget_over, Fmt.money(-left, s.currency)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (left >= 0.0) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = { open(Dlg.BudgetDlg) }) { Text(stringResource(R.string.budget_edit)) }
                } else {
                    FilledTonalButton(onClick = { open(Dlg.BudgetDlg) }) { Text(stringResource(R.string.budget_set)) }
                }
            }
        }
    }

    if (isCurrent) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.bills_remaining),
                    value = Fmt.money(billsRemainingIn(data, month), s.currency),
                    emoji = "🧾",
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.monthly_commitment),
                    value = Fmt.money(monthlyCommitment(data), s.currency),
                    emoji = "🔁",
                )
            }
        }
    }

    item { SectionTitle(stringResource(R.string.sec_by_category)) }
    if (cats.isEmpty()) {
        item {
            EmptyState(
                emoji = "📊",
                title = stringResource(R.string.empty_exp_title),
                body = stringResource(R.string.empty_exp_body),
                actionLabel = stringResource(R.string.exp_add),
                onAction = { open(Dlg.ExpDlg(null)) },
            )
        }
    } else {
        item {
            YCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StackedBar(cats.map { it.first.color() to it.second })
                    for ((c, v) in cats) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            EmojiBadge(c.emoji(), c.color(), 34.dp)
                            Text(c.label(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                "${(v / spent * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(Fmt.money(v, s.currency), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }

    val totals = monthlyTotals(data, month, 6)
    if (totals.any { it.second > 0.0 }) {
        item { SectionTitle(stringResource(R.string.sec_last_6_months)) }
        item {
            YCard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    MiniBars(
                        values = totals.map { it.second },
                        labels = totals.map { Fmt.monthShort(it.first.atDay(1)) },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, emoji: String) {
    YCard(modifier = modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            EmojiBadge(emoji, MaterialTheme.colorScheme.primary, 34.dp)
            Text(value, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun LazyListScope.billItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val today = vm.today
    val s = vm.data.settings
    val unpaid = unpaidBills(vm.data)
    val paid = vm.data.payments.filter { it.paid }.sortedByDescending { it.due }.take(10)

    if (unpaid.isEmpty() && paid.isEmpty()) {
        item {
            EmptyState(
                emoji = "🧾",
                title = stringResource(R.string.empty_bills_title),
                body = stringResource(R.string.empty_bills_body),
                actionLabel = stringResource(R.string.bill_add),
                onAction = { open(Dlg.PayDlg(null)) },
            )
        }
        return
    }
    items(unpaid, key = { "bill|" + it.id }) { p ->
        BillRow(p, today, s.currency, onPay = { vm.payBill(p) }, onClick = { open(Dlg.PayDlg(p)) })
    }
    if (paid.isNotEmpty()) {
        item { SectionTitle(stringResource(R.string.sec_paid)) }
        items(paid, key = { "paid|" + it.id }) { p ->
            ItemRow(
                leading = { EmojiBadge(p.category.emoji(), p.category.color()) },
                title = p.name,
                subtitle = Fmt.money(p.amount, s.currency) + " · " + Fmt.date(p.due),
                strike = true,
                onClick = { open(Dlg.PayDlg(p)) },
                trailing = { Pill(stringResource(R.string.paid), Brand.Good) },
            )
        }
    }
}

private fun LazyListScope.expenseItems(vm: MainViewModel, month: YearMonth, open: (Dlg?) -> Unit) {
    val s = vm.data.settings
    val list = vm.data.expenses.filter { YearMonth.from(it.date) == month }.sortedWith(
        compareByDescending<com.yawmi.app.data.Expense> { it.date }.thenByDescending { it.id },
    )
    if (list.isEmpty()) {
        item {
            EmptyState(
                emoji = "💸",
                title = stringResource(R.string.empty_exp_title),
                body = stringResource(R.string.empty_exp_body),
                actionLabel = stringResource(R.string.exp_add),
                onAction = { open(Dlg.ExpDlg(null)) },
            )
        }
        return
    }
    val grouped = list.groupBy { it.date }
    for ((date, dayList) in grouped) {
        item(key = "day|$date") {
            SectionTitle(
                text = Fmt.weekdayDayMonth(date),
                trailing = {
                    Text(
                        Fmt.money(dayList.sumOf { it.amount }, s.currency),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        items(dayList, key = { "exp|" + it.id }) { e ->
            ItemRow(
                leading = { EmojiBadge(e.category.emoji(), e.category.color()) },
                title = e.title,
                subtitle = e.category.label() + if (e.note.isNotBlank()) " · " + e.note else "",
                onClick = { open(Dlg.ExpDlg(e)) },
                trailing = { Text(Fmt.money(e.amount, s.currency), style = MaterialTheme.typography.titleSmall) },
            )
        }
    }
}
