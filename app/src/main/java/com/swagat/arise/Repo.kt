package com.swagat.arise

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** A System window the app should pop up (level up, rank up...). */
data class Popup(val title: String, val body: String)

/** Holds the one save file on the phone (app-private storage) and the live state. */
object Repo {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state
    val popup = MutableStateFlow<Popup?>(null)
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "arise.json")
        file = f
        _state.value = runCatching { json.decodeFromString(GameState.serializer(), f.readText()) }
            .getOrNull() ?: GameState()
    }

    @Synchronized
    fun update(ctx: Context, change: (GameState) -> GameState): GameState {
        init(ctx)
        val s = change(_state.value)
        _state.value = s
        save()
        return s
    }

    private fun save() {
        val f = file ?: return
        val tmp = File(f.parentFile, "arise.json.tmp")
        tmp.writeText(json.encodeToString(GameState.serializer(), _state.value))
        if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
    }

    /** Done / undo, from the app or from a notification button. */
    fun toggleDone(ctx: Context, id: String, fromNotification: Boolean = false) {
        var result: Game.Result? = null
        update(ctx) { s -> Game.toggleDone(s, id).also { result = it }.state }
        val r = result ?: return
        if (r.levelUp != null) {
            val body = buildString {
                append("You have reached Level ${r.levelUp}.")
                if (r.title != null) append("\nNew title acquired: ${r.title}")
                if (r.rankUp != null) append("\nYou are now a ${r.rankUp}-Rank Hunter.")
            }
            val title = if (r.rankUp != null) "RANK UP" else "LEVEL UP!"
            popup.value = Popup(title, body)
            if (fromNotification) Notifier.system(ctx, title, body)
        }
    }

    fun skip(ctx: Context, id: String, reason: String) {
        update(ctx) { Game.skip(it, id, reason) }
    }
}
