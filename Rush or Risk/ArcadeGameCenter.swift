import GameKit
import Network
import UIKit
import OSLog

enum ArcadeAchievement: String {
    case firstRecord = "rushrisk.achievement.first-record.v1"
    case comboMaster = "rushrisk.achievement.combo-master.v1"
    case birdSurvivor = "rushrisk.achievement.bird-survivor.v1"
    case stormSurvivor = "rushrisk.achievement.storm-survivor.v1"
    case earthquakeSurvivor = "rushrisk.achievement.earthquake-survivor.v1"
    case halfwayThere = "rushrisk.achievement.halfway-there.v1"
    case arcadeLegend = "rushrisk.achievement.arcade-legend.v1"
}

@MainActor
final class ArcadeGameCenter: NSObject, @preconcurrency GKGameCenterControllerDelegate {
    static let shared = ArcadeGameCenter()
    static let stage = "rushrisk.score.stage.v1"
    static let endless = "rushrisk.score.endless.v1"
    static let weekly = "rushrisk.score.endless-weekly.v1"

    private var usesLocalConfiguration: Bool {
        #if DEBUG
        ProcessInfo.processInfo.arguments.contains("-gameCenterLocalConfiguration")
        #else
        false
        #endif
    }
    private lazy var submissions = GameCenterSync(key: submissionStorageKey)
    private var submissionStorageKey: String {
        #if DEBUG
        usesLocalConfiguration ? "rushRisk.gameCenter.localOutbox.v1" : "rushRisk.gameCenter.developmentOutbox.v1"
        #else
        "rushRisk.gameCenter.productionOutbox.v1"
        #endif
    }
    private var connectionMonitor: NWPathMonitor?
    private var authenticationHandlerInstalled = false
    private struct RankingRequest: Hashable {
        let player: String
        let board: String
        let start: Int
        let count: Int
    }
    private var rankingTasks: [RankingRequest: Task<GameCenterRankings, Error>] = [:]
    private var diagnosticPlayer: String?
    private var diagnosticRevision: Int?
    private var enabled: Bool {
        #if DEBUG
        let process = ProcessInfo.processInfo
        return process.arguments.contains("-gameCenterDevelopment") && !AudioPlaybackPolicy.isAutomation(arguments: process.arguments, environment: process.environment)
        #else
        let process = ProcessInfo.processInfo
        return !AudioPlaybackPolicy.isAutomation(arguments: process.arguments, environment: process.environment)
        #endif
    }
    var playerID: String? {
        enabled && GKLocalPlayer.local.isAuthenticated ? GKLocalPlayer.local.gamePlayerID : nil
    }

    private(set) var authenticationError: String?
    private(set) var requiresInteractiveSignIn = false

    func authenticate() {
        guard enabled else { return }
        if connectionMonitor == nil {
            let monitor = NWPathMonitor()
            monitor.pathUpdateHandler = { [weak self] path in
                guard path.status == .satisfied else { return }
                Task { @MainActor in self?.sync() }
            }
            connectionMonitor = monitor
            monitor.start(queue: DispatchQueue(label: "RushRisk.GameCenterConnection"))
        }
        if playerID != nil { sync(); return }
        guard !authenticationHandlerInstalled else { return }
        authenticationHandlerInstalled = true
        GKLocalPlayer.local.authenticateHandler = { [weak self] controller, error in
            Task { @MainActor in
                guard let self else { return }
                self.requiresInteractiveSignIn = controller != nil
                self.authenticationError = error?.localizedDescription
                if let controller {
                    let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
                    var presenter = scenes.first { $0.activationState == .foregroundActive }?.keyWindow?.rootViewController
                    while let next = presenter?.presentedViewController { presenter = next }
                    presenter?.present(controller, animated: true)
                }
                if self.playerID != nil { self.sync() }
            }
        }
    }

    func rankings(board: String, start: Int = 1, count: Int = 25) async throws -> GameCenterRankings {
        guard [Self.stage, Self.endless, Self.weekly].contains(board) else { throw GameCenterReadError.unavailable }
        guard let playerID else { throw GameCenterReadError.authenticationRequired }
        let request = RankingRequest(player: playerID, board: board, start: start, count: count)
        if let existing = rankingTasks[request] { return try await existing.value }
        let task = Task { try await self.fetchRankings(board: board, start: start, count: count) }
        rankingTasks[request] = task
        defer { rankingTasks.removeValue(forKey: request) }
        return try await task.value
    }

    private func fetchRankings(board: String, start: Int, count: Int) async throws -> GameCenterRankings {
        return try await loadGameCenterRankings(start: start, count: count, playerID: { self.playerID }) { range in
            guard let leaderboard = try await GKLeaderboard.loadLeaderboards(IDs: [self.developmentID(board)]).first else {
                throw GameCenterReadError.unavailable
            }
            let (personal, worldwide, total) = try await leaderboard.loadEntries(for: .global, timeScope: .allTime, range: range)
            func rank(_ entry: GKLeaderboard.Entry) -> GameCenterRank {
                .init(name: entry.player.displayName, rank: entry.rank, score: entry.score)
            }
            return .init(personal: personal.map(rank), worldwide: worldwide.map(rank), totalPlayers: total)
        }
    }

    private func developmentID(_ identifier: String) -> String {
        #if DEBUG
        (usesLocalConfiguration ? identifier.replacingOccurrences(of: "-", with: ".") : identifier) + ".dev"
        #else
        identifier
        #endif
    }

    func show(_ state: GKGameCenterViewControllerState) -> Bool {
        guard playerID != nil else { authenticate(); return false }
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        var presenter = scenes.first { $0.activationState == .foregroundActive }?.keyWindow?.rootViewController
        while let next = presenter?.presentedViewController { presenter = next }
        guard let presenter, !presenter.isBeingDismissed else { return false }
        let controller = GKGameCenterViewController(state: state)
        controller.gameCenterDelegate = self
        presenter.present(controller, animated: true)
        return true
    }

    func gameCenterViewControllerDidFinish(_ gameCenterViewController: GKGameCenterViewController) {
        gameCenterViewController.dismiss(animated: true)
    }

    func record(_ run: RunScore, mode: GameMode, player: String?) {
        guard enabled, mode == .endless, let player, run.score > 0 else { return }
        for board in [Self.endless, Self.weekly] {
            enqueue(.init(key: "\(player)|\(board)|\(run.id)", player: player,
                          destination: board, score: run.score, date: run.date))
        }
        sync()
    }

    func recordCampaign(_ campaign: CampaignScore, player: String?) {
        guard enabled, campaign.finished, campaign.total > 0, let player else { return }
        enqueue(.init(key: "\(player)|\(Self.stage)|\(campaign.id)", player: player,
                      destination: Self.stage, score: campaign.total, date: .now))
        sync()
    }

    func earn(_ achievement: ArcadeAchievement, player: String?) {
        guard enabled, let player else { return }
        let key = "\(player)|\(achievement.rawValue)"
        enqueue(.init(key: key, player: player, destination: achievement.rawValue, score: nil, date: .now))
        sync()
    }

    private func enqueue(_ item: GameCenterSubmission) {
        submissions.enqueue(item)
    }

    func sync() {
        guard enabled else { return }
        Task {
            await submissions.flush(playerID: { self.playerID }, submit: { try await self.submit($0) })
            guard ProcessInfo.processInfo.arguments.contains("-gameCenterCheckRankings"),
                  let player = playerID,
                  diagnosticPlayer != player || diagnosticRevision != submissions.scoredSubmissionRevision else { return }
            diagnosticPlayer = player
            diagnosticRevision = submissions.scoredSubmissionRevision
            let log = Logger(subsystem: "com.APLDEVO.Rush-or-Risk", category: "GameCenterDevelopment")
            for board in [Self.stage, Self.endless, Self.weekly] {
                do {
                    let page = try await rankings(board: board)
                    log.info("\(board, privacy: .public): worldwide count \(page.worldwide.count), personal rank \(page.personal?.rank ?? 0)")
                } catch {
                    log.error("\(board, privacy: .public): \(error.localizedDescription, privacy: .private)")
                }
            }
        }
    }

    private func submit(_ item: GameCenterSubmission) async throws {
        guard playerID == item.player else { throw SubmissionError.playerChanged }
        if let score = item.score {
            if item.destination == Self.weekly {
                guard let board = try await GKLeaderboard.loadLeaderboards(IDs: [developmentID(Self.weekly)]).first,
                      let start = board.startDate else { throw SubmissionError.unavailable }
                guard playerID == item.player else { throw SubmissionError.playerChanged }
                let week: TimeInterval = 604_800
                let anchor: TimeInterval = 363_600
                guard board.duration == week,
                      (start.timeIntervalSince1970 - anchor).truncatingRemainder(dividingBy: week) == 0 else {
                    throw SubmissionError.unexpectedWeeklySchedule
                }
                submissions.retireWeeklyScores(player: item.player, confirmedStart: start)
                if item.date < start { throw GameCenterDisposition.retired }
                guard GameCenterOutbox.acceptsWeeklyScore(earned: item.date, now: .now,
                                                          start: start, duration: board.duration) else {
                    throw SubmissionError.unavailable
                }
                try await board.submitScore(score, context: 0, player: GKLocalPlayer.local)
            } else {
                try await GKLeaderboard.submitScore(score, context: 0, player: GKLocalPlayer.local,
                                                    leaderboardIDs: [developmentID(item.destination)])
            }
        } else {
            let achievement = GKAchievement(identifier: developmentID(item.destination))
            achievement.percentComplete = 100
            try await GKAchievement.report([achievement])
        }
    }

    private enum SubmissionError: Error { case unavailable, playerChanged, unexpectedWeeklySchedule }
}
