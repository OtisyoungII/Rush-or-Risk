package com.otisexecutionsystems.rushorrisk

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.media.MediaPlayer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on an approved Android device without changing the game's saved progress. */
@RunWith(AndroidJUnit4::class)
class PhysicalParityTest {
    @Test fun originalMusicFilesDecodeAndResumeOnDevice() {
        val assets=InstrumentationRegistry.getInstrumentation().targetContext.assets
        for (track in listOf("MenuLoop.wav","GameplayLoop.wav")) {
            assets.openFd("audio/$track").use { fd ->
                val player=MediaPlayer()
                try {
                    player.setDataSource(fd.fileDescriptor,fd.startOffset,fd.length)
                    player.setVolume(0f,0f)
                    player.prepare()
                    assertTrue(player.duration>0)
                    player.start(); assertTrue(player.isPlaying)
                    player.pause(); assertFalse(player.isPlaying)
                    player.start(); assertTrue(player.isPlaying)
                } finally { player.release() }
            }
        }
    }
    @Test fun allTwentyStageRulesCompleteOnDevice() {
        for (level in Level.all) {
            val session = GameSession(level)
            session.start()
            if (level.objective == Objective.CATCHES) repeat(level.target) { session.resolve(true) }
            else repeat(level.target * 10) { session.advance(.1) }
            assertEquals("stage ${level.number}", Phase.COMPLETE, session.phase)
            assertEquals("stage ${level.number}", level.target, session.progress)
            assertEquals("stage ${level.number}", 3, session.lives)
        }
    }

    @Test fun openingRecordDropsFromPatternAtHorizonAndCatches() {
        val session = GameSession(Level.get(1))
        val engine = GameEngine(session)
        engine.arenaHeightPx = 600.0
        engine.arenaWidthPx = 1500.0
        engine.bossHeightPx = 114.0
        engine.recordSizePx = 84.0
        engine.catcherWidthPx = 300.0
        engine.catcherHeightPx = 48.0
        repeat(8) { engine.tick(.1) }
        assertTrue(engine.records.isNotEmpty())
        val first = engine.records.first()
        assertEquals("pattern X is independent of character", .5, first.x, .002)
        assertTrue("record starts below upper horizon", first.y < .8)
        engine.move(.5)
        repeat(30) { engine.tick(.1) }
        assertTrue("catch mechanic scored", session.caught > 0)
    }

    @Test fun hazardsAndPauseStayStableOnDevice() {
        val session = GameSession(Level.get(20), true)
        val engine = GameEngine(session)
        val cues = mutableSetOf<String>()
        repeat(600) {
            engine.records.clear() // keep the run alive while qualifying timed hazards
            engine.tick(.1)
            if (engine.hazardCue.isNotBlank()) cues += engine.hazardCue
        }
        assertTrue(cues.any { it.contains("WIND") })
        assertTrue(cues.any { it.contains("BIRD") })
        assertTrue(cues.any { it.contains("EARTHQUAKE") })
        session.pause()
        val elapsed = session.elapsed
        engine.tick(.1)
        assertEquals(elapsed, session.elapsed, .0001)
        session.resume()
        engine.tick(.1)
        assertTrue(session.elapsed > elapsed)
    }
}
