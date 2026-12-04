package com.swagat.arise

import kotlinx.serialization.Serializable

/** One quest the player created. times = minutes after midnight; days = 1 (Mon) .. 7 (Sun). */
@Serializable
data class Quest(
    val id: String,
    val name: String,
    val area: String,
    val stat: String,
    val difficulty: Int = 1,
    val times: List<Int> = emptyList(),
    val days: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val note: String = "",
)

@Serializable
data class Profile(
    val name: String = "",
    val questDays: Int = 90,
    val focus: List<String> = emptyList(),
    val mainGoal: String = "",
    val goal30: String = "",
    val weight: String = "",
    val waist: String = "",
    val height: String = "",
    val wakeMin: Int = 6 * 60 + 30,
    val bedMin: Int = 23 * 60,
    val difficulty: Int = 1,
    val startDate: String = "",
)

@Serializable
data class Skip(val reason: String, val excused: Boolean = false, val time: String = "")

@Serializable
data class LogEntry(val date: String, val time: String, val msg: String)

@Serializable
data class GameState(
    val v: Int = 1,
    val awake: Boolean = false,
    val profile: Profile = Profile(),
    val quests: List<Quest> = emptyList(),
    /** date (yyyy-MM-dd) -> ids of quests completed that day */
    val done: Map<String, List<String>> = emptyMap(),
    /** date -> quest id -> reason */
    val skips: Map<String, Map<String, Skip>> = emptyMap(),
    val level: Int = 1,
    val xp: Int = 0,
    val totalXp: Int = 0,
    val stats: Map<String, Int> = Game.STATS.associate { it.first to 10 },
    val log: List<LogEntry> = emptyList(),
    /** Reminder sound picked from the phone (content uri); null = phone's default notification sound. */
    val reminderSound: String? = null,
    val soundVersion: Int = 0,
    val ringOnSilent: Boolean = false,
)
