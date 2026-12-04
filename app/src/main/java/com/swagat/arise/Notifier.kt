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

/** Builds the System's notifications. Each event type has its own channel (and sound). */
object Notifier {
    private const val SYSTEM = "system"
    private fun questChannel(v: Int) = "quest_v$v"
    const val GLOW = 0xFF58C8FF.toInt()

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun canPost(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return nm(ctx).areNotificationsEnabled()
    }

    /**
     * Android fixes a channel's sound once it is created, so a new sound = a new channel version.
     * Old versions are deleted.
     */
    fun ensureChannels(ctx: Context) {
        Repo.init(ctx)
        val s = Repo.state.value
        val nm = nm(ctx)
        if (nm.getNotificationChannel(SYSTEM) == null) {
            nm.createNotificationChannel(
                NotificationChannel(SYSTEM, "System messages", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Level up, rank up and other System notices"
                    lightColor = GLOW
                    enableLights(true)
                }
            )
        }
        val id = questChannel(s.soundVersion)
        nm.notificationChannels.filter { it.id.startsWith("quest_v") && it.id != id }
            .forEach { nm.deleteNotificationChannel(it.id) }
        if (nm.getNotificationChannel(id) == null) {
            val sound = s.reminderSound?.let { Uri.parse(it) } ?: Settings.System.DEFAULT_NOTIFICATION_URI
            val attrs = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(if (s.ringOnSilent) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                .build()
            nm.createNotificationChannel(
                NotificationChannel(id, "Quest reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminders at the times you set for each quest"
                    setSound(sound, attrs)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 180, 120, 180)
                    lightColor = GLOW
                    enableLights(true)
                }
            )
        }
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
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
        val n = Notification.Builder(ctx, questChannel(s.soundVersion))
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(GLOW)
            .setContentTitle("[QUEST] ${q.name}")
            .setContentText("The quest has begun. Reward: +${Game.questXp(q)} EXP, +1 ${q.stat}.")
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

    fun system(ctx: Context, title: String, body: String) {
        if (!canPost(ctx)) return
        ensureChannels(ctx)
        val n = Notification.Builder(ctx, SYSTEM)
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(GLOW)
            .setContentTitle(title)
            .setContentText(body.lineSequence().first())
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true)
            .build()
        nm(ctx).notify(title.hashCode(), n)
    }

    fun cancel(ctx: Context, questId: String) = nm(ctx).cancel(notifId(questId))
}
