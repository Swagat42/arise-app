package com.swagat.arise

import kotlinx.serialization.Serializable

/**
 * One quest the player created. times = minutes after midnight; days = 1 (Mon) .. 7 (Sun).
 * target = 0 for a daily quest; for a weekly quest, how many times this week (e.g. 3).
 */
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
    val target: Int = 0,
)

/** The weekly quest the player assigns each week (week starts Monday). */
@Serializable
data class WeekPlan(
    val weekStart: String,
    val goal: String = "",
    val quests: List<Quest> = emptyList(),
    val autoFilled: Boolean = false,
    val judged: Boolean = false,
    val passed: Boolean? = null,
)

@Serializable
data class Penalty(val task: String, val loss: Int, val since: String, val week: String)

@Serializable
data class CheckIn(
    val date: String,
    val weight: Double? = null,
    val waist: Double? = null,
    val photo: String? = null,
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

    // Phase 2 — weekly
    /** weekStart (Monday) -> that week's plan */
    val plans: Map<String, WeekPlan> = emptyMap(),
    val penalty: Penalty? = null,
    /** Hell difficulty: the streak only counts days from this date on */
    val streakFrom: String = "",
    /** date -> reason check done for open quests at bedtime */
    val reasonChecked: List<String> = emptyList(),

    // Phase 3 — results
    /** weekStart -> weekly check-in */
    val checkins: Map<String, CheckIn> = emptyMap(),
    /** date -> EXP earned that day */
    val xpLog: Map<String, Int> = emptyMap(),
    /** date -> level at the end of that day */
    val levelLog: Map<String, Int> = emptyMap(),
    /** 30-day period index (1-based) -> milestone the player set for it */
    val monthGoals: Map<Int, String> = emptyMap(),
    /** monthly evaluations already shown */
    val monthsSeen: List<Int> = emptyList(),

    // Phase 4 — extras
    /** event ("warning", "penalty", "system") -> sound uri. The reminder sound stays in reminderSound. */
    val sounds: Map<String, String> = emptyMap(),
    /** event -> display name of the chosen sound */
    val soundNames: Map<String, String> = emptyMap(),
    /** weekly assignment notice: day 1 (Mon) .. 7 (Sun) and minute after midnight */
    val assignDow: Int = 7,
    val assignMin: Int = 20 * 60,
)
