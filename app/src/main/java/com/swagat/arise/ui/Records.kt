package com.swagat.arise.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.Game
import com.swagat.arise.GameState
import com.swagat.arise.Month
import com.swagat.arise.Repo
import com.swagat.arise.Week
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val D = DateTimeFormatter.ofPattern("d MMM")

@Composable
fun RecordsScreen(s: GameState, onOpenMonth: (Int) -> Unit) {
    SysBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("RECORDS", style = T.head.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.Glow))
            CalendarWindow(s)
            SysWindow(title = "MONTHLY EVALUATIONS") {
                val fin = Month.finished(s)
                (1..Month.periods(s)).forEach { k ->
                    val (from, to) = Month.range(s, k)
                    val done = k in fin
                    val e = if (done || k == Month.current(s)) Month.evaluate(s, k) else null
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradeGem(e?.grade ?: "?", 40, if (e == null) C.Dim else C.rank(e.grade))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("MONTH $k", style = T.head.copy(fontSize = 15.sp))
                            Text("${from.format(D)} – ${to.format(D)}" + when {
                                done -> " · complete"
                                e != null -> " · in progress"
                                else -> " · locked"
                            }, style = T.dim)
                        }
                        if (e != null) SysButton(if (done) "Open" else "Preview", { onOpenMonth(k) }, kind = Kind.Normal)
                    }
                }
            }
            SysWindow(title = "SYSTEM LOG") {
                if (s.log.isEmpty()) Text("The System has nothing to report.", style = T.dim)
                s.log.take(40).forEach { l ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(l.date.drop(5) + " " + l.time, style = T.dim.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.width(92.dp))
                        Text(l.msg, style = T.body.copy(fontSize = 14.sp))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun GradeGem(grade: String, sizeDp: Int, color: Color) {
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size((sizeDp * 0.68f).dp).rotate(45f).border(1.5.dp, color, RectangleShape).background(color.copy(alpha = .15f)))
        Text(grade, style = T.head.copy(fontSize = (sizeDp * 0.36f).sp, letterSpacing = 0.sp, fontWeight = FontWeight.ExtraBold))
    }
}

@Composable
private fun CalendarWindow(s: GameState) {
    val start = Month.start(s)
    val end = start.plusDays(s.profile.questDays.toLong() - 1)
    val today = LocalDate.now()
    val first = Week.startOf(start)
    val weeks = ((end.toEpochDay() - first.toEpochDay()) / 7 + 1).toInt()
    SysWindow(title = "RECORD") {
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = T.dim.copy(fontSize = 11.sp), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(4.dp))
        for (w in 0 until weeks) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0..6) {
                    val d = first.plusDays((w * 7 + i).toLong())
                    val out = d.isBefore(start) || d.isAfter(end)
                    val fill = when {
                        out -> Color.Transparent
                        d.isAfter(today) -> C.Glow.copy(alpha = .07f)
                        Week.perfectDay(s, d) -> C.Glow
                        Week.clearDay(s, d) == true -> Color(0xFF1F5FC4)
                        d == today -> C.Glow.copy(alpha = .07f)
                        Week.clearDay(s, d) == null -> C.Dim.copy(alpha = .25f)
                        else -> C.Red.copy(alpha = .65f)
                    }
                    Box(
                        Modifier.weight(1f).aspectRatio(1f)
                            .then(if (out) Modifier else Modifier.border(if (d == today) 1.5.dp else 1.dp, if (d == today) Color.White else C.Glow.copy(alpha = .14f), RectangleShape))
                            .background(fill),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!out && d.dayOfMonth == 1) Text(d.format(DateTimeFormatter.ofPattern("MMM")), style = T.dim.copy(fontSize = 8.sp, color = Color.White))
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(C.Glow, "All done"); Legend(Color(0xFF1F5FC4), "Done + excused"); Legend(C.Red.copy(alpha = .65f), "Missed")
        }
    }
}

@Composable
private fun Legend(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(11.dp).background(c))
        Spacer(Modifier.width(5.dp))
        Text(label, style = T.dim.copy(fontSize = 12.sp))
    }
}

/** The end-of-month report. Opens by itself when a 30-day period ends. */
@Composable
fun MonthlyEvalScreen(s: GameState, k: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val e = Month.evaluate(s, k)
    val final = k == Month.periods(s)
    val finished = k in Month.finished(s)
    var next by remember { mutableStateOf(s.monthGoals[k + 1] ?: "") }
    val prevE = if (k > 1) Month.evaluate(s, k - 1) else null
    val firstView = finished && k !in s.monthsSeen
    fun close() {
        Repo.update(ctx) { st ->
            var n = st
            if (finished && k !in n.monthsSeen) n = Game.log(n.copy(monthsSeen = n.monthsSeen + k), "Monthly evaluation, month $k: grade ${e.grade}.")
            if (next.isNotBlank()) n = n.copy(monthGoals = n.monthGoals + ((k + 1) to next.trim()))
            n
        }
        onClose()
    }
    BackHandler(enabled = !firstView) { onClose() }

    SysBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SysWindow(title = if (finished) "MONTHLY EVALUATION" else "MONTH $k · IN PROGRESS", accent = C.rank(e.grade)) {
                Text("MONTH $k · ${e.from.format(D)} – ${e.to.format(D)}", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { GradeGem(e.grade, 120, C.rank(e.grade)) }
                Text("GRADE ${e.grade}", style = T.head.copy(fontSize = 22.sp, color = C.rank(e.grade)), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("${(e.completion * 100).toInt()}% of daily quests done", style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (prevE != null) {
                    val diff = ((e.completion - prevE.completion) * 100).toInt()
                    Text("${if (diff >= 0) "+" else ""}$diff% vs month ${k - 1}", style = T.dim.copy(color = if (diff >= 0) C.Ok else C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }

            SysWindow(title = "DISCIPLINE") {
                StatLine("Perfect days (all quests)", "${e.perfectDays} / ${e.days}")
                StatLine("Clean days (done or excused)", "${e.clearDays} / ${e.days}")
                StatLine("Best streak", "${e.bestStreak} days")
                StatLine("Weekly quests passed", "${e.weeksPassed} / ${e.weeksJudged}")
            }

            SysWindow(title = "GROWTH") {
                StatLine("EXP earned", "+${e.xp}")
                StatLine("Level", "${e.levelStart} → ${e.levelEnd}")
                StatLine("Rank", "${Game.rankOf(e.levelStart)} → ${Game.rankOf(e.levelEnd)}")
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Game.STATS.forEach { (k2, _) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(k2, style = T.dim)
                            Text("+${e.statGains[k2] ?: 0}", style = T.num.copy(fontSize = 17.sp, color = C.Ok))
                        }
                    }
                }
            }

            SysWindow(title = "BODY") {
                fun change(p: Pair<Double?, Double?>, unit: String): String {
                    val (a, b) = p
                    return when {
                        a != null && b != null -> "%.1f → %.1f $unit (%s%.1f)".format(a, b, if (b - a > 0) "+" else "", b - a)
                        b != null -> "%.1f $unit".format(b)
                        else -> "No check-ins"
                    }
                }
                StatLine("Weight", change(e.weight, "kg"))
                StatLine("Waist", change(e.waist, "cm"))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhotoBox(e.photos.first, "Start of month", Modifier.weight(1f))
                    PhotoBox(e.photos.second.takeIf { it != e.photos.first }, "End of month", Modifier.weight(1f))
                }
            }

            SysWindow(title = "THE SYSTEM NOTICED") {
                e.strongest?.let { StatLine("Strongest quest", "${it.first} · ${it.second}%") }
                e.mostMissed?.let { StatLine("Most missed", "${it.first} · ${it.second}×") }
                if (e.topReasons.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("TOP EXCUSES", style = T.label)
                    e.topReasons.forEach { (r, n) -> StatLine(r, "$n×") }
                }
                if (e.strongest == null && e.mostMissed == null && e.topReasons.isEmpty()) Text("Not enough data yet.", style = T.dim)
            }

            if (!final) {
                SysWindow(title = "NEXT MONTH'S MILESTONE") {
                    Text("Where will you be at the end of month ${k + 1}?", style = T.dim)
                    Spacer(Modifier.height(8.dp))
                    SysField(next, { next = it }, hint = "Your month ${k + 1} milestone", singleLine = false)
                }
            } else if (finished) {
                SysWindow(title = "MAIN QUEST COMPLETE") {
                    Text("${s.profile.questDays} days. You did not quit.", style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text("Goal: ${s.profile.mainGoal}", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }

            SysButton(if (firstView) "Confirm" else "Close", { close() }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = T.body.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
        Text(value, style = T.body.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp), textAlign = TextAlign.End)
    }
}
