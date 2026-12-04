package com.swagat.arise.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.CheckIn
import com.swagat.arise.Game
import com.swagat.arise.GameState
import com.swagat.arise.Month
import com.swagat.arise.Repo
import com.swagat.arise.Week
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Copy a picked photo into the app's private folder (not the gallery). */
fun savePhoto(ctx: Context, uri: Uri, name: String): String? = runCatching {
    val dir = File(ctx.filesDir, "photos").apply { mkdirs() }
    val f = File(dir, "$name.jpg")
    ctx.contentResolver.openInputStream(uri)?.use { input -> f.outputStream().use { input.copyTo(it) } }
    f.absolutePath
}.getOrNull()

@Composable
fun rememberThumb(path: String?, maxPx: Int = 480): ImageBitmap? = remember(path) {
    if (path == null || !File(path).exists()) return@remember null
    runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        var sample = 1
        while (o.outWidth / sample > maxPx * 2 || o.outHeight / sample > maxPx * 2) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun PhotoBox(path: String?, label: String, modifier: Modifier = Modifier) {
    val img = rememberThumb(path)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.75f).border(1.dp, C.Glow.copy(alpha = .4f), RectangleShape).background(C.Field),
            contentAlignment = Alignment.Center,
        ) {
            if (img != null) Image(img, label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text("No photo", style = T.dim)
        }
        Text(label, style = T.dim, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun StatusScreen(s: GameState) {
    SysBackground {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("STATUS", style = T.head.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.Glow))
            RankLadder(s)
            StatsWindow(s)
            GoalsWindow(s)
            CheckInWindow(s)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun RankLadder(s: GameState) {
    val rank = Game.rankOf(s.level)
    SysWindow(title = "HUNTER RANK", accent = C.rank(rank)) {
        Row(Modifier.fillMaxWidth()) {
            Game.RANK_LEVELS.forEach { (lv, r) ->
                val cur = r == rank
                val past = lv < (Game.RANK_LEVELS.first { it.second == rank }.first)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(if (cur) 40.dp else 32.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(if (cur) 28.dp else 22.dp).rotate(45f)
                                .border(1.5.dp, if (cur || past) C.rank(r) else C.Dim.copy(alpha = .4f), RectangleShape)
                                .background(if (cur) C.rank(r) else if (past) C.Glow.copy(alpha = .6f) else C.Bg)
                        )
                        Text(r, style = T.head.copy(fontSize = 13.sp, letterSpacing = 0.sp, color = if (cur || past) C.Bg else C.Dim))
                    }
                    Text("Lv $lv", style = T.dim.copy(fontSize = 11.sp, color = if (cur) C.Ink else C.Dim))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val pace = Month.rankPace(s)
        if (pace == null) Text("S-RANK. The peak. Hold it.", style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        else {
            val (need, date) = pace
            val nx = Game.nextRank(s.level)!!
            Text("$need EXP to ${nx.second}-RANK (Level ${nx.first})", style = T.body.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                if (date != null) "At your recent pace you reach it on ${date.format(DateTimeFormatter.ofPattern("EEE d MMM"))}."
                else "Finish a quest and the System will predict when you rank up.",
                style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("Total EXP ${s.totalXp} · Day ${Game.dayNum(s).coerceAtMost(s.profile.questDays)} of ${s.profile.questDays} · ${Month.daysLeft(s)} days left", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun StatsWindow(s: GameState) {
    SysWindow(title = "STATS") {
        Text("Each stat grows only from quests that feed it.", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        val gainToday = mutableMapOf<String, Int>()
        s.done[Game.today()].orEmpty().forEach { id -> Game.findQuest(s, id)?.let { gainToday[it.stat] = (gainToday[it.stat] ?: 0) + 1 } }
        Game.STATS.forEach { (k, name) ->
            val (grade, p, more) = Month.statGrade(s, k)
            val gc = C.rank(grade)
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(32.dp).rotate(45f).border(1.5.dp, gc, RectangleShape).background(gc.copy(alpha = .15f)))
                    Text(grade, style = T.head.copy(fontSize = 15.sp, letterSpacing = 0.sp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(k, style = T.head.copy(fontSize = 15.sp))
                        Spacer(Modifier.width(6.dp))
                        Text(name, style = T.dim)
                    }
                    Spacer(Modifier.height(4.dp))
                    Bar(p, color = gc, height = 6)
                    Text(if (more > 0) "$more more to next grade" else "Max grade", style = T.dim.copy(fontSize = 12.sp))
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text("${s.stats[k] ?: 10}", style = T.num.copy(fontSize = 24.sp))
                    gainToday[k]?.let { Text("+$it today", style = T.dim.copy(color = C.Ok, fontSize = 12.sp)) }
                }
            }
        }
    }
}

@Composable
private fun GoalsWindow(s: GameState) {
    val k = Month.current(s)
    val milestone = if (k == 1) s.profile.goal30 else s.monthGoals[k] ?: ""
    val plan = Week.plan(s)
    SysWindow(title = "GOALS YOU SET") {
        Text("THIS WEEK", style = T.label)
        if (plan == null) Text("Not assigned yet.", style = T.dim)
        else {
            val (d, n) = Week.progress(s, plan)
            Text(plan.goal.ifBlank { "—" }, style = T.body)
            Spacer(Modifier.height(4.dp))
            Bar(if (n == 0) 0f else d.toFloat() / n, height = 6)
            Text("$d / $n weekly quest sessions", style = T.dim)
        }
        Spacer(Modifier.height(12.dp))
        val (from, to) = Month.range(s, k)
        Text("MONTH $k MILESTONE · DAY ${(from.toEpochDay() - Month.start(s).toEpochDay() + 1)}–${(to.toEpochDay() - Month.start(s).toEpochDay() + 1)}", style = T.label)
        Text(milestone.ifBlank { "Set at the monthly evaluation." }, style = T.body)
        val e = Month.evaluate(s, k)
        Spacer(Modifier.height(4.dp))
        Bar(e.completion.toFloat(), height = 6)
        Text("${(e.completion * 100).toInt()}% of daily quests done this month · on track for ${e.grade}", style = T.dim)
        Spacer(Modifier.height(12.dp))
        Text("MAIN GOAL · DAY ${s.profile.questDays}", style = T.label)
        Text(s.profile.mainGoal, style = T.body)
        Spacer(Modifier.height(4.dp))
        Bar(Game.dayNum(s).toFloat() / s.profile.questDays, height = 6)
    }
}

@Composable
private fun CheckInWindow(s: GameState) {
    val ctx = LocalContext.current
    val ws = Week.current()
    val cur = s.checkins[ws]
    var w by remember(ws, cur) { mutableStateOf(cur?.weight?.toString() ?: "") }
    var m by remember(ws, cur) { mutableStateOf(cur?.waist?.toString() ?: "") }
    var photo by remember(ws, cur) { mutableStateOf(cur?.photo) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photo = savePhoto(ctx, uri, "week-$ws") ?: photo
    }
    val list = s.checkins.values.sortedBy { it.date }
    val startW = s.profile.weight.toDoubleOrNull()
    val startM = s.profile.waist.toDoubleOrNull()

    SysWindow(title = "WEEKLY CHECK-IN") {
        Text("Once a week, same day, same time, before breakfast. +20 EXP.", style = T.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            val lastW = list.lastOrNull { it.weight != null }?.weight
            val lastM = list.lastOrNull { it.waist != null }?.waist
            Delta("Weight", lastW ?: startW, if (lastW != null && startW != null) lastW - startW else null, "kg", Modifier.weight(1f))
            Delta("Waist", lastM ?: startM, if (lastM != null && startM != null) lastM - startM else null, "cm", Modifier.weight(1f))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Photos", style = T.dim)
                Text("${list.count { it.photo != null }}", style = T.num.copy(fontSize = 20.sp))
            }
        }
        Spacer(Modifier.height(10.dp))
        WeightChart(s)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SysField(w, { w = it.take(6) }, Modifier.weight(1f), label = "Weight (kg)", number = true)
            SysField(m, { m = it.take(6) }, Modifier.weight(1f), label = "Waist (cm)", number = true)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SysButton(if (photo == null) "Add progress photo" else "Change photo", {
                pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, Modifier.weight(1f), Kind.Normal)
            if (photo != null) {
                Spacer(Modifier.width(10.dp))
                val img = rememberThumb(photo, 160)
                if (img != null) Image(img, "This week's photo", Modifier.size(56.dp), contentScale = ContentScale.Crop)
            }
        }
        Text("Photos stay inside the app, not in your gallery. Front + side, same light.", style = T.dim.copy(fontSize = 12.sp))
        Spacer(Modifier.height(10.dp))
        SysButton(if (cur == null) "Save this week's check-in" else "Update this week's check-in", {
            Repo.saveCheckIn(ctx, CheckIn(Game.today(), w.toDoubleOrNull(), m.toDoubleOrNull(), photo))
        }, Modifier.fillMaxWidth(), enabled = w.toDoubleOrNull() != null || m.toDoubleOrNull() != null || photo != null)
    }
}

@Composable
private fun Delta(label: String, value: Double?, delta: Double?, unit: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = T.dim)
        Text(value?.let { "%.1f".format(it) + " $unit" } ?: "—", style = T.num.copy(fontSize = 18.sp))
        if (delta != null) Text(
            (if (delta > 0) "+" else "") + "%.1f".format(delta) + " since start",
            style = T.dim.copy(fontSize = 12.sp, color = if (delta <= 0) C.Ok else C.RedSoft),
        )
    }
}

@Composable
private fun WeightChart(s: GameState) {
    val start = Month.start(s)
    val pts = buildList {
        s.profile.weight.toDoubleOrNull()?.let { add(0f to it.toFloat()) }
        s.checkins.values.sortedBy { it.date }.forEach { c ->
            c.weight?.let { add(((LocalDate.parse(c.date).toEpochDay() - start.toEpochDay()) / 7f) to it.toFloat()) }
        }
    }
    Box(Modifier.fillMaxWidth().height(110.dp).border(1.dp, C.Glow.copy(alpha = .2f), RectangleShape).background(C.Field)) {
        if (pts.size < 2) {
            Text("Your weight line grows with each check-in.", style = T.dim, modifier = Modifier.align(Alignment.Center))
        } else {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val weeks = maxOf(s.profile.questDays / 7f, pts.maxOf { it.first }, 1f)
                val lo = pts.minOf { it.second } - 1f
                val hi = pts.maxOf { it.second } + 1f
                fun at(p: Pair<Float, Float>) = Offset(p.first / weeks * size.width, size.height - (p.second - lo) / (hi - lo) * size.height)
                val path = Path().apply {
                    moveTo(at(pts[0]).x, at(pts[0]).y)
                    pts.drop(1).forEach { lineTo(at(it).x, at(it).y) }
                }
                drawPath(path, C.Glow, style = Stroke(width = 3.dp.toPx()))
                pts.forEach { drawCircle(C.Ink, 4.dp.toPx(), at(it)) }
            }
        }
    }
}
