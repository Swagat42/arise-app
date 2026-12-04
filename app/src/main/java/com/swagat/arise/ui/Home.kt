package com.swagat.arise.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.swagat.arise.Game
import com.swagat.arise.GameState
import com.swagat.arise.Quest
import com.swagat.arise.Repo
import com.swagat.arise.Week
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun Home(s: GameState, onSettings: () -> Unit, onAssign: (String) -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) { while (true) { now = LocalTime.now(); delay(1000) } }
    var skipping by remember { mutableStateOf<Quest?>(null) }

    val today = Game.today()
    val quests = Game.questsOn(s)
    val doneCount = quests.count { Game.isDone(s, it.id) }
    val secsLeft = 24 * 3600 - now.toSecondOfDay()
    val countdown = "%02d:%02d:%02d".format(secsLeft / 3600, secsLeft / 60 % 60, secsLeft % 60)
    val openLeft = quests.count { Game.isOpen(s, it.id) }

    SysBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {

            // top bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("SYSTEM", style = T.head.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.Glow))
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("Today ends in", style = T.dim)
                    Text(countdown, style = T.num.copy(fontSize = 18.sp, color = if (secsLeft < 3 * 3600 && openLeft > 0) C.Red else C.Ink))
                }
                Spacer(Modifier.width(10.dp))
                SysButton("⚙", onSettings, kind = Kind.Normal)
            }

            RankCard(s)

            // next quest
            Game.nextQuest(s)?.let { (q, m) ->
                val mins = m - (now.hour * 60 + now.minute)
                SysWindow {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (mins > 0) "NEXT QUEST · IN ${if (mins >= 60) "${mins / 60} H ${mins % 60} M" else "$mins M"}" else "QUEST WAITING",
                                style = T.label,
                            )
                            Text("${Game.hhmm(m)} · ${q.name}", style = T.body.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp))
                            Text("+${Game.questXp(q)} EXP · +1 ${q.stat}", style = T.dim)
                        }
                    }
                }
            }

            // daily quests
            SysWindow(title = "DAILY QUEST") {
                Text("$doneCount / ${quests.size} DONE  ·  STREAK ${Week.streak(s)}", style = T.label.copy(color = if (doneCount == quests.size && quests.isNotEmpty()) C.Ok else C.Glow), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                if (quests.isEmpty()) Text("No quests today. Rest, Player.", style = T.dim)
                quests.forEach { q ->
                    QuestRow(
                        q, s,
                        onDone = { Repo.toggleDone(ctx, q.id) },
                        onSkip = { skipping = q },
                        onUnskip = { Repo.update(ctx) { st -> st.copy(skips = st.skips + (today to (st.skips[today].orEmpty() - q.id))) } },
                    )
                }
            }

            WeeklySection(s, onAssign)

            // log
            SysWindow(title = "SYSTEM LOG") {
                if (s.log.isEmpty()) Text("The System has nothing to report.", style = T.dim)
                s.log.take(10).forEach { l ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(if (l.date == today) l.time else l.date.drop(5), style = T.dim.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.width(52.dp))
                        Text(l.msg, style = T.body.copy(fontSize = 14.sp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    skipping?.let { q ->
        Dialog(onDismissRequest = { skipping = null }) {
            SkipReasonWindow(q.name, onConfirm = { r -> Repo.skip(ctx, q.id, r); skipping = null }, onCancel = { skipping = null })
        }
    }
}

@Composable
private fun RankCard(s: GameState) {
    val rank = Game.rankOf(s.level)
    val rc = C.rank(rank)
    val need = Game.xpNeed(s.level)
    val next = Game.nextRank(s.level)
    SysWindow(accent = rc) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(52.dp).rotate(45f).border(2.dp, rc, RectangleShape).background(rc.copy(alpha = .15f)))
                Text(rank, style = T.head.copy(fontSize = 30.sp, letterSpacing = 0.sp, fontWeight = FontWeight.ExtraBold))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("$rank-RANK", style = T.head.copy(fontSize = 22.sp, color = rc, fontWeight = FontWeight.ExtraBold))
                Text("Lv ${s.level} · ${Game.titleOf(s.level)} · ${s.profile.name}", style = T.dim)
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("EXP to Lv ${s.level + 1}", style = T.dim, modifier = Modifier.weight(1f))
                    Text("${s.xp} / $need", style = T.dim.copy(fontWeight = FontWeight.SemiBold))
                }
                Spacer(Modifier.height(3.dp))
                Bar(s.xp.toFloat() / need)
                Spacer(Modifier.height(6.dp))
                val day = Game.dayNum(s).coerceAtMost(s.profile.questDays)
                Text(
                    "Day $day of ${s.profile.questDays}" + (next?.let { " · ${it.second}-Rank at Lv ${it.first}" } ?: ""),
                    style = T.dim,
                )
            }
        }
    }
}

@Composable
private fun QuestRow(q: Quest, s: GameState, onDone: () -> Unit, onSkip: () -> Unit, onUnskip: () -> Unit) {
    val done = Game.isDone(s, q.id)
    val skip = Game.skipOf(s, q.id)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                q.times.minOrNull()?.let { Game.hhmm(it) } ?: "—",
                style = T.num.copy(fontSize = 13.sp, color = C.Dim),
                modifier = Modifier.width(50.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    q.name,
                    style = T.body.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = when { done -> C.Ok; skip != null -> C.Dim; else -> C.Ink },
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tag(q.area)
                    Text("+${Game.questXp(q)} EXP · ${q.stat}", style = T.dim)
                }
                if (skip != null) Text("Skipped — ${skip.reason}${if (skip.excused) " (excused)" else ""}", style = T.dim.copy(color = C.RedSoft))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.padding(start = 50.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                done -> SysButton("✓ Done", onDone, Modifier.weight(1f), Kind.Done)
                skip != null -> SysButton("Undo skip", onUnskip, Modifier.weight(1f), Kind.Normal)
                else -> {
                    SysButton("Done", onDone, Modifier.weight(1.4f), Kind.Primary)
                    SysButton("Skip", onSkip, Modifier.weight(1f), Kind.Normal)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Glow.copy(alpha = .1f)))
    }
}
