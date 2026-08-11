package com.tubeview.util

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Catches any uncaught crash and saves the full stack trace to
 * filesDir/crash_logs/last_crash.txt so it can be viewed/shared from Settings.
 * The app then proceeds with the default handler (normal Android behavior).
 */
object CrashHandler {
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    fun install(context: Context) {
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeCrash(context, throwable)
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrash(context: Context, throwable: Throwable) {
        val dir = File(context.filesDir, "crash_logs").apply { mkdirs() }
        val file = File(dir, "last_crash.txt")
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        pw.println("=== TubeView Crash Report ===")
        pw.println("Time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
        pw.println("Thread: " + Thread.currentThread().name)
        pw.println()
        throwable.printStackTrace(pw)
        var cause = throwable.cause
        var depth = 0
        while (cause != null && depth < 10) {
            pw.println()
            pw.println("Caused by (${depth + 1}):")
            cause.printStackTrace(pw)
            cause = cause.cause
            depth++
        }
        pw.close()
        file.writeText(sw.toString())
        Log.e("CrashHandler", "Crash logged to ${file.absolutePath}")
    }

    fun getCrashLog(context: Context): String? {
        val file = File(File(context.filesDir, "crash_logs"), "last_crash.txt")
        return if (file.exists()) file.readText() else null
    }

    fun clear(context: Context) {
        File(File(context.filesDir, "crash_logs"), "last_crash.txt").delete()
    }
}
