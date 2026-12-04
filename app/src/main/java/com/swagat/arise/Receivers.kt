package com.swagat.arise

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate

/** Fires at a quest's reminder time. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Repo.init(ctx)
        val s = Repo.state.value
        val id = intent.getStringExtra("id") ?: return
        val q = s.quests.find { it.id == id } ?: return
        val snooze = intent.getBooleanExtra("snooze", false)
        val min = intent.getIntExtra("min", -1)
        val todayIsQuestDay = LocalDate.now().dayOfWeek.value in q.days
        if (s.awake && todayIsQuestDay && Game.isOpen(s, q.id)) {
            Notifier.questReminder(ctx, q, if (min >= 0) min else java.time.LocalTime.now().let { it.hour * 60 + it.minute })
        }
        if (!snooze && min >= 0) Alarms.scheduleOne(ctx, q, min) // set the next occurrence
    }
}

/** Buttons on the reminder notification. Skip opens SkipActivity instead. */
class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val DONE = "com.swagat.arise.DONE"
        const val SNOOZE = "com.swagat.arise.SNOOZE"
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        Repo.init(ctx)
        when (intent.action) {
            DONE -> if (!Game.isDone(Repo.state.value, id)) Repo.toggleDone(ctx, id, fromNotification = true)
            SNOOZE -> Alarms.snooze(ctx, id)
        }
        Notifier.cancel(ctx, id)
    }
}

/** After a restart (or app update, or time change) Android forgets alarms, so set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Alarms.scheduleAll(ctx)
    }
}
