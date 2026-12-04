package com.swagat.arise.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.swagat.arise.Game
import com.swagat.arise.Quest

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

fun daysLabel(days: List<Int>): String = when {
    days.size == 7 -> "Every day"
    days.sorted() == listOf(1, 2, 3, 4, 5) -> "Weekdays"
    days.sorted() == listOf(6, 7) -> "Weekends"
    else -> days.sorted().joinToString(" ") { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[it - 1] }
}

/** List of the player's quests with Add / Edit. Used in registration and in Settings. */
@Composable
fun QuestBuilder(quests: List<Quest>, areas: List<String>, weekly: Boolean = false, onChange: (List<Quest>) -> Unit) {
    var editing by remember { mutableStateOf<Quest?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (quests.isEmpty()) {
            Text(if (weekly) "No weekly quests yet. Add at least one." else "No quests yet. Add at least one daily quest.", style = T.dim)
        }
        quests.forEach { q ->
            Clickable(Modifier.fillMaxWidth(), onClick = { editing = q }) {
                Row(
                    Modifier.fillMaxWidth().border(1.dp, C.Glow.copy(alpha = .3f), RectangleShape)
                        .background(C.Field).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(q.name, style = T.body.copy(fontWeight = FontWeight.SemiBold))
                        Spacer(Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Tag(q.area)
                            Text((if (q.target > 0) "${q.target}× · " else "") + "${q.stat} · ${Game.DIFFICULTY[q.difficulty]} · +${Game.questXp(q)} EXP", style = T.dim)
                        }
                        Text(
                            (if (q.times.isEmpty()) "No reminder" else q.times.sorted().joinToString(", ") { Game.hhmm(it) }) +
                                " · " + daysLabel(q.days),
                            style = T.dim.copy(color = C.Glow),
                        )
                    }
                    Text("Edit", style = T.label)
                }
            }
        }
        SysButton("+ Add a quest", { adding = true }, Modifier.fillMaxWidth(), Kind.Normal)
    }

    if (adding || editing != null) {
        QuestEditor(
            initial = editing,
            areas = areas,
            weekly = weekly,
            onSave = { q ->
                onChange(if (quests.any { it.id == q.id }) quests.map { if (it.id == q.id) q else it } else quests + q)
                adding = false; editing = null
            },
            onDelete = editing?.let { e -> { onChange(quests.filter { it.id != e.id }); editing = null } },
            onDismiss = { adding = false; editing = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestEditor(
    initial: Quest?,
    areas: List<String>,
    weekly: Boolean = false,
    onSave: (Quest) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val areaList = (areas.ifEmpty { Game.AREAS } + listOfNotNull(initial?.area)).distinct()
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var area by remember { mutableStateOf(initial?.area ?: areaList.first()) }
    var stat by remember { mutableStateOf(initial?.stat ?: "VIT") }
    var diff by remember { mutableStateOf(initial?.difficulty ?: 1) }
    var times by remember { mutableStateOf(initial?.times ?: emptyList()) }
    var days by remember { mutableStateOf(initial?.days ?: listOf(1, 2, 3, 4, 5, 6, 7)) }
    var target by remember { mutableStateOf(initial?.target?.takeIf { it > 0 } ?: 3) }

    fun pickTime(start: Int = 9 * 60, onPicked: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, start / 60, start % 60, true).show()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(C.Bg)) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    (if (initial == null) "NEW " else "EDIT ") + (if (weekly) "WEEKLY QUEST" else "QUEST"),
                    style = T.head.copy(fontSize = 18.sp),
                )
                if (weekly) {
                    SysWindow {
                        Text("TIMES THIS WEEK", style = T.label)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            (1..7).forEach { n -> SysChip("$n", target == n, { target = n }, modifier = Modifier.weight(1f)) }
                        }
                        Text("Done on ${target} different days this week clears it.", style = T.dim, modifier = Modifier.padding(top = 6.dp))
                    }
                }

                SysWindow {
                    Text("QUEST NAME", style = T.label)
                    Spacer(Modifier.height(6.dp))
                    SysField(name, { name = it }, hint = "What will you do?")
                    Spacer(Modifier.height(10.dp))
                    SysField(note, { note = it }, hint = "Details (optional)")
                }

                SysWindow {
                    Text("AREA", style = T.label)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        areaList.forEach { a -> SysChip(a, area == a, { area = a }, C.area(a)) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("STAT IT RAISES", style = T.label)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Game.STATS.forEach { (k, _) -> SysChip(k, stat == k, { stat = k }) }
                    }
                    Text(Game.STATS.first { it.first == stat }.second, style = T.dim, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("DIFFICULTY", style = T.label)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Game.DIFFICULTY.forEachIndexed { i, d ->
                            SysChip("$d +${Game.QUEST_XP[i]}", diff == i, { diff = i }, modifier = Modifier.weight(1f))
                        }
                    }
                }

                SysWindow {
                    Text("REMINDER TIMES", style = T.label)
                    Text("The System calls you at each time.", style = T.dim)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        times.sorted().forEach { t ->
                            Row(
                                Modifier.border(1.dp, C.Glow, RectangleShape).background(C.Field),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Clickable(onClick = { pickTime(t) { n -> times = (times - t + n).distinct() } }) {
                                    Text(Game.hhmm(t), style = T.num.copy(fontSize = 17.sp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                                }
                                Clickable(Modifier.size(44.dp), onClick = { times = times - t }) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("✕", style = T.dim) }
                                }
                            }
                        }
                        SysButton("+ Time", { pickTime { n -> times = (times + n).distinct() } }, kind = Kind.Normal)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(if (weekly) "REMINDER DAYS" else "DAYS", style = T.label)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        DAY_LETTERS.forEachIndexed { i, l ->
                            val d = i + 1
                            SysChip(l, d in days, { days = if (d in days) days - d else (days + d).sorted() }, modifier = Modifier.weight(1f))
                        }
                    }
                }

                val ok = name.isNotBlank() && days.isNotEmpty()
                SysButton(
                    "Save quest",
                    {
                        onSave(
                            Quest(
                                id = initial?.id ?: Game.newId(),
                                name = name.trim(), area = area, stat = stat, difficulty = diff,
                                times = times.sorted(), days = days.sorted(), note = note.trim(),
                                target = if (weekly) target else 0,
                            )
                        )
                    },
                    Modifier.fillMaxWidth(), enabled = ok,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SysButton("Cancel", onDismiss, Modifier.weight(1f), Kind.Normal)
                    if (onDelete != null) SysButton("Delete", onDelete, Modifier.weight(1f), Kind.Danger)
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}
