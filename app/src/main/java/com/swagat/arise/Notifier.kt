package com.swagat.arise

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Builds the System's notifications. Each event has its own channel, so each can have its own
 * sound (a phone sound or your own audio file / voice clip).
 */
object Notifier {
    const val REMINDER = "reminder"
    const val WARNING = "warning"
    const val PENALTY = "penalty"
    const val SYSTEM = "system"
    val EVENTS = listOf(REMINDER, WARNING, PENALTY, SYSTEM)
    val EVENT_LABEL = mapOf(
        REMINDER to "Quest reminders",
        WARNING to "21:00 warning",
        PENALTY to "Penalty Zone",
        SYSTEM to "System messages (level up, weekly quest)",
    )

    const val GLOW = 0xFF58C8FF.toInt()
    private const val RED = 0xFFFF3D52.toInt()
    private const val WARN_ID = 9001
    private const val PENALTY_ID = 9002
    private const val TEST_ID = 9003

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    /** Reminder keeps its old channel name so existing installs carry over. */
    fun channelId(event: String, v: Int) = if (event == REMINDER) "quest_v$v" else "${event}_v$v"

    fun soundUri(s: GameState, event: String): Uri {
        val custom = if (event == REMINDER) s.reminderSound else s.sounds[event]
        return custom?.let { Uri.parse(it) }
            ?: if (event == PENALTY) Settings.System.DEFAULT_ALARM_ALERT_URI else Settings.System.DEFAULT_NOTIFICATION_URI
    }

    fun canPost(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return nm(ctx).areNotificationsEnabled()
    }

    /**
     * Android fixes a channel's sound once it is created, so a new sound = a new channel version.
     * Every old ARISE channel is deleted.
     */
    fun ensureChannels(ctx: Context) {
        Repo.init(ctx)
        val s = Repo.state.value
        val nm = nm(ctx)
        val wanted = EVENTS.associateBy { channelId(it, s.soundVersion) }
        nm.notificationChannels.filter { it.id !in wanted.keys }.forEach { nm.deleteNotificationChannel(it.id) }
        wanted.forEach { (id, event) ->
            if (nm.getNotificationChannel(id) != null) return@forEach
            val alarm = event == PENALTY || (s.ringOnSilent && (event == REMINDER || event == WARNING))
            val attrs = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                .build()
            nm.createNotificationChannel(
                NotificationChannel(id, EVENT_LABEL[event], NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(soundUri(s, event), attrs)
                    enableVibration(true)
                    vibrationPattern = if (event == PENALTY) longArrayOf(0, 600, 300, 600, 300, 600) else longArrayOf(0, 180, 120, 180)
                    lightColor = if (event == PENALTY || event == WARNING) RED else GLOW
                    enableLights(true)
                }
            )
        }
    }

    private fun chan(event: String) = channelId(event, Repo.state.value.soundVersion)

    private fun openApp(ctx: Context, open: String? = null): PendingIntent = PendingIntent.getActivity(
        ctx, (open ?: "home").hashCode(),
        Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("open", open),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun notifId(questId: String) = questId.hashCode()

    fun questReminder(ctx: Context, q: Quest, minute: Int) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val s = Repo.state.value
        val nid = notifId(q.id)
        val done = PendingIntent.getBroadcast(
            ctx, nid, Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.DONE).putExtra("id", q.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            ctx, nid + 1, Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.SNOOZE).putExtra("id", q.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val skip = PendingIntent.getActivity(
            ctx, nid + 2, Intent(ctx, SkipActivity::class.java).putExtra("id", q.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(ctx, chan(REMINDER))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(GLOW)
            .setContentTitle(if (q.target > 0) "[WEEKLY QUEST] ${q.name}" else "[QUEST] ${q.name}")
            .setContentText(
                if (q.target > 0) "${Week.count(s, q, Week.current())} of ${q.target} this week. Reward: +${Game.questXp(q)} EXP."
                else "The quest has begun. Reward: +${Game.questXp(q)} EXP, +1 ${q.stat}."
            )
            .setSubText(Game.hhmm(minute))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "✓ Done", done).build())
            .addAction(Notification.Action.Builder(null, "Snooze 15 m", snooze).build())
            .addAction(Notification.Action.Builder(null, "Skip", skip).build())
            .build()
        nm(ctx).notify(nid, n)
    }

    fun system(ctx: Context, title: String, body: String, open: String? = null) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, chan(SYSTEM))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(GLOW)
            .setContentTitle(title)
            .setContentText(body.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp(ctx, open))
            .setAutoCancel(true)
            .build()
        nm(ctx).notify(title.hashCode(), n)
    }

    /** 21:00 warning. */
    fun warning(ctx: Context, title: String, body: String) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, chan(WARNING))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(RED)
            .setContentTitle("WARNING: $title")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        nm(ctx).notify(WARN_ID, n)
    }

    /** Penalty Zone: wakes the screen and takes it over, like an incoming call. */
    fun penalty(ctx: Context, body: String) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val open = openApp(ctx, "penalty")
        val n = Notification.Builder(ctx, chan(PENALTY))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(RED)
            .setContentTitle("PENALTY ZONE")
            .setContentText(body.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setOngoing(true)
            .build()
        nm(ctx).notify(PENALTY_ID, n)
    }

    fun cancelPenalty(ctx: Context) = nm(ctx).cancel(PENALTY_ID)

    /** Plays an event's sound with a harmless sample notification. */
    fun test(ctx: Context, event: String) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, chan(event))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(if (event == PENALTY || event == WARNING) RED else GLOW)
            .setContentTitle("TEST · ${EVENT_LABEL[event]}")
            .setContentText("This is how the System will sound.")
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .build()
        nm(ctx).cancel(TEST_ID)
        nm(ctx).notify(TEST_ID, n)
    }

    fun cancel(ctx: Context, questId: String) = nm(ctx).cancel(notifId(questId))
}
