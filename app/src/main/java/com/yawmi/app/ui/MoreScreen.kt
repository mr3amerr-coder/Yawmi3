package com.yawmi.app.ui

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.yawmi.app.MainViewModel
import com.yawmi.app.R
import java.time.LocalDate

@Composable
fun MoreScreen(
    vm: MainViewModel,
    pad: PaddingValues,
    open: (Dlg?) -> Unit,
    onLanguageChanged: () -> Unit,
    onLockChanged: (Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val s = vm.data.settings

    // ---- strings used from callbacks (toasts) ----
    val tBackupSaved = stringResource(R.string.backup_saved)
    val tBackupFailed = stringResource(R.string.backup_failed)
    val tImported = stringResource(R.string.import_done)
    val tImportFailed = stringResource(R.string.import_failed)
    val tNeedLock = stringResource(R.string.lock_needs_screenlock)
    val tShare = stringResource(R.string.share_app_text, stringResource(R.string.app_name), "https://play.google.com/store/apps/details?id=" + ctx.packageName)

    // ---- state ----
    var notifOk by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    var confirmErase by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showDisclaimer by remember { mutableStateOf(false) }
    var showImportWarn by remember { mutableStateOf(false) }

    // ---- launchers ----
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifOk = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        if (!granted && !notifOk) openNotificationSettings(ctx)
    }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) toast(ctx, if (writeText(ctx, uri, vm.exportJson())) tBackupSaved else tBackupFailed)
    }
    val exportCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) toast(ctx, if (writeText(ctx, uri, vm.exportCsv())) tBackupSaved else tBackupFailed)
    }
    val importJson = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readText(ctx, uri)
            val langBefore = vm.data.settings.lang
            val ok = text != null && vm.importJson(text)
            toast(ctx, if (ok) tImported else tImportFailed)
            // A backup can carry a different language; rebuild the screen so it takes effect now.
            if (ok && vm.data.settings.lang != langBefore) onLanguageChanged()
        }
    }

    val version = remember {
        try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---- brand header ----
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(Brand.Navy, Brand.Teal))),
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
                }
                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.app_tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // ---- appearance ----
        item { SectionTitle(stringResource(R.string.set_appearance)) }
        item {
            YCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.set_theme), style = MaterialTheme.typography.labelLarge)
                    ChoiceChips(
                        options = listOf(
                            "system" to stringResource(R.string.theme_system),
                            "light" to stringResource(R.string.theme_light),
                            "dark" to stringResource(R.string.theme_dark),
                        ),
                        selected = s.theme,
                        onSelect = { v -> vm.updateSettings { it.copy(theme = v) } },
                    )
                    Text(stringResource(R.string.set_language), style = MaterialTheme.typography.labelLarge)
                    ChoiceChips(
                        options = listOf(
                            "system" to stringResource(R.string.lang_system),
                            "en" to "English",
                            "ar" to "العربية",
                        ),
                        selected = s.lang,
                        onSelect = { v ->
                            if (v != s.lang) {
                                vm.updateSettings { it.copy(lang = v) }
                                onLanguageChanged()
                            }
                        },
                    )
                    Text(stringResource(R.string.set_currency), style = MaterialTheme.typography.labelLarge)
                    ChoiceChips(
                        options = CURRENCIES.map { it to (Fmt.currency(it) + if (it.length == 3 && Fmt.currency(it) != it) "  $it" else "") },
                        selected = s.currency,
                        onSelect = { v -> vm.updateSettings { it.copy(currency = v) } },
                    )
                }
            }
        }

        // ---- planning ----
        item { SectionTitle(stringResource(R.string.set_planning)) }
        item {
            ItemRow(
                leading = { EmojiBadge("💰", Brand.Good) },
                title = stringResource(R.string.budget_title),
                subtitle = if (s.budget > 0.0) Fmt.money(s.budget, s.currency) else stringResource(R.string.budget_not_set),
                onClick = { open(Dlg.BudgetDlg) },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("💧", Brand.Teal) },
                title = stringResource(R.string.water_settings),
                subtitle = stringResource(R.string.water_summary, s.waterGoal, s.glass),
                onClick = { open(Dlg.WaterDlg) },
            )
        }

        // ---- notifications ----
        item { SectionTitle(stringResource(R.string.set_notifications)) }
        item {
            YCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledSwitch(
                        label = stringResource(R.string.set_briefing),
                        hint = stringResource(R.string.set_briefing_hint),
                        checked = s.briefing,
                        onChange = { v -> vm.updateSettings { it.copy(briefing = v) } },
                    )
                    if (s.briefing) {
                        TimeField(
                            label = stringResource(R.string.set_briefing_time),
                            time = s.briefingTime,
                            onPick = { t -> if (t != null) vm.updateSettings { it.copy(briefingTime = t) } },
                        )
                    }
                    if (!notifOk) {
                        Text(
                            stringResource(R.string.notif_disabled),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openNotificationSettings(ctx)
                        }) { Text(stringResource(R.string.notif_enable)) }
                    }
                }
            }
        }

        // ---- privacy ----
        item { SectionTitle(stringResource(R.string.set_privacy)) }
        item {
            YCard {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    LabeledSwitch(
                        label = stringResource(R.string.set_app_lock),
                        hint = stringResource(R.string.set_app_lock_hint),
                        checked = s.appLock,
                        onChange = { v ->
                            val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                            if (v && !km.isDeviceSecure) {
                                toast(ctx, tNeedLock)
                            } else {
                                vm.updateSettings { it.copy(appLock = v) }
                                onLockChanged(v)
                            }
                        },
                    )
                }
            }
        }

        // ---- data ----
        item { SectionTitle(stringResource(R.string.set_data)) }
        item {
            ItemRow(
                leading = { EmojiBadge("💾", MaterialTheme.colorScheme.primary) },
                title = stringResource(R.string.backup_export),
                subtitle = stringResource(R.string.backup_export_hint),
                onClick = { exportJson.launch("yawmi-backup-" + LocalDate.now() + ".json") },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("📥", MaterialTheme.colorScheme.primary) },
                title = stringResource(R.string.backup_import),
                subtitle = stringResource(R.string.backup_import_hint),
                onClick = { showImportWarn = true },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("📊", MaterialTheme.colorScheme.primary) },
                title = stringResource(R.string.export_csv),
                subtitle = stringResource(R.string.export_csv_hint),
                onClick = { exportCsv.launch("yawmi-expenses-" + LocalDate.now() + ".csv") },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("🗑️", MaterialTheme.colorScheme.error) },
                title = stringResource(R.string.erase_all),
                subtitle = stringResource(R.string.erase_all_hint),
                onClick = { confirmErase = true },
            )
        }

        // ---- about ----
        item { SectionTitle(stringResource(R.string.set_about)) }
        item {
            ItemRow(
                leading = { EmojiBadge("⚕️", MaterialTheme.colorScheme.tertiary) },
                title = stringResource(R.string.disclaimer_title),
                subtitle = stringResource(R.string.disclaimer_short),
                onClick = { showDisclaimer = true },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("🔒", MaterialTheme.colorScheme.tertiary) },
                title = stringResource(R.string.privacy_title),
                subtitle = stringResource(R.string.privacy_short),
                onClick = { showPrivacy = true },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("⭐", Brand.Amber) },
                title = stringResource(R.string.rate_app),
                onClick = { openStore(ctx) },
            )
        }
        item {
            ItemRow(
                leading = { EmojiBadge("💌", Brand.Coral) },
                title = stringResource(R.string.share_app),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tShare)
                    ctx.startActivity(Intent.createChooser(send, null))
                },
            )
        }
        item {
            Text(
                stringResource(R.string.version_line, stringResource(R.string.app_name), version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    // ---- dialogs ----
    if (confirmErase) {
        ConfirmDialog(
            message = stringResource(R.string.erase_confirm),
            confirmLabel = stringResource(R.string.erase_all),
            onConfirm = {
                vm.eraseAll()
                confirmErase = false
            },
            onDismiss = { confirmErase = false },
        )
    }
    if (showImportWarn) {
        ConfirmDialog(
            message = stringResource(R.string.import_warning),
            confirmLabel = stringResource(R.string.backup_import),
            onConfirm = {
                showImportWarn = false
                importJson.launch(arrayOf("*/*"))
            },
            onDismiss = { showImportWarn = false },
        )
    }
    if (showPrivacy) InfoDialog(stringResource(R.string.privacy_title), stringResource(R.string.privacy_text)) { showPrivacy = false }
    if (showDisclaimer) InfoDialog(stringResource(R.string.disclaimer_title), stringResource(R.string.disclaimer_text)) { showDisclaimer = false }
}

@Composable
fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(text, style = MaterialTheme.typography.bodyMedium) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

private fun toast(ctx: Context, msg: String) {
    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
}

private fun writeText(ctx: Context, uri: Uri, text: String): Boolean = try {
    ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
} catch (e: Exception) {
    false
}

private fun readText(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.openInputStream(uri)?.use { input ->
        val bytes = input.readBytes()
        if (bytes.size > 10 * 1024 * 1024) null else String(bytes, Charsets.UTF_8)
    }
} catch (e: Exception) {
    null
}

private fun openNotificationSettings(ctx: Context) {
    try {
        val i = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, ctx.packageName)
        ctx.startActivity(i)
    } catch (e: Exception) {
        // nothing sensible to do
    }
}

private fun openStore(ctx: Context) {
    val pkg = ctx.packageName
    try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
    } catch (e: Exception) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
        } catch (e2: Exception) {
            // no browser or store installed
        }
    }
}
