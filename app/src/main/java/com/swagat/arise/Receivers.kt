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
        val q = Game.findQuest(s, id) ?: return
        val snooze = intent.getBooleanExtra("snooze", false)
        val min = intent.getIntExtra("min", -1)
        val todayIsQuestDay = LocalDate.now().dayOfWeek.value in q.days
        // a weekly quest only rings during its own week, and only until its target is met
        val cur = Week.plan(s)
        val weeklyLive = q.target == 0 || (cur?.quests?.any { it.id == q.id } == true && Week.count(s, q, cur.weekStart) < q.target)
        if (s.awake && todayIsQuestDay && weeklyLive && Game.isOpen(s, q.id)) {
            Notifier.questReminder(ctx, q, if (min >= 0) min else java.time.LocalTime.now().let { it.hour * 60 + it.minute })
        }
        val stillPlanned = q.target == 0 || listOfNotNull(Week.plan(s, Week.current()), Week.plan(s, Week.next()))
            .any { p -> p.quests.any { it.id == q.id } }
        if (!snooze && min >= 0 && stillPlanned) Alarms.scheduleOne(ctx, q, min) // set the next occurrence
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

/** The System's own alarms: weekly assignment, warnings, bedtime check, weekly judgement. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Repo.init(ctx)
        val kind = runCatching { Alarms.Sys.valueOf(intent.getStringExtra("kind") ?: "") }.getOrNull() ?: return
        if (!Repo.state.value.awake) return
        when (kind) {
            Alarms.Sys.JUDGE, Alarms.Sys.AUTOFILL -> {
                val before = Repo.state.value.plans[Week.current()]
                Repo.refresh(ctx, fromAlarm = true)
                val after = Repo.state.value.plans[Week.current()]
                if (before == null && after?.autoFilled == true) {
                    Notifier.system(ctx, "WEEKLY QUEST ASSIGNED BY THE SYSTEM",
                        "You did not assign one. Last week's quests were reused on HARD.", open = "assign")
                }
                Alarms.scheduleAll(ctx)
            }
            Alarms.Sys.ASSIGN -> {
                Repo.refresh(ctx, fromAlarm = true)
                if (Week.plan(Repo.state.value, Week.next()) == null) {
                    Notifier.system(ctx, "A NEW WEEKLY QUEST HAS ARRIVED",
                        "Review this week, then set next week's goal and quests.", open = "assign")
                }
            }
            Alarms.Sys.WEEK_REMIND -> {
                val s = Repo.state.value
                if (Week.plan(s) == null && Week.current() != Week.first(s)) {
                    Notifier.system(ctx, "WARNING", "This week's quest is not assigned.\nAssign it by 12:00, or the System will assign last week's on HARD.", open = "assign")
                }
            }
            Alarms.Sys.WARN -> {
                val s = Repo.state.value
                val open = Game.questsOn(s).filter { Game.isOpen(s, it.id) }
                if (open.isNotEmpty()) {
                    val left = 24 - java.time.LocalTime.now().hour
                    Notifier.warning(ctx, "${open.size} daily quest${if (open.size > 1) "s" else ""} incomplete. $left hours remain.",
                        "Unfinished: " + open.joinToString(", ") { it.name } + ". Your ${Week.streak(s)}-day streak is at risk.")
                }
            }
            Alarms.Sys.MIDNIGHT -> {
                Repo.refresh(ctx, fromAlarm = true) // new day: widgets and tile move on too
                Widgets.updateAll(ctx)
            }
            Alarms.Sys.BEDTIME -> {
                val s = Repo.state.value
                val open = Week.unresolved(s, Game.today())
                if (open.isNotEmpty()) {
                    Notifier.system(ctx, "QUEST FAILED. STATE YOUR REASON.",
                        open.joinToString(", ") { it.name } + " — still open at lights out.", open = "reason")
                }
            }
        }
        Alarms.scheduleSys(ctx, kind)
    }
}
