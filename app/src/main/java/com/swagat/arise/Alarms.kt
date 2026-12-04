package com.swagat.arise

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Reminders are Android system alarms. The app does not run in the background:
 * Android wakes it at each reminder time for about a second, then it sleeps again.
 */
object Alarms {
    private const val PREFS = "alarms"
    private const val KEY = "scheduled"

    private fun am(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    fun canExact(ctx: Context) = Build.VERSION.SDK_INT < 31 || am(ctx).canScheduleExactAlarms()

    private fun reminderIntent(ctx: Context, questId: String, minute: Int) =
        Intent(ctx, ReminderReceiver::class.java)
            .setData(Uri.parse("arise://quest/$questId/$minute"))
            .putExtra("id", questId)
            .putExtra("min", minute)

    private fun pi(ctx: Context, intent: Intent, flags: Int = 0): PendingIntent? =
        PendingIntent.getBroadcast(ctx, 0, intent, flags or PendingIntent.FLAG_IMMUTABLE)

    private fun setAt(ctx: Context, at: Long, p: PendingIntent) {
        val am = am(ctx)
        if (canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
    }

    /** Next moment this quest's reminder should ring, on one of its days. */
    fun nextTime(q: Quest, minute: Int, from: LocalDateTime = LocalDateTime.now()): Long? {
        if (q.days.isEmpty()) return null
        val t = LocalTime.of(minute / 60, minute % 60)
        for (i in 0..7) {
            val d: LocalDate = from.toLocalDate().plusDays(i.toLong())
            val at = LocalDateTime.of(d, t)
            if (d.dayOfWeek.value in q.days && at.isAfter(from)) {
                return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun scheduleOne(ctx: Context, q: Quest, minute: Int) {
        val at = nextTime(q, minute) ?: return
        val p = pi(ctx, reminderIntent(ctx, q.id, minute), PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAt(ctx, at, p)
    }

    /** Cancel every reminder set before, then set one alarm per quest time. Call after any quest edit. */
    fun scheduleAll(ctx: Context) {
        Repo.init(ctx)
        val s = Repo.state.value
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getStringSet(KEY, emptySet()).orEmpty().forEach { key ->
            val id = key.substringBefore("|")
            val min = key.substringAfter("|").toIntOrNull() ?: return@forEach
            pi(ctx, reminderIntent(ctx, id, min), PendingIntent.FLAG_NO_CREATE)?.let {
                am(ctx).cancel(it); it.cancel()
            }
        }
        val keys = mutableSetOf<String>()
        if (s.awake) {
            s.quests.forEach { q -> q.times.forEach { m -> scheduleOne(ctx, q, m); keys += "${q.id}|$m" } }
        }
        prefs.edit().putStringSet(KEY, keys).apply()
    }

    fun snooze(ctx: Context, questId: String, minutes: Int = 15) {
        val i = Intent(ctx, ReminderReceiver::class.java)
            .setData(Uri.parse("arise://snooze/$questId"))
            .putExtra("id", questId)
            .putExtra("snooze", true)
        val p = pi(ctx, i, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        setAt(ctx, System.currentTimeMillis() + minutes * 60_000L, p)
    }
}
