package com.swagat.arise

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** A System window the app should pop up (level up, rank up...). */
data class Popup(val title: String, val body: String)

/** Holds the one save file on the phone (app-private storage) and the live state. */
object Repo {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state
    val popup = MutableStateFlow<Popup?>(null)
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "arise.json")
        file = f
        _state.value = runCatching { json.decodeFromString(GameState.serializer(), f.readText()) }
            .getOrNull() ?: GameState()
    }

    @Synchronized
    fun update(ctx: Context, change: (GameState) -> GameState): GameState {
        init(ctx)
        var s = change(_state.value)
        val t = Game.today()
        if (s.awake && s.levelLog[t] != s.level) s = s.copy(levelLog = s.levelLog + (t to s.level))
        _state.value = s
        save()
        Widgets.updateAll(ctx.applicationContext)
        return s
    }

    private fun save() {
        val f = file ?: return
        val tmp = File(f.parentFile, "arise.json.tmp")
        tmp.writeText(json.encodeToString(GameState.serializer(), _state.value))
        if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
    }

    /** Done / undo, from the app or from a notification button. */
    fun toggleDone(ctx: Context, id: String, fromNotification: Boolean = false) {
        var result: Game.Result? = null
        update(ctx) { s -> Game.toggleDone(s, id).also { result = it }.state }
        val r = result ?: return
        if (r.levelUp != null) {
            val body = buildString {
                append("You have reached Level ${r.levelUp}.")
                if (r.title != null) append("\nNew title acquired: ${r.title}")
                if (r.rankUp != null) append("\nYou are now a ${r.rankUp}-Rank Hunter.")
            }
            val title = if (r.rankUp != null) "RANK UP" else "LEVEL UP!"
            popup.value = Popup(title, body)
            if (fromNotification) Notifier.system(ctx, title, body)
        }
    }

    fun skip(ctx: Context, id: String, reason: String, date: String = Game.today()) {
        update(ctx) { Game.skip(it, id, reason, date) }
    }

    /**
     * Judge finished weeks, auto-fill a missing plan, etc. In the app the results pop up;
     * from an alarm they arrive as notifications (the Penalty Zone takes over the screen).
     */
    fun refresh(ctx: Context, fromAlarm: Boolean = false) {
        val events = mutableListOf<SysEvent>()
        update(ctx) { Week.rollover(it, events) }
        if (events.isEmpty()) return
        val shown = events.filter { !it.penalty } // the Penalty Zone has its own screen
        if (!fromAlarm) shown.lastOrNull()?.let { popup.value = Popup(it.title, it.body) }
        if (fromAlarm) {
            events.forEach { e ->
                if (e.penalty) Notifier.penalty(ctx, e.body) else Notifier.system(ctx, e.title, e.body)
            }
        }
    }

    fun savePlan(ctx: Context, plan: WeekPlan) {
        update(ctx) { s ->
            val fresh = s.plans[plan.weekStart] == null
            Game.log(s.copy(plans = s.plans + (plan.weekStart to plan)),
                if (fresh) "Weekly quest assigned for the week of ${plan.weekStart}." else "Weekly quest updated.")
        }
        Alarms.scheduleAll(ctx)
    }

    fun survivePenalty(ctx: Context) {
        update(ctx) { Game.log(it.copy(penalty = null), "Survived the Penalty Zone.") }
        Notifier.cancelPenalty(ctx)
    }

    fun saveCheckIn(ctx: Context, c: CheckIn) {
        var levelUp: Int? = null
        update(ctx) { s ->
            val ws = Week.current()
            val first = s.checkins[ws] == null
            val s1 = s.copy(checkins = s.checkins + (ws to c))
            if (!first) s1 else {
                val r = Game.gainXp(Game.log(s1, "Weekly check-in logged${c.weight?.let { ": $it kg" } ?: ""}. +20 EXP."), 20)
                levelUp = r.levelUp
                r.state
            }
        }
        levelUp?.let { popup.value = Popup("LEVEL UP!", "You have reached Level $it.") }
    }
}
