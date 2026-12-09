package com.yawmi.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Converts [AppData] to and from the JSON text that is stored on disk and used for backups. */
object Codec {
    const val SCHEMA = 1

    // ---------- encode ----------

    fun encode(d: AppData): String {
        val root = LinkedHashMap<String, Any?>()
        root["schema"] = SCHEMA
        root["app"] = "yawmi"
        root["meds"] = d.meds.map { m ->
            mapOf(
                "id" to m.id, "name" to m.name, "dosage" to m.dosage,
                "times" to m.times.map { it.toString() },
                "days" to m.days.map { it.name },
                "start" to m.start.toString(), "end" to m.end?.toString(),
                "notes" to m.notes, "pillsLeft" to m.pillsLeft,
                "refillAt" to m.refillAt, "remind" to m.remind,
            )
        }
        root["appts"] = d.appts.map { a ->
            mapOf(
                "id" to a.id, "title" to a.title, "place" to a.place,
                "date" to a.date.toString(), "time" to a.time.toString(),
                "notes" to a.notes, "remindMinutes" to a.remindMinutes,
            )
        }
        root["payments"] = d.payments.map { p ->
            mapOf(
                "id" to p.id, "name" to p.name, "amount" to p.amount,
                "category" to p.category.name, "cycle" to p.cycle.name,
                "due" to p.due.toString(), "anchorDay" to p.anchorDay,
                "remindDays" to p.remindDays, "notes" to p.notes, "paid" to p.paid,
            )
        }
        root["expenses"] = d.expenses.map { e ->
            mapOf(
                "id" to e.id, "title" to e.title, "amount" to e.amount,
                "category" to e.category.name, "date" to e.date.toString(), "note" to e.note,
            )
        }
        root["shopping"] = d.shopping.map { s ->
            mapOf("id" to s.id, "name" to s.name, "qty" to s.qty, "done" to s.done)
        }
        root["tasks"] = d.tasks.map { t ->
            mapOf(
                "id" to t.id, "title" to t.title, "notes" to t.notes,
                "due" to t.due?.toString(), "time" to t.time?.toString(),
                "priority" to t.priority.name, "done" to t.done, "doneOn" to t.doneOn?.toString(),
            )
        }
        root["habits"] = d.habits.map { h ->
            mapOf(
                "id" to h.id, "name" to h.name, "icon" to h.icon,
                "days" to h.days.map { it.name },
                "remindTime" to h.remindTime?.toString(), "created" to h.created.toString(),
            )
        }
        root["taken"] = d.taken.sorted()
        root["habitLogs"] = d.habitLogs.sorted()
        root["water"] = d.water.toSortedMap()
        val s = d.settings
        root["settings"] = mapOf(
            "lang" to s.lang, "theme" to s.theme, "currency" to s.currency,
            "budget" to s.budget, "waterGoal" to s.waterGoal, "glass" to s.glass,
            "briefing" to s.briefing, "briefingTime" to s.briefingTime.toString(),
            "appLock" to s.appLock, "onboarded" to s.onboarded,
        )
        return Json.write(root)
    }

    // ---------- decode ----------

    /** Throws [IllegalArgumentException] when the text is not a valid backup. */
    fun decode(text: String): AppData {
        val root = Json.parse(text).obj() ?: throw IllegalArgumentException("Not a JSON object")
        if (root.containsKey("app") && root.s("app") != "yawmi") throw IllegalArgumentException("Not a Yawmi backup")

        val meds = root.items("meds").mapNotNull { m ->
            val name = m.s("name")
            if (name.isBlank()) return@mapNotNull null
            val times = m.strings("times").mapNotNull { parseTime(it) }.ifEmpty { listOf(LocalTime.of(8, 0)) }
            Medication(
                id = m.l("id", Ids.next()), name = name, dosage = m.s("dosage"),
                times = times.distinct().sorted(),
                days = m.strings("days").mapNotNull { parseDay(it) }.toSet(),
                start = m.date("start") ?: LocalDate.now(), end = m.date("end"),
                notes = m.s("notes"),
                pillsLeft = (m["pillsLeft"] as? Number)?.toInt(),
                refillAt = m.i("refillAt", 5), remind = m.b("remind", true),
            )
        }
        val appts = root.items("appts").mapNotNull { a ->
            val title = a.s("title")
            val date = a.date("date")
            if (title.isBlank() || date == null) return@mapNotNull null
            Appointment(
                id = a.l("id", Ids.next()), title = title, place = a.s("place"),
                date = date, time = a.time("time") ?: LocalTime.of(9, 0),
                notes = a.s("notes"), remindMinutes = a.i("remindMinutes", 60),
            )
        }
        val payments = root.items("payments").mapNotNull { p ->
            val name = p.s("name")
            val due = p.date("due")
            if (name.isBlank() || due == null) return@mapNotNull null
            Payment(
                id = p.l("id", Ids.next()), name = name, amount = p.n("amount", 0.0),
                category = p.en("category", Category.BILLS), cycle = p.en("cycle", Cycle.MONTHLY),
                due = due, anchorDay = p.i("anchorDay", due.dayOfMonth).coerceIn(1, 31),
                remindDays = p.i("remindDays", 1), notes = p.s("notes"), paid = p.b("paid", false),
            )
        }
        val expenses = root.items("expenses").mapNotNull { e ->
            val date = e.date("date") ?: return@mapNotNull null
            Expense(
                id = e.l("id", Ids.next()), title = e.s("title"), amount = e.n("amount", 0.0),
                category = e.en("category", Category.OTHER), date = date, note = e.s("note"),
            )
        }
        val shopping = root.items("shopping").mapNotNull { s ->
            val name = s.s("name")
            if (name.isBlank()) return@mapNotNull null
            ShoppingItem(id = s.l("id", Ids.next()), name = name, qty = s.s("qty"), done = s.b("done", false))
        }
        val tasks = root.items("tasks").mapNotNull { t ->
            val title = t.s("title")
            if (title.isBlank()) return@mapNotNull null
            Task(
                id = t.l("id", Ids.next()), title = title, notes = t.s("notes"),
                due = t.date("due"), time = t.time("time"),
                priority = t.en("priority", Priority.NORMAL), done = t.b("done", false),
                doneOn = t.date("doneOn"),
            )
        }
        val habits = root.items("habits").mapNotNull { h ->
            val name = h.s("name")
            if (name.isBlank()) return@mapNotNull null
            Habit(
                id = h.l("id", Ids.next()), name = name, icon = h.s("icon", "✨"),
                days = h.strings("days").mapNotNull { parseDay(it) }.toSet(),
                remindTime = h.time("remindTime"), created = h.date("created") ?: LocalDate.now(),
            )
        }
        val water = LinkedHashMap<String, Int>()
        for ((k, v) in root["water"].obj() ?: emptyMap()) {
            val n = (v as? Number)?.toInt() ?: continue
            if (parseDate(k) != null && n > 0) water[k] = n
        }
        val so = root["settings"].obj() ?: emptyMap()
        val def = Settings()
        val settings = Settings(
            lang = so.s("lang", def.lang), theme = so.s("theme", def.theme),
            currency = so.s("currency", def.currency), budget = so.n("budget", def.budget),
            waterGoal = so.i("waterGoal", def.waterGoal).coerceIn(250, 10000),
            glass = so.i("glass", def.glass).coerceIn(50, 2000),
            briefing = so.b("briefing", def.briefing),
            briefingTime = so.time("briefingTime") ?: def.briefingTime,
            appLock = so.b("appLock", def.appLock), onboarded = so.b("onboarded", def.onboarded),
        )
        return AppData(
            meds = meds, appts = appts, payments = payments, expenses = expenses,
            shopping = shopping, tasks = tasks, habits = habits,
            taken = root.strings("taken").toSet(), habitLogs = root.strings("habitLogs").toSet(),
            water = water, settings = settings,
        )
    }

    // ---------- helpers ----------

    private fun Any?.obj(): Map<String, Any?>? {
        val m = this as? Map<*, *> ?: return null
        val out = LinkedHashMap<String, Any?>()
        for ((k, v) in m) out[k.toString()] = v
        return out
    }

    private fun Map<String, Any?>.items(key: String): List<Map<String, Any?>> {
        val l = this[key] as? List<*> ?: return emptyList()
        return l.mapNotNull { it.obj() }
    }

    private fun Map<String, Any?>.strings(key: String): List<String> {
        val l = this[key] as? List<*> ?: return emptyList()
        return l.mapNotNull { it as? String }
    }

    private fun Map<String, Any?>.s(key: String, def: String = ""): String = (this[key] as? String) ?: def
    private fun Map<String, Any?>.l(key: String, def: Long): Long = (this[key] as? Number)?.toLong() ?: def
    private fun Map<String, Any?>.i(key: String, def: Int): Int = (this[key] as? Number)?.toInt() ?: def
    private fun Map<String, Any?>.n(key: String, def: Double): Double = (this[key] as? Number)?.toDouble() ?: def
    private fun Map<String, Any?>.b(key: String, def: Boolean): Boolean = (this[key] as? Boolean) ?: def
    private fun Map<String, Any?>.date(key: String): LocalDate? = (this[key] as? String)?.let { parseDate(it) }
    private fun Map<String, Any?>.time(key: String): LocalTime? = (this[key] as? String)?.let { parseTime(it) }

    private inline fun <reified E : Enum<E>> Map<String, Any?>.en(key: String, def: E): E {
        val name = this[key] as? String ?: return def
        return enumValues<E>().firstOrNull { it.name == name } ?: def
    }

    private fun parseDate(s: String): LocalDate? = try { LocalDate.parse(s) } catch (e: Exception) { null }
    private fun parseTime(s: String): LocalTime? = try { LocalTime.parse(s) } catch (e: Exception) { null }
    private fun parseDay(s: String): DayOfWeek? = try { DayOfWeek.valueOf(s) } catch (e: Exception) { null }
}
