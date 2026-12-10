import XCTest
@testable import RushRiskCore

final class GameSessionTests: XCTestCase {
    @MainActor
    func testCampaignOnlyQueuesOnceItEndsAndAcknowledgesFinalTotal() async throws {
        let suite = "CampaignSubmission.\(UUID())"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let sync = GameCenterSync(defaults: defaults)
        var campaign = CampaignScore()
        let clear = RunScore(score: 280, level: 1, highestCombo: 10, date: .now)
        XCTAssertTrue(campaign.record(clear, phase: .levelComplete))
        XCTAssertFalse(campaign.finished)
        await sync.flush(playerID: { "player" }) { _ in XCTFail("Intermediate clear should not submit") }
        XCTAssertTrue(campaign.record(.init(score: 60, level: 2, highestCombo: 6, date: .now), phase: .gameOver))
        XCTAssertTrue(campaign.finished)
        let item = GameCenterSubmission(key: "player|rushrisk.score.stage.v1|\(campaign.id)", player: "player",
                                        destination: "rushrisk.score.stage.v1", score: campaign.total, date: .now)
        sync.enqueue(item)
        await sync.flush(playerID: { "player" }) { XCTAssertEqual($0.score, 340) }
        XCTAssertEqual(sync.scoredSubmissionRevision, 1)
        sync.enqueue(item)
        await sync.flush(playerID: { "player" }) { _ in XCTFail("Acknowledged campaign resubmitted") }
    }
    func testVerifiedWeeklyRolloverRetiresOnlyExpiredScoresForTheSignedInPlayer() throws {
        var outbox = GameCenterOutbox()
        let start = Date(timeIntervalSince1970: 363_600 + 604_800)
        let weekly = "rushrisk.score.endless-weekly.v1"
        for (key, player, board, date) in [
            ("expired", "A", weekly, start.addingTimeInterval(-1)),
            ("current", "A", weekly, start),
            ("other", "B", weekly, start.addingTimeInterval(-1)),
            ("classic", "A", "rushrisk.score.endless.v1", start.addingTimeInterval(-1))
        ] {
            XCTAssertTrue(outbox.enqueue(.init(key: key, player: player, destination: board, score: 100, date: date)))
        }
        XCTAssertEqual(outbox.retireWeeklyScores(player: "A", confirmedStart: start), ["expired"])
        XCTAssertEqual(Set(outbox.pending.map(\.key)), ["current", "other", "classic"])
        print("Weekly retention fixture: \(try JSONEncoder().encode(outbox).count) bytes")
    }
    func testBestScoreOutboxCompactsTenThousandRunsAndPreservesAccountsAndWeeks() throws {
        var outbox = GameCenterOutbox()
        let date = Date(timeIntervalSince1970: 363_600)
        let classic = "rushrisk.score.endless.v1"
        let weekly = "rushrisk.score.endless-weekly.v1"
        func result(_ player: String, _ board: String, _ value: Int, _ earned: Date = Date(timeIntervalSince1970: 363_600)) -> GameCenterSubmission {
            .init(key: "\(player)|\(board)|\(value)|\(earned.timeIntervalSince1970)", player: player,
                  destination: board, score: value, date: earned)
        }
        for value in 1...10_000 {
            XCTAssertTrue(outbox.enqueue(result("A", classic, value)))
            XCTAssertTrue(outbox.enqueue(result("A", weekly, value)))
        }
        XCTAssertTrue(outbox.enqueue(result("B", classic, 100)))
        XCTAssertTrue(outbox.enqueue(result("A", weekly, 50, date.addingTimeInterval(604_800))))
        XCTAssertEqual(outbox.pending.count, 4)
        // A weaker in-flight response must not remove the replacement.
        outbox.acknowledge(result("A", classic, 9_999))
        XCTAssertEqual(outbox.next(player: "A", excluding: [])?.score, 10_000)
        outbox.acknowledge(result("A", classic, 10_000))
        let data = try JSONEncoder().encode(outbox)
        print("Compacted Game Center outbox: \(data.count) bytes, \(outbox.pending.count) pending")
        XCTAssertLessThan(data.count, 2_048)
        outbox = try JSONDecoder().decode(GameCenterOutbox.self, from: data)
        XCTAssertFalse(outbox.enqueue(result("A", classic, 10_000)))
        XCTAssertTrue(outbox.enqueue(result("A", classic, 10_001)))
    }
    @MainActor
    func testWorldAndPersonalRankingAndAccountChangeDuringRead() async throws {
        var player: String? = "A"
        let page = GameCenterRankings(personal: .init(name: "A", rank: 99, score: 30),
                                      worldwide: [.init(name: "B", rank: 1, score: 100)], totalPlayers: 99)
        let result = try await loadGameCenterRankings(start: 1, count: 25, playerID: { player }) { range in
            XCTAssertEqual(range, NSRange(location: 1, length: 25))
            return page
        }
        XCTAssertEqual(result, page)
        do {
            _ = try await loadGameCenterRankings(start: 1, count: 25, playerID: { player }) { _ in
                player = "B"
                return page
            }
            XCTFail("Returned another player's ranking")
        } catch { XCTAssertEqual(error as? GameCenterReadError, .accountChanged) }
        player = nil
        do {
            _ = try await loadGameCenterRankings(start: 1, count: 25, playerID: { player }) { _ in
                XCTFail("Unauthenticated request reached the service")
                return page
            }
            XCTFail("Accepted unauthenticated request")
        } catch { XCTAssertEqual(error as? GameCenterReadError, .authenticationRequired) }
    }
    func testCompleteCampaignUnlocksEndlessAndPersistsEndlessGameOver() throws {
        let suite = "CompleteArcade.\(UUID())"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let progress = ProgressStore(defaults: defaults)
        var campaign = CampaignScore()
        var total = 0
        for level in LevelDefinition.all {
            XCTAssertTrue(progress.isUnlocked(level.id))
            let session = GameSession(mode: .level(level.id))
            session.start()
            if level.objective == .catches {
                for _ in 0..<level.target { XCTAssertTrue(session.resolve(recordID: UUID(), outcome: .caught)) }
            } else {
                for _ in 0..<(level.target * 60) { session.advance(by: 1.0 / 60.0) }
            }
            XCTAssertEqual(session.phase, .levelComplete)
            total += session.score
            XCTAssertTrue(campaign.record(.init(id: session.runID, score: session.score, level: level.id,
                                               highestCombo: session.highestCombo, date: .now), phase: session.phase))
            progress.complete(level: level.id)
        }
        XCTAssertTrue(campaign.finished)
        XCTAssertEqual(campaign.total, total)
        XCTAssertTrue(ProgressStore(defaults: defaults).endlessUnlocked)
        let endless = GameSession(mode: .endless)
        endless.start()
        for _ in 0..<8 { XCTAssertTrue(endless.resolve(recordID: UUID(), outcome: .caught)) }
        XCTAssertTrue(endless.pause())
        XCTAssertFalse(endless.resolve(recordID: UUID(), outcome: .missed))
        XCTAssertTrue(endless.resume())
        for _ in 0..<3 { XCTAssertTrue(endless.resolve(recordID: UUID(), outcome: .missed)) }
        XCTAssertEqual(endless.phase, .gameOver)
        XCTAssertEqual(endless.score, 90)
        let result = RunScore(id: endless.runID, score: endless.score, level: 20, highestCombo: endless.highestCombo, date: .now)
        XCTAssertTrue(HighScoreStore(defaults: defaults).record(result))
        XCTAssertFalse(HighScoreStore(defaults: defaults).record(result))
        XCTAssertEqual(HighScoreStore(defaults: defaults).scores, [result])
    }
    @MainActor
    func testSyncWaitsForAuthenticationRetainsOfflineScoresAndDeduplicatesAfterReconnect() async throws {
        enum MockFailure: Error { case offline }
        let suite = "MockGameCenter.\(UUID())"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        var player: String?
        var online = false
        var attempts: [String] = []
        let score = GameCenterSubmission(key: "A|endless|run", player: "A", destination: "endless", score: 200, date: .now)
        let service: (GameCenterSubmission) async throws -> Void = {
            attempts.append($0.key)
            if !online { throw MockFailure.offline }
        }
        let sync = GameCenterSync(defaults: defaults)
        sync.enqueue(score)
        await sync.flush(playerID: { player }, submit: service)
        player = "B"
        await sync.flush(playerID: { player }, submit: service)
        XCTAssertTrue(attempts.isEmpty)
        player = "A"
        await sync.flush(playerID: { player }, submit: service)
        XCTAssertNotNil(sync.failures[score.key])
        await sync.flush(playerID: { player }, submit: service)
        XCTAssertEqual(attempts, [score.key], "A repeated trigger should respect retry backoff")
        let restored = GameCenterSync(defaults: defaults)
        online = true
        await restored.flush(playerID: { player }, submit: service)
        restored.enqueue(score)
        await restored.flush(playerID: { player }, submit: service)
        XCTAssertEqual(attempts, [score.key, score.key])
        XCTAssertTrue(restored.failures.isEmpty)
    }

    @MainActor
    func testSyncStopsAfterAccountChangesDuringSubmission() async throws {
        let suite = "MockGameCenterSwitch.\(UUID())"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }
        let sync = GameCenterSync(defaults: defaults)
        for key in ["first", "second"] {
            sync.enqueue(.init(key: key, player: "A", destination: "endless", score: 100, date: .now))
        }
        var player = "A"
        var sent: [String] = []
        await sync.flush(playerID: { player }) {
            sent.append($0.key)
            player = "B"
        }
        XCTAssertEqual(sent, ["first"])
        player = "A"
        await sync.flush(playerID: { player }) { sent.append($0.key) }
        XCTAssertEqual(sent, ["first", "second"])
    }
    func testGameCenterOutboxPersistsRetryAndIsolatesAccounts() throws {
        let submission = GameCenterSubmission(key: "A|weekly|run", player: "A", destination: "weekly", score: 200, date: .now)
        var outbox = GameCenterOutbox()
        XCTAssertTrue(outbox.enqueue(submission))
        XCTAssertFalse(outbox.enqueue(submission))
        XCTAssertNil(outbox.next(player: "B", excluding: []))
        XCTAssertNil(outbox.next(player: "A", excluding: [submission.key]))
        outbox = try JSONDecoder().decode(GameCenterOutbox.self, from: JSONEncoder().encode(outbox))
        XCTAssertEqual(outbox.next(player: "A", excluding: [])?.key, submission.key)
        outbox.acknowledge(submission)
        outbox = try JSONDecoder().decode(GameCenterOutbox.self, from: JSONEncoder().encode(outbox))
        XCTAssertFalse(outbox.enqueue(submission))
        XCTAssertNil(outbox.next(player: "A", excluding: []))
    }

    func testWeeklyScoresExpireAtRollover() {
        let start = Date(timeIntervalSince1970: 1_000)
        let week: TimeInterval = 604_800
        let end = start.addingTimeInterval(week)
        XCTAssertTrue(GameCenterOutbox.acceptsWeeklyScore(earned: start, now: end.addingTimeInterval(-1), start: start, duration: week))
        XCTAssertFalse(GameCenterOutbox.acceptsWeeklyScore(earned: start, now: end, start: start, duration: week))
        XCTAssertFalse(GameCenterOutbox.acceptsWeeklyScore(earned: start, now: end, start: end, duration: week))
    }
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
