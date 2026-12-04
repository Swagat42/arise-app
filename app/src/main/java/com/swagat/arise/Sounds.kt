package com.swagat.arise

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File

/**
 * Your own audio for each event (a recorded System voice, any clip on the phone).
 * Android plays notification sounds itself, so the file is copied to a place the system can read:
 * the phone's Notifications/ARISE folder (Android 10+), or the app's shared files on older phones.
 */
object Sounds {
    fun displayName(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Custom sound"

    fun phoneSoundName(ctx: Context, uri: Uri): String =
        runCatching { RingtoneManager.getRingtone(ctx, uri)?.getTitle(ctx) }.getOrNull() ?: "Custom sound"

    /** Returns the uri to use as the channel sound, or null if the copy failed. */
    fun importFile(ctx: Context, src: Uri, event: String): Uri? = runCatching {
        val r = ctx.contentResolver
        val mime = r.getType(src) ?: "audio/mpeg"
        val ext = when {
            mime.contains("ogg") -> "ogg"; mime.contains("wav") -> "wav"; mime.contains("aac") -> "aac"
            mime.contains("mp4") || mime.contains("m4a") -> "m4a"; mime.contains("flac") -> "flac"; else -> "mp3"
        }
        val name = "ARISE_${event}_${System.currentTimeMillis()}.$ext"
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_NOTIFICATIONS + "/ARISE")
                put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val out = r.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
            r.openInputStream(src)?.use { input -> r.openOutputStream(out)?.use { input.copyTo(it) } }
            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            r.update(out, values, null, null)
            out
        } else {
            val dir = File(ctx.filesDir, "sounds").apply { mkdirs() }
            val f = File(dir, name)
            r.openInputStream(src)?.use { input -> f.outputStream().use { input.copyTo(it) } }
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            listOf("com.android.systemui", "android").forEach {
                ctx.grantUriPermission(it, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            uri
        }
    }.getOrNull()

    /** Save the choice; a new channel version makes Android pick up the new sound. */
    fun set(ctx: Context, event: String, uri: Uri?, name: String?) {
        Repo.update(ctx) { s ->
            val v = uri?.toString()
            val names = if (name == null) s.soundNames - event else s.soundNames + (event to name)
            if (event == Notifier.REMINDER) s.copy(reminderSound = v, soundNames = names, soundVersion = s.soundVersion + 1)
            else s.copy(
                sounds = if (v == null) s.sounds - event else s.sounds + (event to v),
                soundNames = names, soundVersion = s.soundVersion + 1,
            )
        }
        Notifier.ensureChannels(ctx)
    }

    fun label(ctx: Context, s: GameState, event: String): String {
        val uri = if (event == Notifier.REMINDER) s.reminderSound else s.sounds[event]
        if (uri == null) return if (event == Notifier.PENALTY) "Phone's default alarm" else "Phone's default notification sound"
        return s.soundNames[event] ?: phoneSoundName(ctx, Uri.parse(uri))
    }
}
