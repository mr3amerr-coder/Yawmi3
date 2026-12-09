package com.yawmi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.yawmi.app.R
import com.yawmi.app.data.Category
import com.yawmi.app.data.Cycle
import com.yawmi.app.data.Priority
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Locale aware formatting. Digits are always 0-9 (what most Arabic users expect in apps). */
object Fmt {
    private fun fmt(p: String): DateTimeFormatter =
        DateTimeFormatter.ofPattern(p, Locale.getDefault()).withDecimalStyle(DecimalStyle.STANDARD)

    fun weekdayDayMonth(d: LocalDate): String = d.format(fmt("EEEE d MMMM"))
    fun dayMonth(d: LocalDate): String = d.format(fmt("d MMM"))
    fun monthYear(d: LocalDate): String = d.format(fmt("LLLL yyyy"))
    fun monthShort(d: LocalDate): String = d.format(fmt("LLL"))
    fun weekdayShort(d: LocalDate): String = d.format(fmt("EEE"))

    fun date(d: LocalDate): String =
        d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()).withDecimalStyle(DecimalStyle.STANDARD))

    fun time(t: LocalTime): String =
        t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()).withDecimalStyle(DecimalStyle.STANDARD))

    fun number(v: Double): String =
        if (abs(v - v.roundToLong().toDouble()) < 0.005) String.format(Locale.US, "%,d", v.roundToLong())
        else String.format(Locale.US, "%,.2f", v)

    fun isArabic(): Boolean = Locale.getDefault().language == "ar"

    fun currency(code: String): String {
        val ar = isArabic()
        return when (code) {
            "EGP" -> if (ar) "ج.م" else "EGP"
            "SAR" -> if (ar) "ر.س" else "SAR"
            "AED" -> if (ar) "د.إ" else "AED"
            "KWD" -> if (ar) "د.ك" else "KWD"
            "QAR" -> if (ar) "ر.ق" else "QAR"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            else -> code
        }
    }

    fun money(v: Double, code: String): String = number(v) + " " + currency(code)
}

val CURRENCIES = listOf("EGP", "SAR", "AED", "KWD", "QAR", "USD", "EUR", "GBP")

/** Accepts Arabic-Indic / Persian digits and both decimal separators. */
fun parseNumber(raw: String): Double? {
    val sb = StringBuilder()
    for (c in raw.trim()) {
        when (c) {
            in '٠'..'٩' -> sb.append('0' + (c - '٠'))
            in '۰'..'۹' -> sb.append('0' + (c - '۰'))
            '٫', '٬', ',' -> if (c == '٫') sb.append('.') // ٫ decimal, others are thousands marks
            '.' -> sb.append('.')
            ' ' -> {}
            else -> sb.append(c)
        }
    }
    return sb.toString().toDoubleOrNull()
}

fun plainNumber(v: Double): String =
    if (abs(v - v.roundToLong().toDouble()) < 0.005) v.roundToLong().toString() else String.format(Locale.US, "%.2f", v)

// ------------------------------------------------------------------------------------------
// Category / enum presentation
// ------------------------------------------------------------------------------------------

fun Category.emoji(): String = when (this) {
    Category.FOOD -> "🍽️"
    Category.GROCERIES -> "🛒"
    Category.TRANSPORT -> "🚗"
    Category.HOME -> "🏠"
    Category.BILLS -> "💡"
    Category.HEALTH -> "💊"
    Category.EDUCATION -> "🎓"
    Category.FUN -> "🎮"
    Category.SHOPPING -> "🛍️"
    Category.SUBSCRIPTIONS -> "🔁"
    Category.FAMILY -> "👨‍👩‍👧"
    Category.OTHER -> "✨"
}

fun Category.color(): Color = when (this) {
    Category.FOOD -> Color(0xFFF97316)
    Category.GROCERIES -> Color(0xFF16A34A)
    Category.TRANSPORT -> Color(0xFF2563EB)
    Category.HOME -> Color(0xFF92400E)
    Category.BILLS -> Color(0xFF7C3AED)
    Category.HEALTH -> Color(0xFFDC2626)
    Category.EDUCATION -> Color(0xFF0891B2)
    Category.FUN -> Color(0xFFDB2777)
    Category.SHOPPING -> Color(0xFFCA8A04)
    Category.SUBSCRIPTIONS -> Color(0xFF4F46E5)
    Category.FAMILY -> Color(0xFF0D9488)
    Category.OTHER -> Color(0xFF64748B)
}

@Composable
fun Category.label(): String = stringResource(
    when (this) {
        Category.FOOD -> R.string.cat_food
        Category.GROCERIES -> R.string.cat_groceries
        Category.TRANSPORT -> R.string.cat_transport
        Category.HOME -> R.string.cat_home
        Category.BILLS -> R.string.cat_bills
        Category.HEALTH -> R.string.cat_health
        Category.EDUCATION -> R.string.cat_education
        Category.FUN -> R.string.cat_fun
        Category.SHOPPING -> R.string.cat_shopping
        Category.SUBSCRIPTIONS -> R.string.cat_subscriptions
        Category.FAMILY -> R.string.cat_family
        Category.OTHER -> R.string.cat_other
    },
)

@Composable
fun Cycle.label(): String = stringResource(
    when (this) {
        Cycle.ONCE -> R.string.cycle_once
        Cycle.WEEKLY -> R.string.cycle_weekly
        Cycle.MONTHLY -> R.string.cycle_monthly
        Cycle.YEARLY -> R.string.cycle_yearly
    },
)

@Composable
fun Priority.label(): String = stringResource(
    when (this) {
        Priority.LOW -> R.string.prio_low
        Priority.NORMAL -> R.string.prio_normal
        Priority.HIGH -> R.string.prio_high
    },
)

fun Priority.color(): Color = when (this) {
    Priority.LOW -> Color(0xFF64748B)
    Priority.NORMAL -> Color(0xFF2563EB)
    Priority.HIGH -> Color(0xFFDC2626)
}

val HABIT_ICONS = listOf(
    "💧", "📖", "🏃", "🧘", "🥗", "😴",
    "🚶", "🦷", "📝", "🎵", "💪", "✨",
)
