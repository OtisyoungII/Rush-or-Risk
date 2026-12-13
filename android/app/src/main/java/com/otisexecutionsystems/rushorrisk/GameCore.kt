package com.otisexecutionsystems.rushorrisk

import kotlin.math.*

enum class Objective { CATCHES, SURVIVAL }
enum class Pattern { SINGLE, ALTERNATING, SWEEP, DOUBLE, STAGGERED, FAKEOUT, MIXED, BURST }
enum class Phase { READY, PLAYING, PAUSED, COMPLETE, GAME_OVER }

data class Level(val number: Int, val theme: String, val objective: Objective, val target: Int,
                 val patterns: List<Pattern>) {
    val spawnInterval = if (number <= 5) listOf(1.15, 1.10, 1.06, 1.02, 1.00)[number - 1]
        else max(0.48, 1.32 - min(number - 1, 12) * 0.065)
    val recordSpeed = min(520.0, 205.0 + min(number - 1, 12) * 24.0)
    val bossSpeed = min(270.0, 110.0 + min(number - 1, 12) * 13.0)
    val maximumRecords = if (number < 4) 1 else if (number < 12) 2 else 3
    val completionBonus = number * 100
    companion object {
        private fun row(n: Int, theme: String, objective: Objective, target: Int, vararg p: Pattern) = Level(n, theme, objective, target, p.toList())
        val all = listOf(
            row(1,"Warm Up",Objective.CATCHES,10,Pattern.SINGLE,Pattern.ALTERNATING,Pattern.SWEEP),
            row(2,"Warm Up",Objective.CATCHES,14,Pattern.ALTERNATING,Pattern.SINGLE,Pattern.SWEEP),
            row(3,"Warm Up",Objective.CATCHES,18,Pattern.ALTERNATING,Pattern.SWEEP,Pattern.SINGLE),
            row(4,"Finding the Beat",Objective.CATCHES,20,Pattern.ALTERNATING,Pattern.SWEEP),
            row(5,"Finding the Beat",Objective.CATCHES,24,Pattern.SWEEP,Pattern.STAGGERED),
            row(6,"Finding the Beat",Objective.SURVIVAL,35,Pattern.ALTERNATING,Pattern.STAGGERED),
            row(7,"Double Trouble",Objective.CATCHES,28,Pattern.DOUBLE,Pattern.STAGGERED),
            row(8,"Double Trouble",Objective.CATCHES,32,Pattern.DOUBLE,Pattern.ALTERNATING),
            row(9,"Double Trouble",Objective.SURVIVAL,45,Pattern.DOUBLE,Pattern.SWEEP),
            row(10,"Rush Hour",Objective.CATCHES,32,Pattern.MIXED,Pattern.DOUBLE),
            row(11,"Rush Hour",Objective.CATCHES,34,Pattern.MIXED,Pattern.STAGGERED),
            row(12,"Rush Hour",Objective.SURVIVAL,42,Pattern.MIXED,Pattern.BURST),
            row(13,"Rhythm Breaker",Objective.CATCHES,34,Pattern.FAKEOUT,Pattern.STAGGERED),
            row(14,"Rhythm Breaker",Objective.CATCHES,36,Pattern.FAKEOUT,Pattern.MIXED),
            row(15,"Rhythm Breaker",Objective.SURVIVAL,45,Pattern.FAKEOUT,Pattern.BURST),
            row(16,"Detroit After Dark",Objective.CATCHES,38,Pattern.MIXED,Pattern.BURST,Pattern.DOUBLE),
            row(17,"Detroit After Dark",Objective.CATCHES,40,Pattern.FAKEOUT,Pattern.BURST,Pattern.SWEEP),
            row(18,"Detroit After Dark",Objective.SURVIVAL,50,Pattern.MIXED,Pattern.BURST,Pattern.FAKEOUT),
            row(19,"Final Mix",Objective.CATCHES,44,*Pattern.entries.toTypedArray()),
            row(20,"Final Mix",Objective.SURVIVAL,60,*Pattern.entries.toTypedArray())
        )
        fun get(n: Int) = all[n.coerceIn(1,20)-1]
    }
}

data class Spawn(val x: Double, val delay: Double = 0.0, val fakeout: Boolean = false)
class SpawnDirector {
    var wave = 0; private set
    fun next(level: Level): List<Spawn> {
        val pattern = level.patterns[wave % level.patterns.size]
        val phase = wave % 6
        wave++
        return when (pattern) {
            Pattern.SINGLE -> listOf(Spawn(.5))
            Pattern.ALTERNATING -> listOf(Spawn(if (phase % 2 == 0) .22 else .78))
            Pattern.SWEEP -> listOf(Spawn(.14 + phase * .14))
            Pattern.DOUBLE -> listOf(Spawn(.28), Spawn(.72,.16))
            Pattern.STAGGERED -> listOf(Spawn(.35), Spawn(.65,.28))
            Pattern.FAKEOUT -> listOf(Spawn(if (phase < 3) .25 else .75,.32,true))
            Pattern.MIXED -> listOf(Spawn(.2 + phase % 4 * .2),Spawn(.8 - phase % 3 * .2,.22))
            Pattern.BURST -> listOf(Spawn(.3),Spawn(.5,.18),Spawn(.7,.36))
        }
    }
}

class GameSession(val level: Level, val endless: Boolean = false) {
    var phase = Phase.READY; private set
    var score = 0; private set
    var lives = 3; private set
    var streak = 0; private set
    var highestCombo = 0; private set
    var caught = 0; private set
    var missed = 0; private set
    var elapsed = 0.0; private set
    var shield = false; private set
    var slowRemaining = 0.0; private set
    var powerCue = ""; private set
    val multiplier get() = min(5, 1 + streak / 8)
    val progress get() = if (endless) score else if (level.objective == Objective.CATCHES) caught else min(level.target, elapsed.toInt())
    fun start() { if (phase == Phase.READY) phase = Phase.PLAYING }
    fun pause() { if (phase == Phase.PLAYING) phase = Phase.PAUSED }
    fun resume() { if (phase == Phase.PAUSED) phase = Phase.PLAYING }
    fun advance(dt: Double) {
        if (phase != Phase.PLAYING || !dt.isFinite() || dt <= 0) return
        val step = min(.1,dt)
        elapsed += step
        slowRemaining = max(0.0,slowRemaining-step)
        evaluate()
    }
    fun resolve(catch: Boolean) {
        if (phase != Phase.PLAYING) return
        powerCue = ""
        if (catch) {
            caught++
            streak++
            highestCombo = max(highestCombo,streak)
            score += 10 * multiplier
            if (caught % 15 == 0) { slowRemaining = 5.0; powerCue = "SLOW MOTION" }
            else if (caught % 10 == 0 && !shield) { shield = true; powerCue = "SHIELD READY" }
        } else {
            missed++
            streak = 0
            if (shield) { shield = false; powerCue = "SHIELD SAVED YOU" }
            else lives = max(0,lives-1)
            if (lives == 0) phase = Phase.GAME_OVER
        }
        evaluate()
    }
    private fun evaluate() {
        if (phase != Phase.PLAYING || endless) return
        val done = if (level.objective == Objective.CATCHES) caught >= level.target else elapsed + .000001 >= level.target
        if (done) {
            score += level.completionBonus + if (missed == 0) level.completionBonus / 2 else 0
            phase = Phase.COMPLETE
        }
    }
}

data class Record(var x: Double, var y: Double, var pending: Double = 0.0, var carried: Boolean = false)
class GameEngine(val session: GameSession) {
    val records = mutableListOf<Record>()
    var arenaHeightPx = 650.0
    var arenaWidthPx = 1200.0
    private val spawner = SpawnDirector()
    var catcher = .5; private set
    var target = .5; private set
    var boss = .5; private set
    private var bossDirection = 1.0
    var birdX = -.2; private set
    var quake = 0.0; private set
    var hazardCue = ""; private set
    private var spawnClock = 0.0
    private var windClock = 0.0
    private var birdClock = 0.0
    private var quakeClock = 0.0
    private var windElapsed = 0.0
    private var birdElapsed = 0.0
    private var quakeElapsed = 0.0
    private var windDirection = 1.0
    private var carried: Record? = null
    var windCatches = 0; private set
    var birdCatches = 0; private set
    var quakeCatches = 0; private set
    init { session.start() }
    fun move(x: Double) { target = x.coerceIn(.07,.93) }
    fun tick(dt: Double) {
        if (session.phase != Phase.PLAYING) return
        val step = dt.coerceIn(0.0,.1)
        session.advance(step)
        if (session.phase != Phase.PLAYING) return
        val speed = if (session.slowRemaining > 0) .62 else 1.0
        val gameStep = step * speed
        catcher += (target-catcher).coerceIn(-step*2.6,step*2.6)
        val bossSpeed = if (session.endless) 125.0 + min(12,(session.elapsed/15).toInt())*10 else session.level.bossSpeed
        boss += bossDirection * bossSpeed / arenaWidthPx.coerceAtLeast(1.0) * gameStep
        if (boss >= .95) { boss=.95; bossDirection = -1.0 }
        if (boss <= .05) { boss=.05; bossDirection = 1.0 }
        updateHazards(step)
        spawnClock += gameStep
        val interval = if (session.endless) max(.38,1.25-min(12,(session.elapsed/15).toInt())*.065) else session.level.spawnInterval
        if (spawnClock >= interval) {
            spawnClock -= interval
            val cap = if (session.endless) if (session.elapsed >= 90) 2 else 1 else session.level.maximumRecords
            if (records.size < cap) spawner.next(session.level).forEach { records.add(Record(it.x, 1.0, it.delay + if (it.fakeout) .32 else 0.0)) }
        }
        val fall = if (session.endless) 230.0 + min(12,(session.elapsed/15).toInt())*24 else session.level.recordSpeed
        val iterator = records.iterator()
        while (iterator.hasNext()) {
            val record = iterator.next()
            if (record.pending > 0) { record.pending -= gameStep; continue }
            if (record.carried) continue
            record.y -= fall / arenaHeightPx.coerceAtLeast(1.0) * gameStep
            if (windElapsed in .9..2.7) record.x = (record.x + windDirection * .13 * gameStep * ((record.y-.12)/.28).coerceIn(0.0,1.0)).coerceIn(.05,.95)
            if (record.y <= .12 && abs(record.x-catcher) <= .105) {
                iterator.remove(); session.resolve(true)
                if (windElapsed in .9..2.7) windCatches++
                if (birdElapsed > 0) birdCatches++
                if (quakeElapsed in 1.1..2.5) quakeCatches++
            } else if (record.y < -.04) { iterator.remove(); session.resolve(false) }
            if (session.phase != Phase.PLAYING) break
        }
    }
    private fun updateHazards(dt: Double) {
        val n = session.level.number
        if (n >= 5) {
            windClock += dt
            val interval = max(7.5,13.5-(n-5)*.32)
            if (windElapsed == 0.0 && windClock >= interval) { windClock = 0.0; windElapsed = .000001; windDirection *= -1 }
            if (windElapsed > 0) { windElapsed += dt; hazardCue = if (windElapsed < .9) "WIND INCOMING" else "WIND!"; if (windElapsed >= 2.7) { windElapsed = 0.0; hazardCue = "" } }
        }
        if (n >= 4) {
            birdClock += dt
            if (birdElapsed == 0.0 && birdClock >= max(8.5,17-(n-4)*.45) && windElapsed == 0.0 && quakeElapsed == 0.0) { birdClock = 0.0; birdElapsed = .000001 }
            if (birdElapsed > 0) {
                birdElapsed += dt
                val duration = max(2.2,3.8-n*.055)
                val progress = (birdElapsed/duration).coerceIn(0.0,1.0)
                birdX = -.08 + progress*1.16
                hazardCue = "BIRD!"
                if (progress in .42.. .46 && carried == null) {
                    val near = records.minByOrNull { abs(it.x-birdX) + abs(it.y-.65) }
                    if (near != null && abs(near.x-birdX) < .18 && abs(near.y-.65) < .22) {
                        if (n >= 8 && (spawner.wave + n) % 4 == 0) { near.carried = true; carried = near }
                        else near.x = (near.x + .055).coerceIn(.05,.95)
                    }
                }
                carried?.let { it.x = birdX; it.y = .65; if (progress >= .55) { it.carried = false; carried = null } }
                if (progress >= 1) { birdElapsed = 0.0; birdX = -.2; hazardCue = "" }
            }
        }
        if (n >= 10) {
            quakeClock += dt
            if (quakeElapsed == 0.0 && quakeClock >= max(14.0,24-(n-10)*.55) && windElapsed == 0.0 && birdElapsed == 0.0) { quakeClock = 0.0; quakeElapsed = .000001 }
            if (quakeElapsed > 0) {
                quakeElapsed += dt
                hazardCue = if (quakeElapsed < 1.1) "EARTHQUAKE INCOMING" else "EARTHQUAKE!"
                quake = if (quakeElapsed < 1.1) 0.0 else sin(quakeElapsed*PI*9)*.012
                if (quakeElapsed >= 2.5) { quakeElapsed = 0.0; quake = 0.0; hazardCue = "" }
            }
        }
    }
}
