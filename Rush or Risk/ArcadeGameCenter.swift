import GameKit
import UIKit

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

    private struct Submission: Codable {
        let key: String
        let player: String
        let destination: String
        let score: Int?
        let date: Date
    }

    private struct Outbox: Codable {
        var pending: [Submission] = []
        var completed: Set<String> = []
    }

    private let storageKey = "rushRisk.gameCenter.outbox.v1"
    private lazy var outbox = UserDefaults.standard.data(forKey: storageKey)
        .flatMap { try? JSONDecoder().decode(Outbox.self, from: $0) } ?? Outbox()
    private var flushing = false
    private var requestedScreen: GKGameCenterViewControllerState?
    private var authenticating = false
    private var authenticationController: UIViewController?
    private var enabled: Bool {
        let process = ProcessInfo.processInfo
        return !AudioPlaybackPolicy.isAutomation(arguments: process.arguments, environment: process.environment)
    }
    var playerID: String? {
        enabled && GKLocalPlayer.local.isAuthenticated ? GKLocalPlayer.local.gamePlayerID : nil
    }

    func open(_ screen: GKGameCenterViewControllerState) {
        guard enabled else { return }
        requestedScreen = screen
        if playerID != nil { presentRequestedScreen(); sync(); return }
        if let authenticationController, let presenter {
            self.authenticationController = nil
            presenter.present(authenticationController, animated: true)
            return
        }
        authenticate()
    }

    func authenticate() {
        guard enabled else { return }
        if playerID != nil { sync(); return }
        guard !authenticating else { return }
        authenticating = true
        GKLocalPlayer.local.authenticateHandler = { [weak self] controller, _ in
            Task { @MainActor in
                guard let self else { return }
                if let controller {
                    if self.requestedScreen != nil, let presenter = self.presenter {
                        presenter.present(controller, animated: true)
                    } else {
                        self.authenticationController = controller
                    }
                    return
                }
                self.authenticating = false
                self.authenticationController = nil
                if self.playerID != nil { self.presentRequestedScreen(); self.sync() }
                else {
                    guard self.requestedScreen != nil else { return }
                    self.requestedScreen = nil
                    let alert = UIAlertController(title: "Game Center unavailable", message: "Your local scores and progress are still available.", preferredStyle: .alert)
                    alert.addAction(UIAlertAction(title: "OK", style: .default))
                    self.presenter?.present(alert, animated: true)
                }
            }
        }
    }

    private var presenter: UIViewController? {
        let window = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
            .filter { $0.activationState == .foregroundActive }.compactMap(\.keyWindow).first
        var current = window?.rootViewController
        while let next = current?.presentedViewController, !next.isBeingDismissed { current = next }
        return current
    }

    private func presentRequestedScreen() {
        guard let screen = requestedScreen, let presenter else { return }
        requestedScreen = nil
        let controller = GKGameCenterViewController(state: screen)
        controller.gameCenterDelegate = self
        presenter.present(controller, animated: true)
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

    private func enqueue(_ item: Submission) {
        guard !outbox.completed.contains(item.key),
              !outbox.pending.contains(where: { $0.key == item.key }) else { return }
        outbox.pending.append(item)
        save()
    }

    private func save() {
        if let data = try? JSONEncoder().encode(outbox) { UserDefaults.standard.set(data, forKey: storageKey) }
    }

    func sync() {
        guard let player = playerID, !flushing else { return }
        flushing = true
        Task {
            defer { flushing = false }
            var attempted: Set<String> = []
            while playerID == player,
                  let item = outbox.pending.first(where: { $0.player == player && !attempted.contains($0.key) }) {
                attempted.insert(item.key)
                do {
                    try await submit(item)
                    outbox.pending.removeAll { $0.key == item.key }
                    outbox.completed.insert(item.key)
                    save()
                } catch {
                    // Keep failed work for the next login, foreground, or qualifying event.
                }
            }
        }
    }

    private func submit(_ item: Submission) async throws {
        if let score = item.score {
            if item.destination == Self.weekly {
                guard let board = try await GKLeaderboard.loadLeaderboards(IDs: [Self.weekly]).first,
                      let start = board.startDate else { throw SubmissionError.unavailable }
                guard playerID == item.player else { throw SubmissionError.playerChanged }
                if item.date < start { return }
                let end = start.addingTimeInterval(board.duration)
                guard item.date < end, Date.now < end else { return }
                try await board.submitScore(score, context: 0, player: GKLocalPlayer.local)
            } else {
                try await GKLeaderboard.submitScore(score, context: 0, player: GKLocalPlayer.local,
                                                    leaderboardIDs: [item.destination])
            }
        } else {
            let achievement = GKAchievement(identifier: item.destination)
            achievement.percentComplete = 100
            try await GKAchievement.report([achievement])
        }
    }

    private enum SubmissionError: Error { case unavailable, playerChanged }
}
