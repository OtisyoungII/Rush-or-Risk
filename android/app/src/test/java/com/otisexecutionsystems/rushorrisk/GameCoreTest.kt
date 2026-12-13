package com.otisexecutionsystems.rushorrisk

import org.junit.Assert.*
import org.junit.Test

class GameCoreTest {
    @Test fun replayFixturesMatchIPhoneScoring() {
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
    @Test fun allTwentyLevelDefinitionsMatchGoldenFixture() {
        assertEquals(20,Level.all.size)
        val lines=javaClass.getResourceAsStream("/ios-levels-v1.csv")!!.bufferedReader().readLines().drop(1)
        for (line in lines) {
            val f=line.split(','); val level=Level.get(f[0].toInt())
            assertEquals(line,f[1].toInt(),level.target)
            assertEquals(line,Objective.valueOf(f[2]),level.objective)
            assertEquals(line,f[3].toDouble(),level.spawnInterval,.00001)
            assertEquals(line,f[4].toDouble(),level.recordSpeed,.00001)
            assertEquals(line,f[5].toDouble(),level.bossSpeed,.00001)
            assertEquals(line,f[6].toInt(),level.maximumRecords)
            assertEquals(line,f[7].toInt(),level.completionBonus)
        }
    }
    @Test fun scoringPowerUpsAndCompletionMatchSwift() {
        val s=GameSession(Level.get(3)); s.start()
        repeat(8) { s.resolve(true) }
        assertEquals(90,s.score) // 7 x 10 + 1 x 20
        assertEquals(2,s.multiplier)
        repeat(2) { s.resolve(true) }
        assertTrue(s.shield)
        assertEquals(Phase.PLAYING,s.phase)
        assertEquals(130,s.score)
        val opening=GameSession(Level.get(1)); opening.start()
        repeat(10) { opening.resolve(true) }
        assertEquals(Phase.COMPLETE,opening.phase)
        assertEquals(280,opening.score)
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
    @Test fun recordsSpawnAtPatternXBelowUpperHorizonWithoutHoming() {
        val engine=GameEngine(GameSession(Level.get(1)))
        engine.arenaWidthPx=1500.0; engine.arenaHeightPx=600.0; engine.bossHeightPx=114.0
        repeat(8) { engine.tick(.1) }
        assertEquals(1,engine.records.size)
        val record=engine.records.first()
        assertEquals(.5,record.x,.002)
        assertEquals(1-(1.12*114+22)/600,engine.recordOriginY(),.0001)
        engine.pointPx=2.0
        assertEquals(1-(1.12*114+44)/600,engine.recordOriginY(),.0001)
        engine.pointPx=1.0
        assertTrue(record.y<engine.recordOriginY())
        engine.move(.9)
        val initialX=record.x
        repeat(5) { engine.tick(.1) }
        assertEquals("catcher position must not steer records",initialX,record.x,.01)
        assertTrue(record.y<engine.recordOriginY()-.1)
    }
    @Test fun alternatingPatternAndFallSpeedMatchIPhoneNormalizedCoordinates() {
        val engine=GameEngine(GameSession(Level.get(2)))
        engine.arenaWidthPx=1500.0; engine.arenaHeightPx=600.0; engine.bossHeightPx=114.0
        engine.recordSizePx=84.0; engine.catcherWidthPx=300.0; engine.catcherHeightPx=48.0
        repeat(6) { engine.tick(.1) }
        val first=engine.records.first()
        assertEquals(.22,first.x,.0001)
        assertEquals(1-(1.12*114+22)/600,first.y,.0001)
        val bossX=engine.boss
        engine.move(.9)
        engine.tick(.1)
        assertTrue("pattern position is independent of character",kotlin.math.abs(first.x-bossX)>.1)
        assertEquals(.22,first.x,.001)
        assertEquals(engine.recordOriginY()-229.0/600*.1,first.y,.0001)
        val scaled=GameEngine(GameSession(Level.get(2)))
        scaled.arenaWidthPx=1500.0; scaled.arenaHeightPx=600.0; scaled.bossHeightPx=114.0; scaled.pointPx=2.0
        repeat(6) { scaled.tick(.1) }
        val scaledRecord=scaled.records.first()
        assertEquals(1-(1.12*114+44)/600,scaledRecord.y,.0001)
        scaled.tick(.1)
        assertEquals(scaled.recordOriginY()-229.0*2/600*.1,scaledRecord.y,.0001)
    }
    @Test fun birdUsesIPhonePointDimensionsOnPhoneAndTablet() {
        for ((width,height,density) in listOf(Triple(1523.0,600.0,2.0),Triple(2400.0,1400.0,2.0))) {
            val scale=ArtworkMetrics.birdScale(width,height,density)
            val bodyWidth=ArtworkMetrics.birdBodyWidthPoints*scale
            val bodyHeight=ArtworkMetrics.birdBodyHeightPoints*scale
            assertEquals(104.0/70.0,bodyWidth/bodyHeight,.0001)
            assertTrue(bodyWidth>140.0)
            assertTrue(bodyWidth<width*.25)
        }
    }
    @Test fun dragMovesCatcherImmediatelyWhileTapUsesIPhoneTargetSpeed() {
        val engine=GameEngine(GameSession(Level.get(1)))
        engine.arenaWidthPx=1500.0; engine.catcherWidthPx=300.0
        repeat(3) { engine.tick(.1) }
        engine.dragTo(.7)
        assertEquals(.7,engine.catcher,.0001)
        engine.move(.2)
        engine.tick(.1)
        assertEquals(.44,engine.catcher,.0001)
    }
    @Test fun seededHazardsMatchSourceSafetyBounds() {
        assertFalse(WindSpec.enabled(4)); assertTrue(WindSpec.enabled(5))
        assertFalse(BirdSpec.enabled(3)); assertTrue(BirdSpec.enabled(4))
        assertFalse(QuakeSpec.enabled(9)); assertTrue(QuakeSpec.enabled(10))
        val w1=WindDirector(55UL).next(20)!!; val w2=WindDirector(55UL).next(20)!!
        assertEquals(w1,w2)
        assertEquals(0.0,WindSpec.step(w1,.12,.1),.0001)
        assertTrue(WindSpec.step(w1,.8,.1).let { kotlin.math.abs(it) } <= .0341)
        val b1=BirdDirector(42UL).next(10)!!; val b2=BirdDirector(42UL).next(10)!!
        assertEquals(b1,b2)
        assertTrue(b1.x(0.0)<0 || b1.x(0.0)>1)
        val q=QuakeSpec.forLevel(20)!!
        assertEquals(0.0,q.offset(q.duration/2,true),.0001)
        assertEquals(0.0,q.offset(q.duration+1),.0001)
        val recovery=HazardRecovery()
        assertTrue(recovery.begin(HazardKind.WIND))
        assertFalse(recovery.begin(HazardKind.BIRD))
        recovery.finish(HazardKind.WIND,1200.0)
        assertFalse(recovery.begin(HazardKind.BIRD))
        recovery.advance(2.0)
        assertTrue(recovery.begin(HazardKind.BIRD))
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
