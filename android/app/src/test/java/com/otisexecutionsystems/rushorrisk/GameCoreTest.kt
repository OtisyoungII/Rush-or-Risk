package com.otisexecutionsystems.rushorrisk

import org.junit.Assert.*
import org.junit.Test

class GameCoreTest {
    @Test fun sharedReplayFixturesMatchSwiftRules() {
        val lines = javaClass.getResourceAsStream("/ios-replay-v1.csv")!!.bufferedReader().readLines().drop(1)
        for (line in lines) {
            val f=line.split(','); val s=GameSession(Level.get(f[1].toInt()),f[0]=="endless"); s.start()
            for (action in f[2]) s.resolve(action=='C')
            assertEquals(line,f[3].toInt(),s.score)
            assertEquals(line,f[4].toInt(),s.lives)
            assertEquals(line,Phase.valueOf(f[5]),s.phase)
            assertEquals(line,f[6].toBoolean(),s.shield)
            assertEquals(line,f[7].toDouble(),s.slowRemaining,.001)
        }
    }
    @Test fun campaignMatchesSwiftFixture() {
        assertEquals(20,Level.all.size)
        assertEquals(listOf(10,14,18,20,24,35,28,32,45,32,34,42,34,36,45,38,40,50,44,60),Level.all.map { it.target })
        assertEquals(listOf(6,9,12,15,18,20),Level.all.filter { it.objective==Objective.SURVIVAL }.map { it.number })
        assertEquals(.54,Level.get(20).spawnInterval,.00001)
        assertEquals(3,Level.get(20).maximumRecords)
    }
    @Test fun scoringPowerUpsAndCompletionMatchSwift() {
        val s=GameSession(Level.get(1)); s.start()
        repeat(8) { s.resolve(true) }
        assertEquals(90,s.score) // 7 x 10 + 1 x 20
        assertEquals(2,s.multiplier)
        repeat(2) { s.resolve(true) }
        assertTrue(s.shield)
        assertEquals(Phase.COMPLETE,s.phase)
        assertEquals(280,s.score) // 130 catches + 150 perfect stage bonus
    }
    @Test fun shieldAbsorbsMissAndSlowMotionExpires() {
        val s=GameSession(Level.get(6)); s.start()
        repeat(10) { s.resolve(true) }
        s.resolve(false)
        assertEquals(3,s.lives); assertFalse(s.shield)
        repeat(5) { s.resolve(true) }
        assertEquals(5.0,s.slowRemaining,.001)
        repeat(50) { s.advance(.1) }
        assertEquals(0.0,s.slowRemaining,.001)
    }
    @Test fun endlessHasNoCompletionAndThreeMissesEndRun() {
        val s=GameSession(Level.get(20),true); s.start()
        repeat(100) { s.resolve(true) }
        assertEquals(Phase.PLAYING,s.phase)
        repeat(4) { s.resolve(false) } // first miss consumes the earned shield
        assertEquals(Phase.GAME_OVER,s.phase)
    }
    @Test fun wavesAreDeterministic() {
        val d=SpawnDirector(); val l=Level.get(7)
        assertEquals(listOf(Spawn(.28),Spawn(.72,.16)),d.next(l))
        assertEquals(listOf(Spawn(.35),Spawn(.65,.28)),d.next(l))
    }
    @Test fun playGamesPlanHasThreeBoardsAndSevenAchievements() {
        assertEquals(3,PlayGamesPlan.leaderboards.distinct().size)
        assertEquals(7,PlayGamesPlan.achievements.distinct().size)
        val sink=DeferredPlayGamesGateway(); val events=PlayGamesEvents(sink)
        val s=GameSession(Level.get(20),true); val e=GameEngine(s)
        s.resolve(true); events.onCatch(s,e); events.onFinished(s,20,1000)
        assertTrue(PlayGamesPlan.FIRST_RECORD in sink.achievements)
        assertEquals(2,sink.scores.size)
    }
}
