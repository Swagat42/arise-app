package com.swagat.arise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.swagat.arise.ui.AriseTheme
import com.swagat.arise.ui.Big
import com.swagat.arise.ui.C
import com.swagat.arise.ui.Home
import com.swagat.arise.ui.Onboarding
import com.swagat.arise.ui.SettingsScreen
import com.swagat.arise.ui.SysButton
import com.swagat.arise.ui.SysWindow
import com.swagat.arise.ui.T

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Repo.init(this)
        Notifier.ensureChannels(this)
        if (Repo.state.value.awake) Alarms.scheduleAll(this)

        setContent {
            AriseTheme {
                val s by Repo.state.collectAsState()
                val popup by Repo.popup.collectAsState()
                var settings by remember { mutableStateOf(false) }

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
                        Repo.popup.value = Popup(
                            "DAY 1",
                            "Your ${profile.questDays} days have begun.\nThe System will call you at the times you set.",
                        )
                    }
                    settings -> SettingsScreen(s) { settings = false }
                    else -> Home(s) { settings = true }
                }

                popup?.let { p ->
                    Dialog(onDismissRequest = { Repo.popup.value = null }) {
                        SysWindow(title = "NOTIFICATION") {
                            Big(p.title, 40.sp, C.Ink)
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

    override fun onResume() {
        super.onResume()
        if (Repo.state.value.awake) Alarms.scheduleAll(this)
    }
}
