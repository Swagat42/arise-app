package com.swagat.arise.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swagat.arise.Alarms
import com.swagat.arise.GameState
import com.swagat.arise.Notifier
import com.swagat.arise.Quest
import com.swagat.arise.Repo

fun soundName(ctx: Context, uri: String?): String {
    if (uri == null) return "Phone's default notification sound"
    return runCatching { RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx) }.getOrNull() ?: "Custom sound"
}

/** Change the reminder sound / silent mode. Android needs a fresh channel for a new sound. */
fun setSound(ctx: Context, uri: String?, ringOnSilent: Boolean) {
    Repo.update(ctx) { it.copy(reminderSound = uri, ringOnSilent = ringOnSilent, soundVersion = it.soundVersion + 1) }
    Notifier.ensureChannels(ctx)
}

@Composable
fun SettingsScreen(s: GameState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var editingQuests by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(s.profile.name) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            setSound(ctx, uri?.toString(), s.ringOnSilent)
        }
    }

    BackHandler { if (editingQuests) editingQuests = false else onBack() }

    SysBackground {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysButton("←", { if (editingQuests) editingQuests = false else onBack() }, kind = Kind.Normal)
                Spacer(Modifier.width(12.dp))
                Text(if (editingQuests) "YOUR QUESTS" else "SETTINGS", style = T.head.copy(fontSize = 18.sp))
            }

            if (editingQuests) {
                SysWindow {
                    Text("Tap a quest to change its times, days or difficulty.", style = T.dim)
                    Spacer(Modifier.height(10.dp))
                    QuestBuilder(s.quests, s.profile.focus) { list: List<Quest> ->
                        Repo.update(ctx) { it.copy(quests = list) }
                        Alarms.scheduleAll(ctx)
                    }
                }
                return@Column
            }

            SysWindow(title = "QUESTS") {
                Text("${s.quests.size} daily quests", style = T.body)
                Spacer(Modifier.height(10.dp))
                SysButton("Edit quests and reminder times", { editingQuests = true }, Modifier.fillMaxWidth(), Kind.Primary)
            }

            SysWindow(title = "REMINDER SOUND") {
                Text("Current", style = T.label)
                Text(soundName(ctx, s.reminderSound), style = T.body.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(12.dp))
                SysButton("Choose sound from phone", {
                    val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Reminder sound")
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, s.reminderSound?.let { Uri.parse(it) })
                    picker.launch(i)
                }, Modifier.fillMaxWidth(), Kind.Normal)
                Spacer(Modifier.height(8.dp))
                SysButton("▶ Test a reminder now", {
                    val q = s.quests.firstOrNull() ?: Quest("test", "Test reminder", "BODY", "VIT")
                    Notifier.questReminder(ctx, q, java.time.LocalTime.now().let { it.hour * 60 + it.minute })
                }, Modifier.fillMaxWidth(), Kind.Normal)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ring even on silent", style = T.body.copy(fontWeight = FontWeight.SemiBold))
                        Text("Plays at alarm volume, like an alarm clock.", style = T.dim)
                    }
                    Switch(
                        checked = s.ringOnSilent,
                        onCheckedChange = { setSound(ctx, s.reminderSound, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Blue, checkedThumbColor = C.Glow),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("Your own audio files and a System voice pack come in a later update.", style = T.dim)
            }

            SysWindow(title = "SYSTEM ACCESS") { PermissionsPanel() }

            SysWindow(title = "PLAYER") {
                SysField(name, { name = it.take(30) }, label = "Player name")
                Spacer(Modifier.height(8.dp))
                SysButton("Save name", { Repo.update(ctx) { it.copy(profile = it.profile.copy(name = name.trim().ifEmpty { it.profile.name })) } }, Modifier.fillMaxWidth(), Kind.Normal)
                Spacer(Modifier.height(12.dp))
                Text("MAIN GOAL", style = T.label)
                Text(s.profile.mainGoal, style = T.body)
                Spacer(Modifier.height(8.dp))
                Text("30-DAY MILESTONE", style = T.label)
                Text(s.profile.goal30, style = T.body)
                Spacer(Modifier.height(8.dp))
                Text("Started ${s.profile.startDate} · ${s.profile.questDays} days", style = T.dim)
            }

            SysWindow(red = true) {
                Text("Start a new main quest", style = T.body.copy(fontWeight = FontWeight.SemiBold))
                Text("Erases all progress and runs registration again.", style = T.dim)
                Spacer(Modifier.height(10.dp))
                SysButton("Start over", { confirmReset = true }, Modifier.fillMaxWidth(), Kind.Danger)
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Erase everything?") },
            text = { Text("Your level, stats, quests and history will be deleted. This can't be undone.") },
            confirmButton = {
                TextButton({
                    Repo.update(ctx) { GameState(reminderSound = it.reminderSound, ringOnSilent = it.ringOnSilent, soundVersion = it.soundVersion) }
                    Alarms.scheduleAll(ctx)
                    confirmReset = false
                    onBack()
                }) { Text("Erase", color = C.Red) }
            },
            dismissButton = { TextButton({ confirmReset = false }) { Text("Keep") } },
            containerColor = C.Panel,
        )
    }
}
