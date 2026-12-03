import XCTest
@testable import RushRiskCore

final class GameSessionTests: XCTestCase {
    func testCampaignRejectsSkippedAndRepeatedStagesAndEndsOnGameOver() {
        var campaign = CampaignScore()
        let first = RunScore(score: 280, level: 1, highestCombo: 10, date: .now)
        let second = RunScore(score: 40, level: 2, highestCombo: 4, date: .now)
        XCTAssertFalse(campaign.record(second, phase: .levelComplete))
        XCTAssertFalse(campaign.record(first, phase: .paused))
        XCTAssertTrue(campaign.record(first, phase: .levelComplete))
        XCTAssertFalse(campaign.record(first, phase: .levelComplete))
        XCTAssertTrue(campaign.record(second, phase: .gameOver))
        XCTAssertEqual(campaign.total, 320)
        XCTAssertTrue(campaign.finished)
        XCTAssertFalse(campaign.record(second, phase: .gameOver))
    }

    func testCampaignCompletesAfterTwentiethStageAndUsesEachStageTotalOnce() {
        var campaign = CampaignScore()
        for level in 1...20 {
            let result = RunScore(score: level * 100, level: level, highestCombo: 1, date: .now)
            XCTAssertTrue(campaign.record(result, phase: .levelComplete))
            XCTAssertFalse(campaign.record(result, phase: .levelComplete))
            XCTAssertEqual(campaign.finished, level == 20)
        }
        XCTAssertEqual(campaign.total, 21_000)
    }
    func testRunIdentitySurvivesPauseAndDeduplicatesPersistentScore() throws {
        let suite = "RushRiskRunIdentity.\(UUID())"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let session = GameSession(mode: .endless)
        session.start()
        let firstRun = session.runID
        XCTAssertTrue(session.pause())
        XCTAssertTrue(session.resume())
        XCTAssertEqual(session.runID, firstRun)
        let score = RunScore(id: firstRun, score: 200, level: 20, highestCombo: 8, date: .now)
        XCTAssertTrue(HighScoreStore(defaults: defaults).record(score))
        XCTAssertFalse(HighScoreStore(defaults: defaults).record(score))
        XCTAssertEqual(HighScoreStore(defaults: defaults).scores, [score])
        session.restart()
        XCTAssertNotEqual(session.runID, firstRun)
    }
    func testLivesNeverDropBelowZeroAndGameEndsExactlyOnce() {
        let session = GameSession()
        session.start()

        for _ in 0..<20 {
            session.resolve(recordID: UUID(), outcome: .missed)
        }

        XCTAssertEqual(session.lives, 0)
        XCTAssertEqual(session.phase, .gameOver)
    }

    func testRecordOutcomeCanOnlyResolveOnce() {
        let session = GameSession()
        let recordID = UUID()
        session.start()

        XCTAssertTrue(session.resolve(recordID: recordID, outcome: .caught))
        XCTAssertFalse(session.resolve(recordID: recordID, outcome: .missed))
        XCTAssertEqual(session.score, 10)
        XCTAssertEqual(session.lives, 3)
    }

    func testPauseFreezesClockAndOutcomesUntilResume() {
        let session = GameSession()
        session.start()
        session.advance(by: 1.0 / 60.0)
        XCTAssertTrue(session.pause())
        let pausedTime = session.elapsedTime

        session.advance(by: 10)
        XCTAssertFalse(session.resolve(recordID: UUID(), outcome: .missed))
        XCTAssertEqual(session.elapsedTime, pausedTime)
        XCTAssertEqual(session.lives, 3)

        XCTAssertTrue(session.resume())
        XCTAssertTrue(session.resolve(recordID: UUID(), outcome: .missed))
        XCTAssertEqual(session.lives, 2)
    }

    func testRestartRestoresCleanPlayableState() {
        let session = GameSession()
        session.start()
        for _ in 0..<3 { session.resolve(recordID: UUID(), outcome: .missed) }
        XCTAssertEqual(session.phase, .gameOver)

        session.restart()

        XCTAssertEqual(session.phase, .playing)
        XCTAssertEqual(session.lives, 3)
        XCTAssertEqual(session.score, 0)
        XCTAssertEqual(session.streak, 0)
        XCTAssertEqual(session.elapsedTime, 0)
    }

    func testElapsedTimeIsEquivalentAt60And120FPS() {
        let sixty = GameSession()
        let oneTwenty = GameSession()
        sixty.start()
        oneTwenty.start()

        for _ in 0..<600 { sixty.advance(by: 1.0 / 60.0) }
        for _ in 0..<1_200 { oneTwenty.advance(by: 1.0 / 120.0) }

        XCTAssertEqual(sixty.elapsedTime, 10, accuracy: 0.000_001)
        XCTAssertEqual(oneTwenty.elapsedTime, 10, accuracy: 0.000_001)
        XCTAssertEqual(sixty.elapsedTime, oneTwenty.elapsedTime, accuracy: 0.000_001)
        XCTAssertEqual(GameDifficulty.value(at: sixty.elapsedTime), GameDifficulty.value(at: oneTwenty.elapsedTime))
    }

    func testDifficultyProgressesAndRemainsBounded() {
        let start = GameDifficulty.value(at: 0)
        let late = GameDifficulty.value(at: 10_000)

        XCTAssertLessThan(late.spawnInterval, start.spawnInterval)
        XCTAssertGreaterThan(late.recordSpeed, start.recordSpeed)
        XCTAssertGreaterThan(late.bossSpeed, start.bossSpeed)
        XCTAssertGreaterThanOrEqual(late.spawnInterval, 0.38)
        XCTAssertEqual(late.simultaneousRecords, 2)
    }

    func testTenConsecutiveGameplaySessionsRemainClean() {
        for _ in 0..<10 {
            let session = GameSession(mode: .endless)
            session.start()

            for frame in 0..<900 {
                session.advance(by: frame.isMultiple(of: 2) ? 1.0 / 60.0 : 1.0 / 120.0)
            }
            for _ in 0..<25 { session.resolve(recordID: UUID(), outcome: .caught) }
            for _ in 0..<4 { session.resolve(recordID: UUID(), outcome: .missed) }

            XCTAssertEqual(session.phase, .gameOver)
            XCTAssertEqual(session.lives, 0)
            XCTAssertGreaterThan(session.score, 25)

            session.restart()
        XCTAssertEqual(session.snapshot, GameSnapshot(phase: .playing, score: 0, lives: 3, streak: 0,
                                                      highestCombo: 0, elapsedTime: 0,
                                                      objectiveProgress: 0, objectiveTarget: 60))
        }
    }
}
