package com.swagat.arise

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Backup file (everything, photos included) and backup code (text, no photos). */
object Backup {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun photoName(path: String) = File(path).name

    fun exportZip(ctx: Context, out: Uri): Boolean = runCatching {
        Repo.init(ctx)
        val s = Repo.state.value
        val photos = s.checkins.values.mapNotNull { it.photo }.map { File(it) }.filter { it.exists() }
        val portable = s.copy(checkins = s.checkins.mapValues { (_, c) -> c.copy(photo = c.photo?.let { "photos/" + photoName(it) }) })
        ctx.contentResolver.openOutputStream(out)?.use { os ->
            ZipOutputStream(os).use { z ->
                z.putNextEntry(ZipEntry("arise.json"))
                z.write(json.encodeToString(GameState.serializer(), portable).toByteArray())
                z.closeEntry()
                photos.forEach { f ->
                    z.putNextEntry(ZipEntry("photos/" + f.name))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
        } ?: return@runCatching false
        true
    }.getOrDefault(false)

    fun importZip(ctx: Context, src: Uri): Boolean = runCatching {
        var state: GameState? = null
        val dir = File(ctx.filesDir, "photos").apply { mkdirs() }
        ctx.contentResolver.openInputStream(src)?.use { ins ->
            ZipInputStream(ins).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    when {
                        e.name == "arise.json" -> state = json.decodeFromString(GameState.serializer(), z.readBytes().decodeToString())
                        e.name.startsWith("photos/") && !e.isDirectory -> {
                            val f = File(dir, File(e.name).name) // name only: never write outside the photos folder
                            f.outputStream().use { z.copyTo(it) }
                        }
                    }
                    z.closeEntry()
                    e = z.nextEntry
                }
            }
        }
        val s = state ?: return@runCatching false
        val fixed = s.copy(checkins = s.checkins.mapValues { (_, c) ->
            c.copy(photo = c.photo?.let { File(dir, File(it).name).absolutePath })
        })
        apply(ctx, fixed)
        true
    }.getOrDefault(false)

    fun code(s: GameState): String {
        val noPhotos = s.copy(checkins = s.checkins.mapValues { (_, c) -> c.copy(photo = null) }, log = s.log.take(30))
        val bytes = ByteArrayOutputStream().also { b ->
            GZIPOutputStream(b).use { it.write(json.encodeToString(GameState.serializer(), noPhotos).toByteArray()) }
        }.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun fromCode(ctx: Context, code: String): Boolean = runCatching {
        val bytes = Base64.decode(code.trim(), Base64.DEFAULT)
        val text = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().decodeToString() }
        val s = json.decodeFromString(GameState.serializer(), text)
        if (!s.awake) return@runCatching false
        apply(ctx, s)
        true
    }.getOrDefault(false)

    private fun apply(ctx: Context, s: GameState) {
        val cur = Repo.state.value
        Repo.update(ctx) { s.copy(soundVersion = maxOf(s.soundVersion, cur.soundVersion) + 1) }
        Notifier.ensureChannels(ctx)
        Alarms.scheduleAll(ctx)
    }
}
