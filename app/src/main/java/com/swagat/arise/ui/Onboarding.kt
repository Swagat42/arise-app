package com.swagat.arise.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.Game
import com.swagat.arise.Profile
import com.swagat.arise.Quest

private const val STEPS = 10

/**
 * Player registration. The System asks one thing per window; every answer is typed or picked
 * by the player — nothing is filled in for them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding(onFinish: (Profile, List<Quest>) -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var p by remember { mutableStateOf(Profile(questDays = 0, wakeMin = -1, bedMin = -1, difficulty = -1)) }
    var quests by remember { mutableStateOf(listOf<Quest>()) }
    var customDays by remember { mutableStateOf("") }
    var customArea by remember { mutableStateOf("") }
    var declined by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    fun pickTime(start: Int, onPicked: (Int) -> Unit) =
        TimePickerDialog(ctx, { _, h, m -> onPicked(h * 60 + m) }, start / 60, start % 60, true).show()

    val valid = when (step) {
        0 -> p.name.isNotBlank()
        1 -> p.questDays in 7..365
        2 -> p.focus.isNotEmpty()
        3 -> p.mainGoal.isNotBlank()
        4 -> p.goal30.isNotBlank()
        5 -> p.weight.isNotBlank()
        6 -> p.wakeMin >= 0 && p.bedMin >= 0
        7 -> p.difficulty >= 0
        8 -> quests.isNotEmpty()
        else -> true
    }

    SysBackground {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            // header + progress
            Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SYSTEM", style = T.head.copy(fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.Glow))
                    Spacer(Modifier.weight(1f))
                    Text("STEP ${step + 1} / $STEPS", style = T.dim)
                }
                Spacer(Modifier.height(10.dp))
                Bar((step + 1f) / STEPS, height = 4)
            }

            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (step) {
                    0 -> SysWindow(title = "NOTIFICATION") {
                        Text("You have acquired the qualifications to be a Player.", style = T.body.copy(fontSize = 17.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        Text("Will you accept?", style = T.body.copy(fontSize = 17.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(16.dp))
                        SysField(p.name, { p = p.copy(name = it.take(30)) }, label = "Your name, Player", hint = "Enter your name")
                        Spacer(Modifier.height(12.dp))
                        SysButton("Decline", { declined = true }, Modifier.fillMaxWidth(), Kind.Normal)
                        if (declined) {
                            Spacer(Modifier.height(10.dp))
                            Text("Declining is not an option. Your heart has chosen for you.", style = T.dim.copy(color = C.RedSoft), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    1 -> SysWindow(title = "MAIN QUEST LENGTH") {
                        Text("How many days will this main quest last?", style = T.body)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 90).forEach { d ->
                                SysChip("$d days", p.questDays == d && customDays.isEmpty(), { customDays = ""; p = p.copy(questDays = d) }, modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SysField(customDays, {
                            customDays = it.filter(Char::isDigit).take(3)
                            customDays.toIntOrNull()?.let { n -> p = p.copy(questDays = n) }
                        }, label = "Or your own number of days", hint = "7 – 365", number = true)
                    }

                    2 -> SysWindow(title = "WHAT ARE YOU LEVELLING UP?") {
                        Text("Pick any. You can add your own.", style = T.dim)
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            (Game.AREAS + p.focus.filter { it !in Game.AREAS }).forEach { a ->
                                SysChip(a, a in p.focus, { p = p.copy(focus = if (a in p.focus) p.focus - a else p.focus + a) }, C.area(a))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { SysField(customArea, { customArea = it.take(16) }, hint = "e.g. GUITAR") }
                            Spacer(Modifier.padding(4.dp))
                            SysButton("Add", {
                                val a = customArea.trim().uppercase()
                                if (a.isNotEmpty() && a !in p.focus) p = p.copy(focus = p.focus + a)
                                customArea = ""
                            }, kind = Kind.Normal)
                        }
                    }

                    3 -> SysWindow(title = "MAIN GOAL") {
                        Text("What must be true at the end of ${p.questDays} days?", style = T.body)
                        Spacer(Modifier.height(12.dp))
                        SysField(p.mainGoal, { p = p.copy(mainGoal = it) }, hint = "Your final goal", singleLine = false)
                    }

                    4 -> SysWindow(title = "30-DAY MILESTONE") {
                        Text("Where will you be after the first 30 days?", style = T.body)
                        Spacer(Modifier.height(12.dp))
                        SysField(p.goal30, { p = p.copy(goal30 = it) }, hint = "Your day-30 goal", singleLine = false)
                        Spacer(Modifier.height(8.dp))
                        Text("Your weekly goal is set every Sunday, with that week's quests.", style = T.dim)
                    }

                    5 -> SysWindow(title = "STARTING POINT") {
                        Text("Your day-1 measurements. Progress is measured against these.", style = T.dim)
                        Spacer(Modifier.height(12.dp))
                        SysField(p.weight, { p = p.copy(weight = it.take(6)) }, label = "Weight (kg)", hint = "Required", number = true)
                        Spacer(Modifier.height(10.dp))
                        SysField(p.waist, { p = p.copy(waist = it.take(6)) }, label = "Waist (cm)", hint = "Optional", number = true)
                        Spacer(Modifier.height(10.dp))
                        SysField(p.height, { p = p.copy(height = it.take(6)) }, label = "Height (cm)", hint = "Optional", number = true)
                    }

                    6 -> SysWindow(title = "YOUR DAY") {
                        Text("The System plans around these. At bedtime it asks about any quest left open.", style = T.dim)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text("WAKE UP", style = T.label)
                                Spacer(Modifier.height(6.dp))
                                SysButton(if (p.wakeMin < 0) "Tap to set" else Game.hhmm(p.wakeMin), { pickTime(if (p.wakeMin < 0) 7 * 60 else p.wakeMin) { p = p.copy(wakeMin = it) } }, Modifier.fillMaxWidth(), Kind.Normal)
                            }
                            Column(Modifier.weight(1f)) {
                                Text("LIGHTS OUT", style = T.label)
                                Spacer(Modifier.height(6.dp))
                                SysButton(if (p.bedMin < 0) "Tap to set" else Game.hhmm(p.bedMin), { pickTime(if (p.bedMin < 0) 23 * 60 else p.bedMin) { p = p.copy(bedMin = it) } }, Modifier.fillMaxWidth(), Kind.Normal)
                            }
                        }
                    }

                    7 -> SysWindow(title = "DIFFICULTY") {
                        val opts = listOf(
                            "NORMAL" to "Warnings only. No penalties.",
                            "HARD" to "Miss a weekly quest → Penalty Zone task and −20% EXP.",
                            "HELL" to "Penalty Zone, −EXP, and your streak resets.",
                        )
                        opts.forEachIndexed { i, (n, d) ->
                            Clickable(Modifier.fillMaxWidth(), onClick = { p = p.copy(difficulty = i) }) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .background(if (p.difficulty == i) C.Glow.copy(alpha = .15f) else C.Field)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(n, style = T.head.copy(color = if (i == 2) C.RedSoft else C.Ink))
                                        Text(d, style = T.dim)
                                    }
                                    if (p.difficulty == i) Text("●", style = T.label)
                                }
                            }
                            if (i < 2) Spacer(Modifier.height(8.dp))
                        }
                    }

                    8 -> SysWindow(title = "BUILD YOUR DAILY QUESTS") {
                        Text("Create each quest: name, area, stat, difficulty, reminder times and days. Weekly quests are set every Sunday.", style = T.dim)
                        Spacer(Modifier.height(12.dp))
                        QuestBuilder(quests, p.focus) { quests = it }
                    }

                    9 -> SysWindow(title = "SYSTEM ACCESS") {
                        Text("Allow these so reminders arrive on time, even when the app is closed.", style = T.dim)
                        Spacer(Modifier.height(14.dp))
                        PermissionsPanel()
                    }
                }
            }

            // footer
            Row(
                Modifier.fillMaxWidth().background(C.Bg.copy(alpha = .9f)).padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step > 0) SysButton("Back", { step-- }, Modifier.weight(1f), Kind.Normal)
                val last = step == STEPS - 1
                SysButton(
                    when { step == 0 -> "Accept"; last -> "ARISE"; else -> "Next" },
                    { if (last) onFinish(p, quests) else step++ },
                    Modifier.weight(if (step > 0) 1.6f else 1f),
                    enabled = valid,
                )
            }
        }
    }
}
