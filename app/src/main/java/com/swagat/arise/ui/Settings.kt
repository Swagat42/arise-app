package com.swagat.arise.ui

import android.app.Activity
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.swagat.arise.Backup
import com.swagat.arise.Game
import com.swagat.arise.GameState
import com.swagat.arise.Notifier
import com.swagat.arise.Quest
import com.swagat.arise.Repo
import com.swagat.arise.Sounds
import java.time.LocalDate

/** Ring-on-silent for reminders and warnings. Android needs a fresh channel for the change. */
fun setRingOnSilent(ctx: Context, on: Boolean) {
    Repo.update(ctx) { it.copy(ringOnSilent = on, soundVersion = it.soundVersion + 1) }
    Notifier.ensureChannels(ctx)
}

private val DOW = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun SettingsScreen(s: GameState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var editingQuests by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(s.profile.name) }
    var soundEvent by remember { mutableStateOf(Notifier.REMINDER) }
    var msg by remember { mutableStateOf("") }
    var codeIn by remember { mutableStateOf("") }
    var showCode by remember { mutableStateOf(false) }

    val phonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            Sounds.set(ctx, soundEvent, uri, uri?.let { Sounds.phoneSoundName(ctx, it) })
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { src ->
        if (src != null) {
            val label = Sounds.displayName(ctx, src)
            val uri = Sounds.importFile(ctx, src, soundEvent)
            if (uri != null) Sounds.set(ctx, soundEvent, uri, label) else msg = "That file could not be used as a sound."
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { out ->
        if (out != null) msg = if (Backup.exportZip(ctx, out)) "Backup saved." else "Backup failed."
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { src ->
        if (src != null) msg = if (Backup.importZip(ctx, src)) "Backup restored." else "That file is not an ARISE backup."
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
            if (msg.isNotEmpty()) Text(msg, style = T.body.copy(color = C.Ok))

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

            SysWindow(title = "SOUNDS") {
                Text("Each event can have its own sound: a phone sound, or your own audio file — like a recorded System voice.", style = T.dim)
                Notifier.EVENTS.forEach { ev ->
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(C.Glow.copy(alpha = .12f)))
                    Spacer(Modifier.height(10.dp))
                    Text(Notifier.EVENT_LABEL[ev]!!.uppercase(), style = T.label)
                    Text(Sounds.label(ctx, s, ev), style = T.body.copy(fontWeight = FontWeight.SemiBold))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SysButton("Phone sound", {
                            soundEvent = ev
                            val cur = if (ev == Notifier.REMINDER) s.reminderSound else s.sounds[ev]
                            phonePicker.launch(
                                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, Notifier.EVENT_LABEL[ev])
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, cur?.let { Uri.parse(it) })
                            )
                        }, Modifier.weight(1f), Kind.Normal)
                        SysButton("Audio file", {
                            soundEvent = ev
                            filePicker.launch(arrayOf("audio/*"))
                        }, Modifier.weight(1f), Kind.Normal)
                        SysButton("▶", { Notifier.test(ctx, ev) }, kind = Kind.Normal)
                    }
                    val custom = if (ev == Notifier.REMINDER) s.reminderSound else s.sounds[ev]
                    if (custom != null) {
                        Spacer(Modifier.height(6.dp))
                        SysButton("Use default", { Sounds.set(ctx, ev, null, null) }, Modifier.fillMaxWidth(), Kind.Normal)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ring even on silent", style = T.body.copy(fontWeight = FontWeight.SemiBold))
                        Text("Reminders and warnings play at alarm volume, like an alarm clock. The Penalty Zone always does.", style = T.dim)
                    }
                    Switch(
                        checked = s.ringOnSilent,
                        onCheckedChange = { setRingOnSilent(ctx, it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.Blue, checkedThumbColor = C.Glow),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Voice pack: record each line (\"Quest has arrived\", \"Warning\", \"Penalty Zone\", \"Level up\") as its own audio file, then pick it here with Audio file.", style = T.dim)
            }

            SysWindow(title = "WEEKLY QUEST ASSIGNMENT") {
                Text("When the System asks you to set next week's quests.", style = T.dim)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DOW.forEachIndexed { i, d ->
                        SysChip(d.take(2), s.assignDow == i + 1, {
                            Repo.update(ctx) { it.copy(assignDow = i + 1) }
                            Alarms.scheduleSys(ctx, Alarms.Sys.ASSIGN)
                        }, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(8.dp))
                SysButton("Time: ${Game.hhmm(s.assignMin)}", {
                    TimePickerDialog(ctx, { _, h, m ->
                        Repo.update(ctx) { it.copy(assignMin = h * 60 + m) }
                        Alarms.scheduleSys(ctx, Alarms.Sys.ASSIGN)
                    }, s.assignMin / 60, s.assignMin % 60, true).show()
                }, Modifier.fillMaxWidth(), Kind.Normal)
                Text("Monday 09:00 warning and 12:00 auto-assign stay the same.", style = T.dim, modifier = Modifier.padding(top = 6.dp))
            }

            SysWindow(title = "SYSTEM ACCESS") { PermissionsPanel() }

            SysWindow(title = "BACKUP") {
                Text("Your data lives only on this phone. Keep a backup somewhere safe (Drive, email to yourself).", style = T.dim)
                Spacer(Modifier.height(10.dp))
                SysButton("Save backup file (with photos)", {
                    exporter.launch("ARISE-backup-${LocalDate.now()}.zip")
                }, Modifier.fillMaxWidth(), Kind.Primary)
                Spacer(Modifier.height(8.dp))
                SysButton("Restore from backup file", { importer.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth(), Kind.Normal)
                Spacer(Modifier.height(14.dp))
                Text("BACKUP CODE", style = T.label)
                Text("A text version without photos, quick to paste into a new phone.", style = T.dim)
                Spacer(Modifier.height(8.dp))
                SysButton(if (showCode) "Copy code again" else "Copy backup code", {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("ARISE backup code", Backup.code(s)))
                    showCode = true
                    msg = "Backup code copied. Paste it somewhere safe."
                }, Modifier.fillMaxWidth(), Kind.Normal)
                Spacer(Modifier.height(8.dp))
                SysField(codeIn, { codeIn = it }, label = "Restore from a code", hint = "Paste a backup code", singleLine = false)
                Spacer(Modifier.height(8.dp))
                SysButton("Restore", {
                    msg = if (Backup.fromCode(ctx, codeIn)) "Save restored." else "That code could not be read."
                    codeIn = ""
                }, Modifier.fillMaxWidth(), Kind.Normal, enabled = codeIn.isNotBlank())
            }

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
                Text("Erases all progress and runs registration again. Save a backup first.", style = T.dim)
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
                    Repo.update(ctx) {
                        GameState(
                            reminderSound = it.reminderSound, ringOnSilent = it.ringOnSilent, soundVersion = it.soundVersion,
                            sounds = it.sounds, soundNames = it.soundNames, assignDow = it.assignDow, assignMin = it.assignMin,
                        )
                    }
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
