package com.swagat.arise

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** The System's rules. Pure functions over GameState. */
object Game {
    val STATS = listOf(
        "STR" to "Strength",
        "AGI" to "Agility",
        "VIT" to "Vitality",
        "INT" to "Intelligence",
        "CHA" to "Presence",
    )
    val AREAS = listOf("BODY", "SKIN", "SKILLS", "MIND", "MONEY")
    val DIFFICULTY = listOf("EASY", "NORMAL", "HARD")
    val QUEST_XP = listOf(5, 10, 20)

    private val RANKS = listOf(1 to "E", 4 to "D", 8 to "C", 12 to "B", 16 to "A", 20 to "S")
    private val TITLES = listOf(
        1 to "Awakened", 4 to "Iron Will", 8 to "Relentless",
        12 to "Unbowed", 16 to "Monarch in the Making", 20 to "The GOAT",
    )
    val RANK_LEVELS = RANKS

    val SKIP_REASONS = listOf("No time", "Tired / sick", "Forgot", "Travel", "Didn't feel like it", "Other")
    private val EXCUSED = setOf("Tired / sick", "Travel")
    const val EXCUSES_PER_WEEK = 2

    fun xpNeed(level: Int) = 150 + level * 25
    fun rankOf(level: Int) = RANKS.last { level >= it.first }.second
    fun titleOf(level: Int) = TITLES.last { level >= it.first }.second
    fun nextRank(level: Int) = RANKS.firstOrNull { it.first > level }
    val WEEKLY_XP = listOf(10, 20, 30)
    fun questXp(q: Quest) = (if (q.target > 0) WEEKLY_XP else QUEST_XP)[q.difficulty.coerceIn(0, 2)]

    /** Daily quests and every weekly quest ever assigned (ids are unique). */
    fun findQuest(s: GameState, id: String): Quest? =
        s.quests.find { it.id == id } ?: s.plans.values.asSequence().flatMap { it.quests.asSequence() }.find { it.id == id }

    fun today(): String = LocalDate.now().toString()
    fun nowTime(): String = LocalTime.now().withSecond(0).withNano(0).toString()

    fun dayNum(s: GameState): Int {
        val start = runCatching { LocalDate.parse(s.profile.startDate) }.getOrNull() ?: return 1
        return ChronoUnit.DAYS.between(start, LocalDate.now()).toInt() + 1
    }

    fun questsOn(s: GameState, date: LocalDate = LocalDate.now()): List<Quest> =
        s.quests.filter { date.dayOfWeek.value in it.days }
            .sortedBy { it.times.minOrNull() ?: 24 * 60 }

    fun isDone(s: GameState, id: String, date: String = today()) = s.done[date]?.contains(id) == true
    fun skipOf(s: GameState, id: String, date: String = today()): Skip? = s.skips[date]?.get(id)
    fun isOpen(s: GameState, id: String, date: String = today()) = !isDone(s, id, date) && skipOf(s, id, date) == null

    fun xpToday(s: GameState): Int = s.xpLog[today()] ?: 0

    fun log(s: GameState, msg: String): GameState =
        s.copy(log = (listOf(LogEntry(today(), nowTime(), msg)) + s.log).take(150))

    data class Result(val state: GameState, val levelUp: Int? = null, val rankUp: String? = null, val title: String? = null)

    fun gainXp(s0: GameState, n: Int): Result {
        val r0 = rankOf(s0.level)
        val t0 = titleOf(s0.level)
        var level = s0.level
        var xp = s0.xp + n
        while (xp >= xpNeed(level)) { xp -= xpNeed(level); level++ }
        val t = today()
        var s = s0.copy(level = level, xp = xp, totalXp = s0.totalXp + n, xpLog = s0.xpLog + (t to ((s0.xpLog[t] ?: 0) + n)))
        val lvUp = if (level > s0.level) level else null
        if (lvUp != null) s = log(s, "Level up. Reached Level $level.")
        val r1 = rankOf(level)
        val rankUp = if (r1 != r0) r1 else null
        if (rankUp != null) s = log(s, "Rank up: $r1-Rank.")
        val t1 = titleOf(level)
        return Result(s, lvUp, rankUp, if (t1 != t0) t1 else null)
    }

    fun loseXp(s: GameState, n: Int): GameState {
        val t = today()
        return s.copy(
            xp = (s.xp - n).coerceAtLeast(0),
            totalXp = (s.totalXp - n).coerceAtLeast(0),
            xpLog = s.xpLog + (t to ((s.xpLog[t] ?: 0) - n)),
        )
    }

    /** Tap Done: completes the quest, or undoes it if it was already done today. */
    fun toggleDone(s0: GameState, id: String, date: String = today()): Result {
        val q = findQuest(s0, id) ?: return Result(s0)
        val list = s0.done[date].orEmpty()
        val stat = s0.stats[q.stat] ?: 10
        return if (id in list) {
            val s = loseXp(s0, questXp(q)).copy(
                done = s0.done + (date to (list - id)),
                stats = s0.stats + (q.stat to (stat - 1)),
            )
            Result(s)
        } else {
            var s = s0.copy(
                done = s0.done + (date to (list + id)),
                skips = s0.skips + (date to (s0.skips[date].orEmpty() - id)),
                stats = s0.stats + (q.stat to (stat + 1)),
            )
            s = log(s, "${q.name}: done. +${questXp(q)} EXP, +1 ${q.stat}.")
            gainXp(s, questXp(q))
        }
    }

    fun excusesThisWeek(s: GameState, date: LocalDate = LocalDate.now()): Int {
        val monday = date.with(DayOfWeek.MONDAY)
        return (0..6).sumOf { i ->
            s.skips[monday.plusDays(i.toLong()).toString()].orEmpty().values.count { it.excused }
        }
    }

    /** Skip with a reason. Sick/Travel count as excused (protects the streak) up to 2 a week. */
    fun skip(s0: GameState, id: String, reason: String, date: String = today()): GameState {
        val q = findQuest(s0, id) ?: return s0
        if (isDone(s0, id, date)) return s0
        val base = reason.substringBefore(":").trim()
        val excused = base in EXCUSED && excusesThisWeek(s0, LocalDate.parse(date)) < EXCUSES_PER_WEEK
        val skip = Skip(reason, excused, nowTime())
        val s = s0.copy(skips = s0.skips + (date to (s0.skips[date].orEmpty() + (id to skip))))
        return log(s, "${q.name}: skipped. Reason: $reason${if (excused) " (excused)" else ""}.")
    }

    /** The next quest reminder still open today, as (quest, minute). */
    fun nextQuest(s: GameState): Pair<Quest, Int>? {
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        return questsOn(s)
            .filter { isOpen(s, it.id) }
            .flatMap { q -> q.times.map { q to it } }
            .sortedBy { it.second }
            .let { all -> all.firstOrNull { it.second >= now } ?: all.firstOrNull() }
    }

    fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)

    fun newId() = java.util.UUID.randomUUID().toString().take(8)
}
