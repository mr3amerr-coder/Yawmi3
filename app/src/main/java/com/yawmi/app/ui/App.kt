package com.yawmi.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yawmi.app.MainViewModel
import com.yawmi.app.R

private data class TabInfo(val icon: ImageVector, val label: Int)

private val TABS = listOf(
    TabInfo(Icons.Rounded.Today, R.string.tab_today),
    TabInfo(Icons.Rounded.Favorite, R.string.tab_health),
    TabInfo(Icons.Rounded.AccountBalanceWallet, R.string.tab_money),
    TabInfo(Icons.Rounded.Checklist, R.string.tab_plan),
    TabInfo(Icons.Rounded.Settings, R.string.tab_more),
)

@Composable
fun YawmiApp(
    vm: MainViewModel,
    locked: Boolean,
    onUnlock: () -> Unit,
    onLanguageChanged: () -> Unit,
    onLockChanged: (Boolean) -> Unit,
    quick: String?,
    onQuickHandled: () -> Unit,
) {
    val s = vm.data.settings
    YawmiTheme(s.theme) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when {
                !s.onboarded -> Onboarding(onDone = { vm.updateSettings { it.copy(onboarded = true) } })
                s.appLock && locked -> LockScreen(onUnlock)
                else -> MainShell(vm, onLanguageChanged, onLockChanged, quick, onQuickHandled)
            }
        }
    }
}

@Composable
private fun MainShell(
    vm: MainViewModel,
    onLanguageChanged: () -> Unit,
    onLockChanged: (Boolean) -> Unit,
    quick: String?,
    onQuickHandled: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var healthSub by rememberSaveable { mutableStateOf(0) }
    var moneySub by rememberSaveable { mutableStateOf(0) }
    var planSub by rememberSaveable { mutableStateOf(0) }
    var dlg by remember { mutableStateOf<Dlg?>(null) }

    // Launcher shortcuts / widgets can ask for a quick action.
    LaunchedEffect(quick) {
        when (quick) {
            "task" -> {
                tab = 3
                planSub = 0
                dlg = Dlg.TaskDlg(null)
            }
            "expense" -> {
                tab = 2
                moneySub = 2
                dlg = Dlg.ExpDlg(null)
            }
            "water" -> {
                tab = 0
                vm.addWaterMl(vm.data.settings.glass)
            }
        }
        if (quick != null) onQuickHandled()
    }

    val fabAction: Dlg? = when (tab) {
        0 -> Dlg.QuickDlg
        1 -> when (healthSub) {
            0 -> Dlg.MedDlg(null)
            1 -> Dlg.ApptDlg(null)
            else -> null
        }
        2 -> if (moneySub == 1) Dlg.PayDlg(null) else Dlg.ExpDlg(null)
        3 -> when (planSub) {
            0 -> Dlg.TaskDlg(null)
            2 -> Dlg.HabitDlg(null)
            else -> null // shopping has its own inline "add" field
        }
        else -> null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                TABS.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (fabAction != null) {
                FloatingActionButton(onClick = { dlg = fabAction }) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.add))
                }
            }
        },
    ) { pad ->
        when (tab) {
            0 -> TodayScreen(vm, pad) { dlg = it }
            1 -> HealthScreen(vm, pad, healthSub, { healthSub = it }) { dlg = it }
            2 -> MoneyScreen(vm, pad, moneySub, { moneySub = it }) { dlg = it }
            3 -> PlanScreen(vm, pad, planSub, { planSub = it }) { dlg = it }
            else -> MoreScreen(vm, pad, { dlg = it }, onLanguageChanged, onLockChanged)
        }
    }

    DialogHost(dlg, vm) { dlg = it }
}

// ------------------------------------------------------------------------------------------
// Onboarding + lock
// ------------------------------------------------------------------------------------------

@Composable
private fun LogoMark(size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.28f).dp))
            .background(Brush.linearGradient(listOf(Brand.Navy, Brand.Teal))),
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LogoMark(96)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.lock_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onUnlock) { Text(stringResource(R.string.lock_button)) }
    }
}

@Composable
private fun Onboarding(onDone: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDone() }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Crossfade(targetState = step, label = "onboarding") { st ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (st) {
                        0 -> {
                            LogoMark(128)
                            Spacer(Modifier.height(28.dp))
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.app_tagline),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        1 -> {
                            Text(stringResource(R.string.ob_features_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(18.dp))
                            FeatureLine("💊", stringResource(R.string.ob_f_health))
                            FeatureLine("💰", stringResource(R.string.ob_f_money))
                            FeatureLine("✅", stringResource(R.string.ob_f_plan))
                            FeatureLine("🔔", stringResource(R.string.ob_f_remind))
                            FeatureLine("🔒", stringResource(R.string.ob_f_private))
                        }
                        else -> {
                            Text("🔔", style = MaterialTheme.typography.displayMedium)
                            Spacer(Modifier.height(12.dp))
                            Text(stringResource(R.string.ob_notif_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.ob_notif_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(20.dp))
                            Text(
                                stringResource(R.string.disclaimer_short),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 16.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .size(if (i == step) 22.dp else 8.dp, 8.dp)
                        .clip(CircleShape)
                        .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }

        if (step < 2) {
            Button(onClick = { step += 1 }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ob_next)) }
        } else {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else onDone()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.ob_allow)) }
            TextButton(onClick = onDone) { Text(stringResource(R.string.ob_skip)) }
        }
    }
}

@Composable
private fun FeatureLine(emoji: String, text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        EmojiBadge(emoji, MaterialTheme.colorScheme.primary, 42.dp)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
