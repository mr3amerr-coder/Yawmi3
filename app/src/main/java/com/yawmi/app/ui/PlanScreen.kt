package com.yawmi.app.ui

import android.content.Intent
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import com.yawmi.app.data.ShoppingItem
import com.yawmi.app.data.Task
import com.yawmi.app.logic.lastDays
import com.yawmi.app.logic.streak
import com.yawmi.app.logic.HabitState
import com.yawmi.app.logic.habitDone
import com.yawmi.app.data.Ids

@Composable
fun PlanScreen(vm: MainViewModel, pad: PaddingValues, sub: Int, onSub: (Int) -> Unit, open: (Dlg?) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader(stringResource(R.string.tab_plan), stringResource(R.string.plan_sub)) }
        item {
            ChoiceChips(
                options = listOf(
                    0 to stringResource(R.string.plan_tasks),
                    1 to stringResource(R.string.plan_shopping),
                    2 to stringResource(R.string.plan_habits),
                ),
                selected = sub,
                onSelect = onSub,
            )
        }
        when (sub) {
            0 -> taskItems(vm, open)
            1 -> shoppingItems(vm)
            else -> habitItems(vm, open)
        }
    }
}

// ------------------------------------------------------------------------------------------
// Tasks
// ------------------------------------------------------------------------------------------

private fun LazyListScope.taskSection(
    titleRes: Int,
    list: List<Task>,
    vm: MainViewModel,
    open: (Dlg?) -> Unit,
    prefix: String,
) {
    if (list.isEmpty()) return
    item(key = "h|$prefix") { SectionTitle(stringResource(titleRes)) }
    items(list, key = { "$prefix|" + it.id }) { t ->
        TaskRow(t, vm.today, onToggle = { vm.setTask(t.id, it) }, onClick = { open(Dlg.TaskDlg(t)) })
    }
}

private fun LazyListScope.taskItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val today = vm.today
    val all = vm.data.tasks
    if (all.isEmpty()) {
        item {
            EmptyState(
                emoji = "✅",
                title = stringResource(R.string.empty_tasks_title),
                body = stringResource(R.string.empty_tasks_body),
                actionLabel = stringResource(R.string.task_add),
                onAction = { open(Dlg.TaskDlg(null)) },
            )
        }
        return
    }
    val open0 = all.filter { !it.done }
    val byPriority = compareByDescending<Task> { it.priority.ordinal }.thenBy { it.time ?: java.time.LocalTime.MIDNIGHT }
    val overdue = open0.filter { it.due != null && it.due.isBefore(today) }.sortedBy { it.due }
    val dueToday = open0.filter { it.due == today }.sortedWith(byPriority)
    val upcoming = open0.filter { it.due != null && it.due.isAfter(today) }.sortedBy { it.due }
    val someday = open0.filter { it.due == null }.sortedWith(compareByDescending<Task> { it.priority.ordinal })
    val done = all.filter { it.done }.sortedByDescending { it.doneOn }.take(10)

    taskSection(R.string.overdue, overdue, vm, open, "ov")
    taskSection(R.string.today, dueToday, vm, open, "td")
    taskSection(R.string.sec_upcoming, upcoming, vm, open, "up")
    taskSection(R.string.sec_no_date, someday, vm, open, "sd")
    taskSection(R.string.sec_done, done, vm, open, "dn")
}

// ------------------------------------------------------------------------------------------
// Shopping
// ------------------------------------------------------------------------------------------

private fun LazyListScope.shoppingItems(vm: MainViewModel) {
    val list = vm.data.shopping
    val pending = list.filter { !it.done }
    val done = list.filter { it.done }

    item {
        AddShoppingRow(onAdd = { name -> vm.saveShopping(ShoppingItem(Ids.next(), name)) })
    }
    if (list.isEmpty()) {
        item {
            EmptyState(
                emoji = "🛒",
                title = stringResource(R.string.empty_shop_title),
                body = stringResource(R.string.empty_shop_body),
            )
        }
        return
    }
    item {
        ShoppingToolbar(
            count = pending.size,
            hasDone = done.isNotEmpty(),
            pendingNames = pending.map { it.name },
            onClearDone = { vm.clearDoneShopping() },
        )
    }
    items(pending, key = { "sp|" + it.id }) { it2 -> ShoppingRow(it2, vm) }
    if (done.isNotEmpty()) {
        item { SectionTitle(stringResource(R.string.sec_done)) }
        items(done, key = { "sd|" + it.id }) { it2 -> ShoppingRow(it2, vm) }
    }
}

@Composable
private fun AddShoppingRow(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val submit = {
        val t = text.trim()
        if (t.isNotEmpty()) {
            onAdd(t)
            text = ""
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.shop_add_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f),
        )
        Button(onClick = { submit() }, enabled = text.isNotBlank()) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add))
        }
    }
}

@Composable
private fun ShoppingToolbar(count: Int, hasDone: Boolean, pendingNames: List<String>, onClearDone: () -> Unit) {
    val ctx = LocalContext.current
    val title = stringResource(R.string.plan_shopping)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.shop_remaining, count),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (hasDone) {
            TextButton(onClick = onClearDone) { Text(stringResource(R.string.shop_clear_done)) }
        }
        IconButton(
            enabled = pendingNames.isNotEmpty(),
            onClick = {
                val text = title + "\n" + pendingNames.joinToString("\n") { "• $it" }
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                ctx.startActivity(Intent.createChooser(send, title))
            },
        ) { Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share)) }
    }
}

@Composable
private fun ShoppingRow(item: ShoppingItem, vm: MainViewModel) {
    ItemRow(
        leading = { RoundCheck(item.done, { vm.saveShopping(item.copy(done = it)) }) },
        title = item.name,
        strike = item.done,
        trailing = {
            IconButton(onClick = { vm.deleteShopping(item.id) }) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    )
}

// ------------------------------------------------------------------------------------------
// Habits
// ------------------------------------------------------------------------------------------

private fun LazyListScope.habitItems(vm: MainViewModel, open: (Dlg?) -> Unit) {
    val data = vm.data
    val today = vm.today
    if (data.habits.isEmpty()) {
        item {
            EmptyState(
                emoji = "🔥",
                title = stringResource(R.string.empty_habits_title),
                body = stringResource(R.string.empty_habits_body),
                actionLabel = stringResource(R.string.habit_add),
                onAction = { open(Dlg.HabitDlg(null)) },
            )
        }
        return
    }
    items(data.habits, key = { "hb|" + it.id }) { h ->
        val state = HabitState(h, habitDone(h, today, data.habitLogs), streak(h, data.habitLogs, today))
        HabitRow(
            h = state,
            marks = lastDays(h, data.habitLogs, today),
            onToggle = { vm.toggleHabitToday(h.id) },
            onClick = { open(Dlg.HabitDlg(h)) },
        )
    }
}
