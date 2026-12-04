package com.swagat.arise

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.swagat.arise.ui.AriseTheme
import com.swagat.arise.ui.Big
import com.swagat.arise.ui.C
import com.swagat.arise.ui.Home
import com.swagat.arise.ui.MonthlyEvalScreen
import com.swagat.arise.ui.Onboarding
import com.swagat.arise.ui.PenaltyScreen
import com.swagat.arise.ui.ReasonCheckScreen
import com.swagat.arise.ui.RecordsScreen
import com.swagat.arise.ui.SettingsScreen
import com.swagat.arise.ui.StatusScreen
import com.swagat.arise.ui.SysButton
import com.swagat.arise.ui.SysWindow
import com.swagat.arise.ui.T
import com.swagat.arise.ui.WeekPlanScreen
import com.swagat.arise.ui.weekToAssign

class MainActivity : ComponentActivity() {
    /** What a notification asked to open: "assign", "reason", "penalty" or null. */
    private val request = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        Notifier.ensureChannels(this)
        handle(intent)

        setContent {
            AriseTheme {
                val s by Repo.state.collectAsState()
                val popup by Repo.popup.collectAsState()
                var settings by remember { mutableStateOf(false) }
                var tab by remember { mutableIntStateOf(0) }
                var assignWeek by remember { mutableStateOf<String?>(null) }
                var openMonth by remember { mutableStateOf<Int?>(null) }
                var bedtimeCheck by remember { mutableStateOf(false) }
                val req by request

                LaunchedEffect(req) {
                    when (req) {
                        "assign" -> { assignWeek = weekToAssign(Repo.state.value) ?: Week.current(); settings = false }
                        "reason" -> bedtimeCheck = true
                    }
                    if (req != null) request.value = null
                }

                val pendingReason = Week.pendingReasonDate(s)
                val pendingMonth = Month.pending(s)
                val month = openMonth
                val week = assignWeek

                when {
                    !s.awake -> Onboarding { profile, quests ->
                        Repo.update(this@MainActivity) { st ->
                            Game.log(
                                st.copy(awake = true, profile = profile.copy(startDate = Game.today()), quests = quests),
                                "${profile.name} accepted the main quest. Day 1 of ${profile.questDays}.",
                            )
                        }
                        Notifier.ensureChannels(this@MainActivity)
                        Alarms.scheduleAll(this@MainActivity)
                        assignWeek = Week.current()
                        Repo.popup.value = Popup(
                            "DAY 1",
                            "Your ${profile.questDays} days have begun.\nNext: set this week's goal and weekly quests.",
                        )
                    }
                    s.penalty != null -> PenaltyScreen(s)
                    pendingReason != null -> ReasonCheckScreen(s, pendingReason, allowLater = false) {}
                    bedtimeCheck && Week.unresolved(s, Game.today()).isNotEmpty() ->
                        ReasonCheckScreen(s, Game.today(), allowLater = true) { bedtimeCheck = false }
                    pendingMonth != null -> MonthlyEvalScreen(s, pendingMonth) {}
                    month != null -> MonthlyEvalScreen(s, month) { openMonth = null }
                    week != null -> WeekPlanScreen(s, week) { assignWeek = null }
                    settings -> SettingsScreen(s) { settings = false }
                    else -> {
                        BackHandler(enabled = tab != 0) { tab = 0 }
                        Column(Modifier.fillMaxSize().background(C.Bg)) {
                            Box(Modifier.weight(1f)) {
                                when (tab) {
                                    0 -> Home(s, onSettings = { settings = true }, onAssign = { assignWeek = it })
                                    1 -> StatusScreen(s)
                                    else -> RecordsScreen(s) { openMonth = it }
                                }
                            }
                            NavBar(tab) { tab = it }
                        }
                    }
                }

                popup?.let { p ->
                    Dialog(onDismissRequest = { Repo.popup.value = null }) {
                        SysWindow(title = "NOTIFICATION") {
                            Big(p.title, 36.sp, C.Ink)
                            Spacer(Modifier.height(10.dp))
                            Text(p.body, style = T.body, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(16.dp))
                            SysButton("Confirm", { Repo.popup.value = null }, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        val open = i?.getStringExtra("open") ?: return
        i.removeExtra("open")
        if (open == "penalty" && Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        request.value = open
    }

    override fun onResume() {
        super.onResume()
        if (Repo.state.value.awake) {
            Repo.refresh(this)
            Alarms.scheduleAll(this)
        }
    }

    override fun onPause() {
        super.onPause()
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        }
    }
}

@Composable
private fun NavBar(tab: Int, onTab: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xF2030814)).navigationBarsPadding(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        listOf("◆" to "QUESTS", "▲" to "STATUS", "▦" to "RECORDS").forEachIndexed { i, (icon, label) ->
            val on = tab == i
            Column(
                Modifier.weight(1f).clickable(role = Role.Tab) { onTab(i) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(icon, style = TextStyle(fontSize = 18.sp, color = if (on) C.Glow else C.Dim))
                Text(label, style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = if (on) C.Glow else C.Dim))
            }
        }
    }
}
