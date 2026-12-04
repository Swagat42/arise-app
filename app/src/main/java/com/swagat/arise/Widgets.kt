package com.swagat.arise

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.View
import android.widget.RemoteViews
import java.time.LocalTime

/** Home-screen widget: today's quests with Done buttons, next quest, countdown. */
class QuestWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = Widgets.updateAll(ctx)
}

/** Small widget: rank, level, quests left today. */
class RankWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = Widgets.updateAll(ctx)
}

/** Quick-settings tile: shows the next quest; tap to mark it done. */
class NextQuestTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        Repo.init(this)
        val next = Game.nextQuest(Repo.state.value)
        if (next != null) {
            Repo.toggleDone(this, next.first.id, fromNotification = true)
            Notifier.cancel(this, next.first.id)
        }
        refresh()
    }

    private fun refresh() {
        val t = qsTile ?: return
        Repo.init(this)
        val s = Repo.state.value
        val next = if (s.awake) Game.nextQuest(s) else null
        t.icon = Icon.createWithResource(this, R.drawable.ic_stat_arise)
        t.label = next?.first?.name ?: "ARISE"
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = next?.let { "${Game.hhmm(it.second)} · tap = Done" } ?: "All quests clear"
        t.state = if (next != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}

object Widgets {
    private val ROWS = listOf(
        Triple(R.id.r1, R.id.r1_name, R.id.r1_btn),
        Triple(R.id.r2, R.id.r2_name, R.id.r2_btn),
        Triple(R.id.r3, R.id.r3_name, R.id.r3_btn),
        Triple(R.id.r4, R.id.r4_name, R.id.r4_btn),
        Triple(R.id.r5, R.id.r5_name, R.id.r5_btn),
    )

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 77, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun donePi(ctx: Context, id: String) = PendingIntent.getBroadcast(
        ctx, ("w$id").hashCode(),
        Intent(ctx, ActionReceiver::class.java).setAction(ActionReceiver.DONE).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Redraw every ARISE widget and the tile. Cheap: called after each change. */
    fun updateAll(ctx: Context) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(ctx)
            val s = Repo.state.value
            val q = mgr.getAppWidgetIds(ComponentName(ctx, QuestWidget::class.java))
            if (q.isNotEmpty()) mgr.updateAppWidget(q, questViews(ctx, s))
            val r = mgr.getAppWidgetIds(ComponentName(ctx, RankWidget::class.java))
            if (r.isNotEmpty()) mgr.updateAppWidget(r, rankViews(ctx, s))
        }
        runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, NextQuestTile::class.java)) }
    }

    private fun questViews(ctx: Context, s: GameState): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_quests)
        v.setOnClickPendingIntent(R.id.w_root, openApp(ctx))
        if (!s.awake) {
            v.setTextViewText(R.id.w_title, "SYSTEM")
            v.setTextViewText(R.id.w_next, "Open ARISE to awaken.")
            ROWS.forEach { v.setViewVisibility(it.first, View.GONE) }
            return v
        }
        val quests = Game.questsOn(s)
        val done = quests.count { Game.isDone(s, it.id) }
        v.setTextViewText(R.id.w_title, "DAILY QUEST · $done/${quests.size}")
        v.setTextViewText(R.id.w_day, "DAY ${Game.dayNum(s).coerceAtMost(s.profile.questDays)}/${s.profile.questDays}")
        val next = Game.nextQuest(s)
        v.setTextViewText(R.id.w_next, next?.let { "Next: ${Game.hhmm(it.second)} · ${it.first.name}" } ?: "All daily quests clear.")
        val msLeft = (24L * 3600 - LocalTime.now().toSecondOfDay()) * 1000
        v.setChronometer(R.id.w_count, SystemClock.elapsedRealtime() + msLeft, null, true)
        v.setChronometerCountDown(R.id.w_count, true)

        ROWS.forEachIndexed { i, (row, name, btn) ->
            val quest = quests.getOrNull(i)
            if (quest == null) { v.setViewVisibility(row, View.GONE); return@forEachIndexed }
            v.setViewVisibility(row, View.VISIBLE)
            val isDone = Game.isDone(s, quest.id)
            val skip = Game.skipOf(s, quest.id)
            val time = quest.times.minOrNull()?.let { Game.hhmm(it) + "  " } ?: ""
            v.setTextViewText(name, time + quest.name)
            v.setTextColor(name, when { isDone -> 0xFF5DFFC8.toInt(); skip != null -> 0xFF8AA6C4.toInt(); else -> 0xFFE3F4FF.toInt() })
            v.setTextViewText(btn, when { isDone -> "✓"; skip != null -> "Skipped"; else -> "Done" })
            if (isDone || skip != null) v.setOnClickPendingIntent(btn, openApp(ctx))
            else v.setOnClickPendingIntent(btn, donePi(ctx, quest.id))
        }
        v.setTextViewText(R.id.w_more, if (quests.size > ROWS.size) "+${quests.size - ROWS.size} more in the app" else "Streak ${Week.streak(s)} · Lv ${s.level}")
        return v
    }

    private fun rankViews(ctx: Context, s: GameState): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_rank)
        v.setOnClickPendingIntent(R.id.k_root, openApp(ctx))
        val rank = Game.rankOf(s.level)
        v.setTextViewText(R.id.k_rank, rank)
        v.setTextColor(R.id.k_rank, when (rank) {
            "E" -> 0xFF8FB4D9.toInt(); "D" -> 0xFF5DFFC8.toInt(); "C" -> 0xFF58C8FF.toInt()
            "B" -> 0xFF4D7DFF.toInt(); "A" -> 0xFFC08BFF.toInt(); else -> 0xFFFFFFFF.toInt()
        })
        v.setTextViewText(R.id.k_level, "LV ${s.level}")
        val left = if (s.awake) Game.questsOn(s).count { Game.isOpen(s, it.id) } else 0
        v.setTextViewText(R.id.k_left, if (!s.awake) "ARISE" else if (left == 0) "All clear" else "$left left")
        return v
    }
}
