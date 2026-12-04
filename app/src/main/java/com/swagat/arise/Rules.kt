package com.swagat.arise

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

/** Something the System must announce (popup in the app, notification if closed). */
data class SysEvent(val title: String, val body: String, val penalty: Boolean = false)

/** Phase 2: weekly quests, judgement, penalties, streaks, bedtime reason check. */
object Week {
    const val REWARD = 60
    val PENALTIES = listOf(
        "50 burpees. No break longer than 30 seconds.",
        "3 rounds of a 2-minute plank.",
        "5 km walk. Phone stays home.",
        "100 jumping jacks, then 50 squats.",
        "100 push-ups, any number of sets.",
        "5 extra coding problems before any entertainment.",
    )

    fun startOf(d: LocalDate): LocalDate = d.with(DayOfWeek.MONDAY)
    fun current(): String = startOf(LocalDate.now()).toString()
    fun next(): String = startOf(LocalDate.now()).plusWeeks(1).toString()
    fun first(s: GameState): String =
        startOf(runCatching { LocalDate.parse(s.profile.startDate) }.getOrDefault(LocalDate.now())).toString()

    fun plan(s: GameState, ws: String = current()): WeekPlan? = s.plans[ws]

    fun count(s: GameState, q: Quest, ws: String): Int {
        val m = LocalDate.parse(ws)
        return (0..6).count { s.done[m.plusDays(it.toLong()).toString()]?.contains(q.id) == true }
    }

    fun passed(s: GameState, p: WeekPlan) = p.quests.all { count(s, it, p.weekStart) >= it.target }

    /** (done, needed) over all weekly quests, capped per quest. */
    fun progress(s: GameState, p: WeekPlan): Pair<Int, Int> =
        p.quests.sumOf { minOf(count(s, it, p.weekStart), it.target) } to p.quests.sumOf { it.target }

    fun lastPlanBefore(s: GameState, ws: String): WeekPlan? =
        s.plans.filterKeys { it < ws }.maxByOrNull { it.key }?.value

    /** Copy a plan into another week. hard = the System's punishment for not assigning one. */
    fun copyPlan(p: WeekPlan, ws: String, hard: Boolean) = WeekPlan(
        weekStart = ws,
        goal = p.goal,
        quests = p.quests.map { it.copy(id = Game.newId(), difficulty = if (hard) 2 else it.difficulty) },
        autoFilled = hard,
    )

    fun autoFill(s: GameState, ws: String): GameState {
        if (s.plans[ws] != null) return s
        val last = lastPlanBefore(s, ws) ?: return s
        val s1 = s.copy(plans = s.plans + (ws to copyPlan(last, ws, hard = true)))
        return Game.log(s1, "No weekly quest assigned. The System reused last week's on HARD.")
    }

    /** Judge one finished week. */
    fun judge(s0: GameState, ws: String, events: MutableList<SysEvent>): GameState {
        val p = s0.plans[ws] ?: return s0
        if (p.judged || p.quests.isEmpty()) return s0.copy(plans = s0.plans + (ws to p.copy(judged = true, passed = p.quests.isEmpty() || p.passed == true)))
        val ok = passed(s0, p)
        var s = s0.copy(plans = s0.plans + (ws to p.copy(judged = true, passed = ok)))
        if (ok) {
            s = Game.log(s, "Weekly quest complete. +$REWARD EXP.")
            val r = Game.gainXp(s, REWARD)
            s = r.state
            events += SysEvent("WEEKLY QUEST COMPLETE", "Every weekly quest cleared.\nReward: +$REWARD EXP.")
            if (r.levelUp != null) events += SysEvent("LEVEL UP!", "You have reached Level ${r.levelUp}.")
            return s
        }
        val missed = p.quests.filter { count(s0, it, ws) < it.target }
            .joinToString(", ") { "${it.name} ${count(s0, it, ws)}/${it.target}" }
        when (s.profile.difficulty) {
            0 -> {
                s = Game.log(s, "Weekly quest failed: $missed.")
                events += SysEvent("WARNING", "Weekly quest failed.\n$missed")
            }
            else -> {
                if (s.penalty == null) {
                    val loss = (s.xp * 0.2).toInt()
                    s = Game.loseXp(s, loss)
                    s = s.copy(penalty = Penalty(PENALTIES.random(), loss, Game.today(), ws))
                    if (s.profile.difficulty == 2) s = s.copy(streakFrom = LocalDate.parse(ws).plusDays(7).toString())
                    s = Game.log(s, "Weekly quest failed. Penalty Zone. −$loss EXP.")
                    events += SysEvent("PENALTY ZONE", "You failed last week's quest.\n$missed", penalty = true)
                }
            }
        }
        return s
    }

    /**
     * Brings the save up to date: judges finished weeks, auto-fills a missing plan after
     * Monday 12:00. Safe to call any time (app open, alarms).
     */
    fun rollover(s0: GameState, events: MutableList<SysEvent>): GameState {
        if (!s0.awake) return s0
        var s = s0
        val cur = current()
        var w = LocalDate.parse(first(s))
        var guard = 0
        while (w.toString() < cur && guard++ < 60) {
            val ws = w.toString()
            if (s.plans[ws] == null) s = autoFill(s, ws)
            s = judge(s, ws, events)
            w = w.plusWeeks(1)
        }
        val now = LocalDateTime.now()
        val pastMondayNoon = now.dayOfWeek != DayOfWeek.MONDAY || now.hour >= 12
        if (s.plans[cur] == null && pastMondayNoon && cur != first(s)) s = autoFill(s, cur)
        return s
    }

    // ---------- streaks ----------

    /** null = no daily quests that day (doesn't break a streak). */
    fun clearDay(s: GameState, d: LocalDate): Boolean? {
        val qs = Game.questsOn(s, d)
        if (qs.isEmpty()) return null
        val ds = d.toString()
        return qs.all { Game.isDone(s, it.id, ds) || Game.skipOf(s, it.id, ds)?.excused == true }
    }

    fun perfectDay(s: GameState, d: LocalDate): Boolean {
        val qs = Game.questsOn(s, d)
        return qs.isNotEmpty() && qs.all { Game.isDone(s, it.id, d.toString()) }
    }

    private fun floorDate(s: GameState): LocalDate {
        val start = runCatching { LocalDate.parse(s.profile.startDate) }.getOrDefault(LocalDate.now())
        val from = runCatching { LocalDate.parse(s.streakFrom) }.getOrNull()
        return if (from != null && from.isAfter(start)) from else start
    }

    fun streak(s: GameState): Int {
        val floor = floorDate(s)
        var d = LocalDate.now()
        if (clearDay(s, d) != true) d = d.minusDays(1)
        var n = 0
        while (!d.isBefore(floor)) {
            when (clearDay(s, d)) {
                true -> n++
                false -> return n
                null -> {}
            }
            d = d.minusDays(1)
        }
        return n
    }

    fun bestStreak(s: GameState, from: LocalDate, to: LocalDate): Int {
        var best = 0; var cur = 0; var d = from
        while (!d.isAfter(to)) {
            when (clearDay(s, d)) { true -> { cur++; best = maxOf(best, cur) }; false -> cur = 0; null -> {} }
            d = d.plusDays(1)
        }
        return best
    }

    // ---------- reason check ----------

    fun unresolved(s: GameState, date: String): List<Quest> =
        Game.questsOn(s, LocalDate.parse(date)).filter { Game.isOpen(s, it.id, date) }

    /** Earliest past day (last 3 days) with quests left open and no reasons given. */
    fun pendingReasonDate(s: GameState): String? {
        if (!s.awake) return null
        val start = runCatching { LocalDate.parse(s.profile.startDate) }.getOrNull() ?: return null
        val today = LocalDate.now()
        for (i in 3 downTo 1) {
            val d = today.minusDays(i.toLong())
            if (d.isBefore(start)) continue
            val ds = d.toString()
            if (ds !in s.reasonChecked && unresolved(s, ds).isNotEmpty()) return ds
        }
        return null
    }

    // ---------- miss patterns (weekly review) ----------

    data class Pattern(val quest: String, val missed: Int, val topReason: String?, val tip: String?)

    fun patterns(s: GameState, ws: String): List<Pattern> {
        val m = LocalDate.parse(ws)
        val days = (0..6).map { m.plusDays(it.toLong()) }.filter { !it.isAfter(LocalDate.now().minusDays(1)) }
        val all = s.quests + (s.plans[ws]?.quests ?: emptyList())
        return all.mapNotNull { q ->
            val reasons = mutableListOf<String>()
            var missed = 0
            days.forEach { d ->
                val ds = d.toString()
                val scheduled = if (q.target > 0) false else d.dayOfWeek.value in q.days
                if (scheduled && !Game.isDone(s, q.id, ds)) {
                    missed++
                    Game.skipOf(s, q.id, ds)?.let { reasons += it.reason.substringBefore(":") }
                }
            }
            if (q.target > 0) {
                val c = count(s, q, ws)
                if (c < q.target) missed = q.target - c
                days.forEach { d -> Game.skipOf(s, q.id, d.toString())?.let { reasons += it.reason.substringBefore(":") } }
            }
            if (missed == 0) return@mapNotNull null
            val top = reasons.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            val time = q.times.minOrNull()?.let { Game.hhmm(it) }
            val tip = when (top) {
                "No time" -> "Move it to a freer time${if (time != null) " (now $time)" else ""}, or make it smaller."
                "Forgot" -> "Add a second reminder time."
                "Didn't feel like it" -> "Drop it to EASY for a week, then build back up."
                "Tired / sick" -> "Recover first. Keep the quest, lower the difficulty."
                else -> null
            }
            Pattern(q.name, missed, top, tip)
        }.sortedByDescending { it.missed }
    }
}

/** Phase 3: 30-day periods, monthly evaluation, stat grades, rank pace. */
object Month {
    val GRADES = listOf(0.0 to "E", 0.1 to "D", 0.25 to "C", 0.45 to "B", 0.65 to "A", 0.85 to "S")

    fun start(s: GameState): LocalDate = runCatching { LocalDate.parse(s.profile.startDate) }.getOrDefault(LocalDate.now())
    fun periods(s: GameState): Int = ceil(s.profile.questDays / 30.0).toInt().coerceAtLeast(1)
    fun range(s: GameState, k: Int): Pair<LocalDate, LocalDate> {
        val from = start(s).plusDays(((k - 1) * 30).toLong())
        val end = start(s).plusDays((minOf(k * 30, s.profile.questDays) - 1).toLong())
        return from to end
    }
    fun current(s: GameState): Int = ((Game.dayNum(s) - 1) / 30 + 1).coerceIn(1, periods(s))
    fun finished(s: GameState): List<Int> = (1..periods(s)).filter { range(s, it).second.isBefore(LocalDate.now()) }
    fun pending(s: GameState): Int? = if (!s.awake) null else finished(s).firstOrNull { it !in s.monthsSeen }

    data class Eval(
        val k: Int, val from: LocalDate, val to: LocalDate, val days: Int,
        val perfectDays: Int, val clearDays: Int, val completion: Double, val bestStreak: Int,
        val weeksPassed: Int, val weeksJudged: Int, val xp: Int, val levelStart: Int, val levelEnd: Int,
        val statGains: Map<String, Int>, val weight: Pair<Double?, Double?>, val waist: Pair<Double?, Double?>,
        val photos: Pair<String?, String?>, val mostMissed: Pair<String, Int>?, val strongest: Pair<String, Int>?,
        val topReasons: List<Pair<String, Int>>, val grade: String,
    )

    fun gradeFor(pct: Double) = when {
        pct >= 0.95 -> "S"; pct >= 0.85 -> "A"; pct >= 0.70 -> "B"; pct >= 0.55 -> "C"; pct >= 0.40 -> "D"; else -> "E"
    }

    fun evaluate(s: GameState, k: Int): Eval {
        val (from, end) = range(s, k)
        val to = minOf(end, LocalDate.now())
        val dates = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
        var scheduled = 0; var done = 0; var perfect = 0; var clear = 0
        val perQuest = mutableMapOf<String, IntArray>() // name -> [scheduled, done]
        val reasons = mutableMapOf<String, Int>()
        val gains = mutableMapOf<String, Int>()
        dates.forEach { d ->
            val ds = d.toString()
            val qs = Game.questsOn(s, d)
            qs.forEach { q ->
                scheduled++
                val a = perQuest.getOrPut(q.name) { IntArray(2) }
                a[0]++
                if (Game.isDone(s, q.id, ds)) { done++; a[1]++ }
            }
            if (Week.perfectDay(s, d)) perfect++
            if (Week.clearDay(s, d) == true) clear++
            s.skips[ds].orEmpty().values.forEach { r -> reasons.merge(r.reason.substringBefore(":"), 1) { a, b -> a + b } }
            s.done[ds].orEmpty().forEach { id -> Game.findQuest(s, id)?.let { q -> gains.merge(q.stat, 1) { a, b -> a + b } } }
        }
        val weeks = s.plans.values.filter { val w = LocalDate.parse(it.weekStart); !w.isBefore(from.minusDays(6)) && !w.isAfter(to) && it.judged }
        val inRange = { d: String -> val x = LocalDate.parse(d); !x.isBefore(from) && !x.isAfter(to) }
        val xp = s.xpLog.filterKeys(inRange).values.sum()
        val lvStart = s.levelLog.filterKeys { it < from.toString() }.maxByOrNull { it.key }?.value ?: 1
        val lvEnd = s.levelLog.filterKeys { it <= to.toString() }.maxByOrNull { it.key }?.value ?: s.level
        val ci = s.checkins.values.filter { inRange(it.date) }.sortedBy { it.date }
        val prevCi = s.checkins.values.filter { it.date < from.toString() }.maxByOrNull { it.date }
        val startW = prevCi?.weight ?: ci.firstOrNull { it.weight != null }?.weight ?: s.profile.weight.toDoubleOrNull()?.takeIf { k == 1 }
        val startWaist = prevCi?.waist ?: ci.firstOrNull { it.waist != null }?.waist ?: s.profile.waist.toDoubleOrNull()?.takeIf { k == 1 }
        val pct = if (scheduled == 0) 0.0 else done.toDouble() / scheduled
        return Eval(
            k = k, from = from, to = end, days = dates.size,
            perfectDays = perfect, clearDays = clear, completion = pct,
            bestStreak = Week.bestStreak(s, from, to),
            weeksPassed = weeks.count { it.passed == true }, weeksJudged = weeks.size,
            xp = xp, levelStart = lvStart, levelEnd = lvEnd, statGains = gains,
            weight = startW to ci.lastOrNull { it.weight != null }?.weight,
            waist = startWaist to ci.lastOrNull { it.waist != null }?.waist,
            photos = ci.firstOrNull { it.photo != null }?.photo to ci.lastOrNull { it.photo != null }?.photo,
            mostMissed = perQuest.map { it.key to (it.value[0] - it.value[1]) }.filter { it.second > 0 }.maxByOrNull { it.second },
            strongest = perQuest.filter { it.value[0] > 0 }.map { it.key to (it.value[1] * 100 / it.value[0]) }.maxByOrNull { it.second },
            topReasons = reasons.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value },
            grade = gradeFor(pct),
        )
    }

    // ----- stat grades -----

    /** Most a stat could grow over the whole main quest, from the quests that feed it. */
    fun statMax(s: GameState, stat: String): Int {
        val weeks = s.profile.questDays / 7.0
        val daily = s.quests.filter { it.stat == stat }.sumOf { it.days.size * weeks }
        val weekly = (Week.plan(s) ?: Week.lastPlanBefore(s, Week.next()))?.quests
            ?.filter { it.stat == stat }?.sumOf { it.target * weeks } ?: 0.0
        return (daily + weekly).toInt().coerceAtLeast(10)
    }

    /** (grade, progress inside that grade 0..1, points to next grade or 0) */
    fun statGrade(s: GameState, stat: String): Triple<String, Float, Int> {
        val v = s.stats[stat] ?: 10
        val max = statMax(s, stat)
        val f = ((v - 10).toDouble() / max).coerceAtLeast(0.0)
        val gi = GRADES.indexOfLast { f >= it.first }.coerceAtLeast(0)
        val lo = GRADES[gi].first
        val nx = GRADES.getOrNull(gi + 1) ?: return Triple("S", 1f, 0)
        val p = ((f - lo) / (nx.first - lo)).toFloat()
        val more = ceil(10 + nx.first * max - v).toInt().coerceAtLeast(1)
        return Triple(GRADES[gi].second, p, more)
    }

    // ----- rank pace -----

    fun cumXp(level: Int): Int = (1 until level).sumOf { Game.xpNeed(it) }

    /** EXP needed for the next rank, and the date you'd reach it at your last-7-days pace. */
    fun rankPace(s: GameState): Pair<Int, LocalDate?>? {
        val nx = Game.nextRank(s.level) ?: return null
        val need = cumXp(nx.first) - (cumXp(s.level) + s.xp)
        val days = minOf(7, Game.dayNum(s)).coerceAtLeast(1)
        val sum = (0 until days).sumOf { s.xpLog[LocalDate.now().minusDays(it.toLong()).toString()] ?: 0 }
        val avg = sum.toDouble() / days
        val date = if (avg > 0) LocalDate.now().plusDays(ceil(need / avg).toLong()) else null
        return need to date
    }

    fun daysLeft(s: GameState): Long =
        ChronoUnit.DAYS.between(LocalDate.now(), start(s).plusDays(s.profile.questDays.toLong() - 1)).coerceAtLeast(0)
}
