package com.otisexecutionsystems.rushorrisk

import kotlin.math.*

/** SplitMix64, matching HazardSystem.swift's seeded generator. */
class SeededRandom(seed: ULong) {
    private var state = if (seed == 0UL) 0x9E3779B97F4A7C15UL else seed
    fun next(): ULong {
        state += 0x9E3779B97F4A7C15UL
        var value = state
        value = (value xor (value shr 30)) * 0xBF58476D1CE4E5B9UL
        value = (value xor (value shr 27)) * 0x94D049BB133111EBUL
        return value xor (value shr 31)
    }
}

data class WindSpec(val direction: Int, val duration: Double, val strength: Double) {
    val warning = .9
    companion object {
        fun enabled(level: Int) = level >= 5
        fun interval(level: Int) = max(7.5,13.5-max(0,level-5)*.32)
        fun step(event: WindSpec, progressFromBottom: Double, dt: Double): Double {
            val fade = ((progressFromBottom-.12)/.28).coerceIn(0.0,1.0)
            return event.direction*event.strength*fade*dt.coerceIn(0.0,.1)
        }
    }
}
class WindDirector(seed: ULong) {
    private val random=SeededRandom(seed)
    fun next(level: Int): WindSpec? {
        if (!WindSpec.enabled(level)) return null
        val direction=if(random.next()%2UL==0UL) -1 else 1
        val jitter=(random.next()%1000UL).toDouble()/1000
        return WindSpec(direction,1.45+jitter*.45,min(.34,.13+(level-5)*.012))
    }
}

data class BirdSpec(val side: Int, val height: Double, val duration: Double,
                    val carry: Boolean, val redirect: Double) {
    fun x(elapsed: Double): Double {
        val p=(elapsed/duration).coerceIn(0.0,1.0)
        return if(side==-1) -.08+p*1.16 else 1.08-p*1.16
    }
    fun y(elapsed: Double): Double = min(.82,height+sin((elapsed/duration).coerceIn(0.0,1.0)*PI)*.045)
    companion object {
        fun enabled(level: Int) = level>=4
        fun interval(level: Int) = max(8.5,17-max(0,level-4)*.45)
    }
}
class BirdDirector(seed: ULong) {
    private val random=SeededRandom(seed)
    fun next(level: Int): BirdSpec? {
        if (!BirdSpec.enabled(level)) return null
        val side=if(random.next()%2UL==0UL) -1 else 1
        val height=.58+(random.next()%140UL).toDouble()/1000
        val chance=min(42,12+max(0,level-4)*2)
        val carry=(random.next()%100UL).toInt()<chance
        return BirdSpec(side,height,max(2.2,3.8-level*.055),carry,min(.12,.055+level*.0025))
    }
}

data class QuakeSpec(val duration: Double,val displacement: Double) {
    val warning=1.1
    fun offset(elapsed: Double,reducedMotion: Boolean=false): Double {
        if(reducedMotion || elapsed<0 || elapsed>duration) return 0.0
        return sin(PI*elapsed*9)*displacement*sin(PI*elapsed/duration)
    }
    companion object {
        fun enabled(level: Int)=level>=10
        fun interval(level: Int)=max(14.0,24.0-max(0,level-10)*.55)
        fun forLevel(level: Int): QuakeSpec? = if(!enabled(level)) null else
            QuakeSpec(min(1.45,.95+(level-10)*.035),min(.022,.012+(level-10)*.0008))
    }
}

enum class HazardKind { WIND, BIRD, QUAKE }
class HazardRecovery {
    var active: HazardKind?=null; private set
    var remaining=0.0; private set
    fun advance(dt: Double) { remaining=max(0.0,remaining-dt.coerceAtLeast(0.0)) }
    fun begin(kind: HazardKind): Boolean {
        if(active!=null || remaining>0) return false
        active=kind; return true
    }
    fun finish(kind: HazardKind,arenaWidth: Double) {
        if(active!=kind) return
        active=null; remaining=(arenaWidth/900).coerceIn(1.25,2.4)
    }
}
