package com.yawmi.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yawmi.app.MainActivity
import com.yawmi.app.R
import com.yawmi.app.data.AppData
import com.yawmi.app.data.DataBus
import com.yawmi.app.data.Store
import com.yawmi.app.logic.Kind
import com.yawmi.app.logic.Planned
import com.yawmi.app.logic.briefing
import com.yawmi.app.logic.buildPlan
import com.yawmi.app.logic.daysUntil
import com.yawmi.app.logic.setDoseTaken
import com.yawmi.app.ui.Fmt
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** Applies the language chosen inside the app (the system language is used when it is "system"). */
object LocaleHelper {
    private const val PREFS = "yawmi_prefs"

    fun savedLang(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("lang", "system") ?: "system"

    fun saveLang(ctx: Context, lang: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lang", lang).apply()
    }

    /**
     * Returns a context whose resources use the chosen language. Arabic is always combined with
     * Western digits (0-9) so numbers look the same in formatted strings, dates and the pickers.
     */
    fun wrap(ctx: Context, lang: String = savedLang(ctx)): Context {
        val current = ctx.resources.configuration.locales[0]
        val base = if (lang == "system") current else Locale.forLanguageTag(lang)
        if (lang == "system" && base.language != "ar") return ctx
        val locale = if (base.language == "ar") {
            Locale.Builder().setLocale(base).setUnicodeLocaleKeyword("nu", "latn").build()
        } else {
            base
        }
        Locale.setDefault(locale)
        val cfg = Configuration(ctx.resources.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        return ctx.createConfigurationContext(cfg)
    }
}

/**
 * Schedules local notifications with AlarmManager. Only the next few days are scheduled and the plan
 * is rebuilt after every change, after every alarm, after a reboot and after an app update.
 * Inexact alarms are used on purpose: they need no special permission, so there is no
 * "exact alarm" declaration to make on Google Play.
 */
object Reminders {
    const val DATA_FILE = "yawmi_data.json"

    const val CH_MEDS = "meds"
    const val CH_GENERAL = "general"
    const val CH_BRIEF = "briefing"

    const val ACTION_FIRE = "com.yawmi.app.action.FIRE"
    const val ACTION_TAKEN = "com.yawmi.app.action.TAKEN"

    const val EXTRA_KIND = "kind"
    const val EXTRA_KEY = "key"
    const val EXTRA_TITLE = "title"
    const val EXTRA_DETAIL = "detail"
    const val EXTRA_REF = "ref"
    const val EXTRA_NID = "nid"

    private const val SCHED_PREFS = "yawmi_sched"
    private const val KEY_SET = "keys"

    fun store(ctx: Context): Store = Store(File(ctx.applicationContext.filesDir, DATA_FILE))

    fun ensureChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val meds = NotificationChannel(CH_MEDS, ctx.getString(R.string.ch_meds), NotificationManager.IMPORTANCE_HIGH)
        meds.description = ctx.getString(R.string.ch_meds_desc)
        val general = NotificationChannel(CH_GENERAL, ctx.getString(R.string.ch_general), NotificationManager.IMPORTANCE_DEFAULT)
        general.description = ctx.getString(R.string.ch_general_desc)
        val brief = NotificationChannel(CH_BRIEF, ctx.getString(R.string.ch_brief), NotificationManager.IMPORTANCE_LOW)
        brief.description = ctx.getString(R.string.ch_brief_desc)
        nm.createNotificationChannel(meds)
        nm.createNotificationChannel(general)
        nm.createNotificationChannel(brief)
    }

    fun reschedule(ctx: Context, data: AppData = store(ctx).load()) {
        val app = ctx.applicationContext
        ensureChannels(LocaleHelper.wrap(app, data.settings.lang))
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val sp = app.getSharedPreferences(SCHED_PREFS, Context.MODE_PRIVATE)

        val old = sp.getStringSet(KEY_SET, null)
        if (old != null) {
            for (k in old) {
                val pi = pendingFor(app, k, null, create = false)
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
        }

        val zone = ZoneId.systemDefault()
        val keys = HashSet<String>()
        for (p in buildPlan(data, LocalDateTime.now())) {
            val pi = pendingFor(app, p.key, p, create = true) ?: continue
            val at = p.at.atZone(zone).toInstant().toEpochMilli()
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            keys.add(p.key)
        }
        sp.edit().putStringSet(KEY_SET, keys).apply()
    }

    private fun pendingFor(ctx: Context, key: String, p: Planned?, create: Boolean): PendingIntent? {
        val intent = Intent(ctx, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE)
            .setData(Uri.parse("yawmi://alarm/" + Uri.encode(key)))
        if (p != null) {
            intent.putExtra(EXTRA_KIND, p.kind.name)
            intent.putExtra(EXTRA_KEY, p.key)
            intent.putExtra(EXTRA_TITLE, p.title)
            intent.putExtra(EXTRA_DETAIL, p.detail)
            intent.putExtra(EXTRA_REF, p.refKey)
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or
            (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)
        return PendingIntent.getBroadcast(ctx, 0, intent, flags)
    }
}

/** Builds and posts the notification for one fired alarm. */
object Notifier {

    private fun join(vararg parts: String): String = parts.filter { it.isNotBlank() }.joinToString(" · ")

    @SuppressLint("MissingPermission")
    fun show(base: Context, intent: Intent) {
        val kind = try {
            Kind.valueOf(intent.getStringExtra(Reminders.EXTRA_KIND) ?: return)
        } catch (e: IllegalArgumentException) {
            return
        }
        val key = intent.getStringExtra(Reminders.EXTRA_KEY) ?: return
        val name = intent.getStringExtra(Reminders.EXTRA_TITLE) ?: ""
        val detail = intent.getStringExtra(Reminders.EXTRA_DETAIL) ?: ""
        val ref = intent.getStringExtra(Reminders.EXTRA_REF) ?: ""

        val data = Reminders.store(base).load()
        val ctx = LocaleHelper.wrap(base.applicationContext, data.settings.lang)
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val today = LocalDate.now()
        val id = key.split("|").getOrNull(1)?.toLongOrNull()
        val currency = data.settings.currency

        val content: Triple<String, String, String> = when (kind) {
            Kind.DOSE -> {
                if (ref in data.taken) return
                Triple(Reminders.CH_MEDS, ctx.getString(R.string.n_dose_title), join(name, detail))
            }
            Kind.APPT -> {
                val a = data.appts.firstOrNull { it.id == id } ?: return
                Triple(
                    Reminders.CH_GENERAL,
                    ctx.getString(R.string.n_appt_title, a.title),
                    join(Fmt.date(a.date), Fmt.time(a.time), a.place),
                )
            }
            Kind.BILL -> {
                val p = data.payments.firstOrNull { it.id == id } ?: return
                if (p.paid) return
                val due = try { LocalDate.parse(ref) } catch (e: Exception) { return }
                if (due != p.due) return // bill was edited or paid since this alarm was planned
                val whenText = when (daysUntil(today, due)) {
                    0L -> ctx.getString(R.string.n_bill_due_today)
                    1L -> ctx.getString(R.string.n_bill_due_tomorrow)
                    else -> ctx.getString(R.string.n_bill_due_on, Fmt.dayMonth(due))
                }
                Triple(Reminders.CH_GENERAL, ctx.getString(R.string.n_bill_title), join(p.name, Fmt.money(p.amount, currency), whenText))
            }
            Kind.TASK -> {
                val t = data.tasks.firstOrNull { it.id == id } ?: return
                if (t.done) return
                Triple(Reminders.CH_GENERAL, ctx.getString(R.string.n_task_title), t.title)
            }
            Kind.HABIT -> {
                val h = data.habits.firstOrNull { it.id == id } ?: return
                Triple(Reminders.CH_GENERAL, ctx.getString(R.string.n_habit_title), h.icon + " " + h.name)
            }
            Kind.BRIEFING -> {
                val b = briefing(data, today)
                if (b.isEmpty) return
                val parts = ArrayList<String>()
                if (b.doses > 0) parts.add(ctx.getString(R.string.n_brief_doses, b.doses))
                if (b.appts > 0) parts.add(ctx.getString(R.string.n_brief_appts, b.appts))
                if (b.bills > 0) parts.add(ctx.getString(R.string.n_brief_bills, b.bills))
                if (b.tasks > 0) parts.add(ctx.getString(R.string.n_brief_tasks, b.tasks))
                if (b.habits > 0) parts.add(ctx.getString(R.string.n_brief_habits, b.habits))
                if (b.lowStock > 0) parts.add(ctx.getString(R.string.n_brief_stock, b.lowStock))
                Triple(Reminders.CH_BRIEF, ctx.getString(R.string.n_brief_title), parts.joinToString(" \u2022 "))
            }
        }
        val channel = content.first
        val title = content.second
        val body = content.third

        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val nid = key.hashCode()
        val builder = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF0F766E.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (kind == Kind.DOSE) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(open)

        if (kind == Kind.DOSE) {
            val taken = Intent(ctx, TakenReceiver::class.java)
                .setAction(Reminders.ACTION_TAKEN)
                .setData(Uri.parse("yawmi://taken/" + Uri.encode(ref)))
                .putExtra(Reminders.EXTRA_REF, ref)
                .putExtra(Reminders.EXTRA_NID, nid)
            val takenPi = PendingIntent.getBroadcast(ctx, 0, taken, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            builder.addAction(0, ctx.getString(R.string.n_action_taken), takenPi)
        }

        NotificationManagerCompat.from(ctx).notify(nid, builder.build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            Notifier.show(context, intent)
        } finally {
            // Plan the next few days again (this alarm itself is in the past now).
            Reminders.reschedule(context)
        }
    }
}

/** Handles the "Taken" button on a medication notification without opening the app. */
class TakenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ref = intent.getStringExtra(Reminders.EXTRA_REF) ?: return
        val nid = intent.getIntExtra(Reminders.EXTRA_NID, 0)
        val parts = ref.split("|")
        if (parts.size != 3) return
        val medId = parts[0].toLongOrNull() ?: return
        val date = try { LocalDate.parse(parts[1]) } catch (e: Exception) { return }
        val time = try { LocalTime.parse(parts[2]) } catch (e: Exception) { return }

        val store = Reminders.store(context)
        val next = setDoseTaken(store.load(), medId, date, time, true)
        store.save(next)
        NotificationManagerCompat.from(context).cancel(nid)
        Reminders.reschedule(context, next)
        DataBus.notifyChanged()
    }
}

/** Alarms are cleared by a reboot, an app update or a time zone change, so plan them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.reschedule(context)
    }
}
