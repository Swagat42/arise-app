package com.swagat.arise.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.Game
import com.swagat.arise.GameState
import com.swagat.arise.Repo
import com.swagat.arise.Week
import com.swagat.arise.WeekPlan
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY_FMT = DateTimeFormatter.ofPattern("d MMM")
fun weekLabel(ws: String): String {
    val m = LocalDate.parse(ws)
    return "${m.format(DAY_FMT)} – ${m.plusDays(6).format(DAY_FMT)}"
}

/** Which week the player should assign now: this week if empty, else next week from Saturday on. */
fun weekToAssign(s: GameState): String? {
    if (Week.plan(s) == null) return Week.current()
    val dow = LocalDate.now().dayOfWeek.value
    if (dow >= minOf(s.assignDow, 6) && Week.plan(s, Week.next()) == null) return Week.next()
    return null
}

@Composable
fun WeekPlanScreen(s: GameState, weekStart: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val existing = s.plans[weekStart]
    val prevWs = LocalDate.parse(weekStart).minusWeeks(1).toString()
    val prev = s.plans[prevWs]
    var goal by remember { mutableStateOf(existing?.goal ?: "") }
    var quests by remember { mutableStateOf(existing?.quests ?: emptyList()) }
    val isFirstWeek = weekStart == Week.first(s)

    BackHandler(onBack = onClose)
    SysBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysButton("←", onClose, kind = Kind.Normal)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("WEEKLY QUEST ASSIGNMENT", style = T.head)
                    Text("Week of ${weekLabel(weekStart)}", style = T.dim)
                }
            }

            // last week's review
            val reviewWs = if (weekStart == Week.next()) Week.current() else prevWs
            val review = s.plans[reviewWs]
            if (review != null && review.quests.isNotEmpty()) {
                val passed = review.passed ?: Week.passed(s, review)
                SysWindow(title = if (reviewWs == Week.current()) "THIS WEEK SO FAR" else "LAST WEEK", red = review.judged && !passed) {
                    if (review.goal.isNotBlank()) Text("Goal: ${review.goal}", style = T.body)
                    Spacer(Modifier.height(6.dp))
                    review.quests.forEach { q ->
                        val c = Week.count(s, q, reviewWs)
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text(q.name, style = T.body, modifier = Modifier.weight(1f))
                            Text("$c / ${q.target}", style = T.num.copy(fontSize = 15.sp, color = if (c >= q.target) C.Ok else C.RedSoft))
                        }
                    }
                    if (review.judged) {
                        Spacer(Modifier.height(6.dp))
                        Text(if (passed) "CLEARED. +${Week.REWARD} EXP." else "FAILED.", style = T.label.copy(color = if (passed) C.Ok else C.RedSoft))
                    }
                    val pats = Week.patterns(s, reviewWs)
                    if (pats.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("THE SYSTEM NOTICED", style = T.label)
                        pats.take(4).forEach { p ->
                            Spacer(Modifier.height(6.dp))
                            Text("${p.quest}: missed ${p.missed}×" + (p.topReason?.let { " — mostly \"$it\"" } ?: ""), style = T.body.copy(fontSize = 14.sp))
                            p.tip?.let { Text("▸ $it", style = T.dim.copy(color = C.Glow)) }
                        }
                    }
                }
            }

            SysWindow(title = "THIS WEEK'S GOAL") {
                Text("Your short-term goal. Small and countable.", style = T.dim)
                Spacer(Modifier.height(10.dp))
                SysField(goal, { goal = it }, hint = "What will you achieve this week?", singleLine = false)
            }

            SysWindow(title = "WEEKLY QUESTS") {
                Text("Things you do a few times a week: each has a target count, reminder days and times.", style = T.dim)
                if (isFirstWeek && weekStart == Week.current()) {
                    Spacer(Modifier.height(6.dp))
                    Text("First week: set targets for the days left.", style = T.dim.copy(color = C.Glow))
                }
                val last = Week.lastPlanBefore(s, weekStart)
                if (quests.isEmpty() && last != null) {
                    Spacer(Modifier.height(10.dp))
                    SysButton("Copy last week's quests", {
                        val copy = Week.copyPlan(last, weekStart, hard = false)
                        quests = copy.quests
                        if (goal.isBlank()) goal = last.goal
                    }, Modifier.fillMaxWidth(), Kind.Normal)
                }
                Spacer(Modifier.height(10.dp))
                QuestBuilder(quests, s.profile.focus, weekly = true) { quests = it }
            }

            val ok = goal.isNotBlank() && quests.isNotEmpty()
            SysButton(
                if (existing == null) "Accept weekly quest" else "Save changes",
                {
                    Repo.savePlan(ctx, (existing ?: WeekPlan(weekStart)).copy(goal = goal.trim(), quests = quests, autoFilled = false))
                    onClose()
                },
                Modifier.fillMaxWidth(), enabled = ok,
            )
            Text(
                "WARNING: miss the weekly quest and " + when (s.profile.difficulty) {
                    0 -> "the System will warn you."
                    1 -> "you will be moved to the Penalty Zone."
                    else -> "you enter the Penalty Zone and your streak resets."
                },
                style = T.dim.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Weekly quests on the home screen. */
@Composable
fun WeeklySection(s: GameState, onAssign: (String) -> Unit) {
    val ctx = LocalContext.current
    val plan = Week.plan(s)
    val toAssign = weekToAssign(s)
    val dow = LocalDate.now().dayOfWeek.value
    SysWindow(title = "WEEKLY QUEST") {
        if (plan == null) {
            Text("This week's quest is not assigned.", style = T.body.copy(color = C.RedSoft))
            Text("Set this week's goal and weekly quests.", style = T.dim)
            Spacer(Modifier.height(10.dp))
            SysButton("Assign this week", { onAssign(Week.current()) }, Modifier.fillMaxWidth())
            return@SysWindow
        }
        val left = 7 - dow
        Text(if (left > 0) "Resets in $left day${if (left > 1) "s" else ""}" else "Last day", style = T.dim, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        if (plan.goal.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("Goal: ${plan.goal}", style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        if (plan.autoFilled) Text("Assigned by the System on HARD.", style = T.dim.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        plan.quests.forEach { q ->
            val c = Week.count(s, q, plan.weekStart)
            val doneToday = Game.isDone(s, q.id)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${q.name}  [${minOf(c, q.target)}/${q.target}]", style = T.body.copy(fontWeight = FontWeight.SemiBold, color = if (c >= q.target) C.Ok else C.Ink))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tag(q.area)
                        Text("+${Game.questXp(q)} EXP · ${q.stat}", style = T.dim)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(maxOf(q.target, c)) { i ->
                            Box(
                                Modifier.width(18.dp).height(8.dp)
                                    .border(1.dp, C.Glow.copy(alpha = .5f), RectangleShape)
                                    .background(if (i < c) C.Glow else Color.Transparent)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                SysButton(if (doneToday) "✓ Today" else "Did it today", { Repo.toggleDone(ctx, q.id) }, kind = if (doneToday) Kind.Done else Kind.Primary)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SysButton("Edit this week", { onAssign(plan.weekStart) }, Modifier.weight(1f), Kind.Normal)
            if (toAssign != null && toAssign != plan.weekStart) SysButton("Assign next week", { onAssign(toAssign) }, Modifier.weight(1f))
        }
    }
}

/** Full-screen red takeover. Nothing else opens until you survive. */
@Composable
fun PenaltyScreen(s: GameState) {
    val ctx = LocalContext.current
    val p = s.penalty ?: return
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    BackHandler { /* there is no escape */ }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(Color(0xFF780014), Color(0xFF050002)), radius = 1600f)
        ).safeDrawingPadding().padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        SysWindow(title = "WARNING", red = true) {
            Big("PENALTY ZONE", 38.sp, Color.White)
            Spacer(Modifier.height(8.dp))
            Text("You failed last week's quest.", style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("−${p.loss} EXP", style = T.head.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Text("SURVIVE", style = T.label.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(p.task, style = T.body.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text("Quests stay locked until you survive.", style = T.dim.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .border(1.dp, C.Red, RectangleShape)
                    .background(Color(0x29FF3D52))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown()
                            val job = scope.launch {
                                progress.animateTo(1f, tween((3000 * (1 - progress.value)).toInt().coerceAtLeast(1), easing = LinearEasing))
                                Repo.survivePenalty(ctx)
                            }
                            waitForUpOrCancellation()
                            if (progress.value < 1f) {
                                job.cancel()
                                scope.launch { progress.animateTo(0f, tween(200)) }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.fillMaxWidth(progress.value.coerceAtLeast(0.001f)).fillMaxHeight().background(Color(0x40FFFFFF)))
                }
                Text("Hold 3 s to confirm you survived", style = T.body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(16.dp))
            }
        }
    }
}

/** Asks a reason for every quest left open on [date], one at a time. */
@Composable
fun ReasonCheckScreen(s: GameState, date: String, allowLater: Boolean, onFinished: () -> Unit) {
    val ctx = LocalContext.current
    val open = Week.unresolved(s, date)
    val q = open.firstOrNull()
    if (q == null) {
        androidx.compose.runtime.LaunchedEffect(date) {
            Repo.update(ctx) { st -> if (date in st.reasonChecked) st else st.copy(reasonChecked = (st.reasonChecked + date).takeLast(60)) }
            onFinished()
        }
        return
    }
    BackHandler(enabled = !allowLater) { }
    SysBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (date == Game.today()) "LIGHTS OUT" else LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEEE, d MMM")).uppercase(),
                style = T.label, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Text("${open.size} quest${if (open.size > 1) "s" else ""} left open", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            SysWindow(title = "QUEST FAILED", red = true) {
                Text(q.name, style = T.body.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(12.dp))
            // key = quest id so the chips reset between quests
            androidx.compose.runtime.key(q.id) {
                SkipReasonWindow(
                    questName = "State your reason.",
                    title = "REASON",
                    onConfirm = { r -> Repo.skip(ctx, q.id, r, date) },
                    onCancel = if (allowLater) onFinished else null,
                    cancelLabel = "I'll still do it",
                    confirmLabel = "Confirm",
                )
            }
        }
    }
}
