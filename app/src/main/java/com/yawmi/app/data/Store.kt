package com.yawmi.app.data

import java.io.File

/**
 * File backed persistence. The file is the single source of truth: the UI and the background
 * receivers (reminders, "taken" notification action) all read and write through it.
 */
class Store(private val file: File) {

    /** Returns stored data, or defaults when there is nothing (or nothing readable) yet. */
    fun load(): AppData {
        if (!file.exists()) return AppData()
        return try {
            Codec.decode(file.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            // Keep the unreadable file for recovery instead of silently destroying it.
            try {
                file.copyTo(File(file.parentFile, file.name + ".corrupt"), overwrite = true)
            } catch (ignored: Exception) {
            }
            AppData()
        }
    }

    /** Atomic write: write a temp file, then rename over the real one. */
    @Synchronized
    fun save(data: AppData) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(Codec.encode(data), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) {
                file.writeText(Codec.encode(data), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }
}

/** Lets background receivers tell a live UI that the stored data changed. */
object DataBus {
    @Volatile
    var listener: (() -> Unit)? = null

    fun notifyChanged() {
        listener?.invoke()
    }
}
