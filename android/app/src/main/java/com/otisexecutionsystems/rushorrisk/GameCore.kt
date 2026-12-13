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

class GameSession(val level: Level, val endless: Boolean = false, maximumLives: Int = 3) {
    var phase = Phase.READY; private set
    var score = 0; private set
    var lives = maximumLives.coerceAtLeast(1); private set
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

data class Record(var x: Double, var y: Double, var pending: Double = 0.0, var carried: Boolean = false,
                  var releaseGrace: Double = 0.0, var wobblePhase: Double = 0.0, var spin: Double = 0.0,
                  var telegraphAge: Double = 0.0, var fakeout: Boolean = false)
object ArtworkMetrics {
    fun birdScale(arenaWidthPx: Double, arenaHeightPx: Double, density: Double): Double {
        val unitPoints=min(arenaWidthPx,arenaHeightPx)/density.coerceAtLeast(.1)
        return density*min(1.25,max(.9,unitPoints/320))
    }
    const val birdBodyWidthPoints=104.0
    const val birdBodyHeightPoints=70.0
}
class GameEngine(val session: GameSession) {
    val records = mutableListOf<Record>()
    var arenaHeightPx = 650.0
    var arenaWidthPx = 1200.0
    var bossHeightPx = 120.0
    var pointPx = 1.0
    var recordSizePx = 42.0
    var catcherWidthPx = 154.0
    var catcherHeightPx = 24.0
    var reducedMotion = false
    private val spawner = SpawnDirector()
    var catcher = .5; private set
    var target = .5; private set
    var boss = .5; private set
    private var bossDirection = 1.0
    var birdX = -.2; private set
    var birdY = .65; private set
    var birdSide = -1; private set
    var birdAnimationTime = 0.0; private set
    var quake = 0.0; private set
    var hazardCue = ""; private set
    private var spawnClock = if (!session.endless && session.level.number <= 5) session.level.spawnInterval else 0.0
    private var introRemaining = if (!session.endless && session.level.number <= 5) .20 else 1.35
    private var windCountdown = 6.0
    private var birdCountdown = 8.0
    private var quakeCountdown = 15.0
    private var windElapsed = 0.0
    private var birdElapsed = 0.0
    private var quakeElapsed = 0.0
    private var windSpec: WindSpec? = null
    private var birdSpec: BirdSpec? = null
    private var quakeSpec: QuakeSpec? = null
    private val windDirector = WindDirector(session.level.number.toULong()*0xA11CE5EDUL)
    private val birdDirector = BirdDirector(session.level.number.toULong()*0xB1AD5EEDUL)
    private val recovery = HazardRecovery()
    private var birdDidInteract = false
    private var carried: Record? = null
    var windCatches = 0; private set
    var birdCatches = 0; private set
    var quakeCatches = 0; private set
    init { session.start() }
    val acceptingInput get() = session.phase == Phase.PLAYING && introRemaining <= 0
    fun move(x: Double) {
        val half=catcherWidthPx/(2*arenaWidthPx.coerceAtLeast(1.0))
        target=x.coerceIn(half,1-half)
    }
    fun dragTo(x: Double) { if (acceptingInput) { move(x); catcher=target } }
    fun tick(dt: Double) {
        if (session.phase != Phase.PLAYING) return
        val step = dt.coerceIn(0.0,.1)
        if (introRemaining > 0) { introRemaining -= step; return }
        session.advance(step)
        if (session.phase != Phase.PLAYING) return
        val speed = if (session.slowRemaining > 0) .62 else 1.0
        val gameStep = step * speed
        catcher += (target-catcher).coerceIn(-step*2.6,step*2.6)
        val bossSpeed = if (session.endless) 125.0 + min(12,(session.elapsed/15).toInt())*10 else session.level.bossSpeed
        val rhythm=if (!session.endless && session.level.number <= 5) 1+.18*sin(session.elapsed*3) else 1.0
        val bossLimit=bossHeightPx/(2*arenaWidthPx.coerceAtLeast(1.0))
        boss += bossDirection * bossSpeed * pointPx * rhythm / arenaWidthPx.coerceAtLeast(1.0) * gameStep
        if (boss >= 1-bossLimit) { boss=1-bossLimit; bossDirection = -1.0 }
        if (boss <= bossLimit) { boss=bossLimit; bossDirection = 1.0 }
        updateHazards(step)
        spawnClock += gameStep
        val interval = if (session.endless) max(.38,1.25-min(12,(session.elapsed/15).toInt())*.065) else session.level.spawnInterval
        if (spawnClock >= interval) {
            spawnClock -= interval
            spawner.next(session.level).forEach {
                records.add(Record(it.x, recordOriginY(), .34+it.delay,
                    wobblePhase = records.count { r -> r.pending <= 0 } * 1.7, fakeout=it.fakeout))
            }
        }
        val fall = if (session.endless) 230.0 + min(12,(session.elapsed/15).toInt())*24 else session.level.recordSpeed
        val iterator = records.iterator()
        while (iterator.hasNext()) {
            val record = iterator.next()
            if (record.pending > 0) {
                record.pending -= gameStep
                record.telegraphAge += step
                if (record.pending <= 0) record.y = recordOriginY()
                continue
            }
            if (record.carried) continue
            val previousY=record.y
            val releaseSpeed = if (record.releaseGrace > 0) .62 else 1.0
            record.releaseGrace = max(0.0,record.releaseGrace-gameStep)
            record.y -= fall * pointPx / arenaHeightPx.coerceAtLeast(1.0) * gameStep * releaseSpeed
            record.wobblePhase += gameStep*5.2
            if (!reducedMotion) {
                record.x += sin(record.wobblePhase)*.008*gameStep
                record.spin -= 2*PI*gameStep/.64
            }
            windSpec?.let { if (windElapsed in it.warning..it.warning+it.duration)
                record.x = (record.x + WindSpec.step(it,record.y,gameStep)).coerceIn(.05,.95) }
            val paddleY=.72*catcherHeightPx/arenaHeightPx
            val vertical=(recordSizePx+catcherHeightPx)/(2*arenaHeightPx)
            val horizontal=(recordSizePx+catcherWidthPx)/(2*arenaWidthPx)
            val caught=abs(record.x-catcher)<=horizontal &&
                (abs(record.y-paddleY)<=vertical || (previousY-recordSizePx/(2*arenaHeightPx)>=paddleY+catcherHeightPx/(2*arenaHeightPx) && record.y-recordSizePx/(2*arenaHeightPx)<=paddleY+catcherHeightPx/(2*arenaHeightPx)))
            if (caught) {
                iterator.remove(); session.resolve(true)
                windSpec?.let { if (windElapsed in it.warning..it.warning+it.duration) windCatches++ }
                if (birdSpec != null) birdCatches++
                quakeSpec?.let { if (quakeElapsed in it.warning..it.warning+it.duration) quakeCatches++ }
            } else if (record.y < -recordSizePx/(2*arenaHeightPx)) { iterator.remove(); session.resolve(false) }
            if (session.phase != Phase.PLAYING) break
        }
    }
    fun recordOriginY(): Double = 1.0-(1.12*bossHeightPx+22.0*pointPx)/arenaHeightPx.coerceAtLeast(1.0)
    private fun updateHazards(dt: Double) {
        val n = session.level.number
        recovery.advance(dt)
        if (WindSpec.enabled(n)) {
            val active=windSpec
            if (active != null) {
                windElapsed += dt
                hazardCue = if (windElapsed < active.warning) "GUST INCOMING ${if(active.direction<0) "←" else "→"}"
                    else "WIND ${if(active.direction<0) "←" else "→"}"
                if (windElapsed >= active.warning+active.duration) {
                    windSpec=null; windElapsed=0.0; windCountdown=WindSpec.interval(n); hazardCue=""
                    recovery.finish(HazardKind.WIND,arenaWidthPx)
                }
            } else {
                windCountdown -= dt
                if (windCountdown<=0 && recovery.begin(HazardKind.WIND)) windSpec=windDirector.next(n)
            }
        }
        if (BirdSpec.enabled(n)) {
            val active=birdSpec
            if (active != null) {
                birdElapsed += dt
                birdAnimationTime += dt
                val progress=(birdElapsed/active.duration).coerceIn(0.0,1.0)
                birdX=active.x(birdElapsed); birdY=active.y(birdElapsed)
                hazardCue="BIRD!"
                if (!birdDidInteract && progress>=.42) {
                    birdDidInteract=true
                    val near=records.filter { hypot((it.x-birdX)*arenaWidthPx,(it.y-birdY)*arenaHeightPx)<=arenaWidthPx*.18 }
                        .minByOrNull { abs(it.y-birdY) }
                    if (near != null) {
                        if (active.carry && abs(near.x-birdX)*arenaWidthPx<70*pointPx) { near.carried=true; carried=near }
                        else if (!active.carry) near.x=(near.x-active.side*active.redirect).coerceIn(.05,.95)
                    }
                }
                carried?.let {
                    it.x=birdX; it.y=birdY-30*pointPx/arenaHeightPx
                    if (progress>=.55) { it.carried=false; it.releaseGrace=.65; carried=null }
                }
                if (progress>=1) {
                    carried?.let { it.carried=false; it.releaseGrace=.65 }; carried=null
                    birdSpec=null; birdElapsed=0.0; birdX=-.2; birdCountdown=BirdSpec.interval(n); hazardCue=""
                    recovery.finish(HazardKind.BIRD,arenaWidthPx)
                }
            } else {
                birdCountdown -= dt
                if (birdCountdown<=0 && recovery.begin(HazardKind.BIRD)) {
                    birdSpec=birdDirector.next(n); birdDidInteract=false
                    birdSide=birdSpec?.side ?: -1; birdAnimationTime=0.0
                }
            }
        }
        if (QuakeSpec.enabled(n)) {
            val active=quakeSpec
            if (active != null) {
                quakeElapsed += dt
                hazardCue=if (quakeElapsed<active.warning) "RUMBLE INCOMING" else "EARTHQUAKE!"
                val previous=quake
                quake=if(quakeElapsed<active.warning) 0.0 else active.offset(quakeElapsed-active.warning)
                catcher=(catcher+(quake-previous)*.35).coerceIn(.07,.93)
                if (quakeElapsed>=active.warning+active.duration) {
                    quakeSpec=null; quakeElapsed=0.0; quake=0.0; quakeCountdown=QuakeSpec.interval(n); hazardCue=""
                    recovery.finish(HazardKind.QUAKE,arenaWidthPx)
                }
            } else {
                quakeCountdown -= dt
                if (quakeCountdown<=0 && recovery.begin(HazardKind.QUAKE)) quakeSpec=QuakeSpec.forLevel(n)
            }
        }
    }
}
