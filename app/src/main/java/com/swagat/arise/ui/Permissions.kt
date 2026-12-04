package com.swagat.arise.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.swagat.arise.Alarms
import com.swagat.arise.Notifier
import kotlinx.coroutines.delay

fun ignoresBattery(ctx: Context): Boolean =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

/** The three things Android needs so reminders arrive on time. Refreshes itself every second. */
@SuppressLint("BatteryLife")
@Composable
fun PermissionsPanel() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1000); tick++ } }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val fresh = tick >= 0 // re-read the statuses on every tick
    val notif = fresh && Notifier.canPost(ctx)
    val exact = fresh && Alarms.canExact(ctx)
    val battery = fresh && ignoresBattery(ctx)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PermRow("Notifications", "So the System can call you.", notif) {
            if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
        PermRow("Exact alarms", "19:00 means 19:00, not 19:07.", exact) {
            if (Build.VERSION.SDK_INT >= 31) {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
            }
        }
        PermRow("Don't put ARISE to sleep", "Stops the phone killing reminders. Uses no extra battery.", battery) {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
        }
        Text(
            "Xiaomi / Redmi / Oppo / Vivo / Realme: also turn on Autostart for ARISE in the phone's app settings.",
            style = T.dim,
        )
    }
}

@Composable
private fun PermRow(title: String, why: String, granted: Boolean, onAllow: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body.copy(fontWeight = FontWeight.SemiBold, color = if (granted) C.Ok else C.Ink))
            Spacer(Modifier.height(2.dp))
            Text(why, style = T.dim)
        }
        if (granted) Text("✓ ON", style = T.label.copy(color = C.Ok))
        else SysButton("Allow", onAllow, kind = Kind.Primary)
    }
}
