import Foundation

enum GameCenterDisposition: Error { case retired }

struct GameCenterSubmission: Codable {
    let key: String
    let player: String
    let destination: String
    let score: Int?
    let date: Date

    var bestScoreSlot: String? {
        guard score != nil else { return nil }
        switch destination {
        case "rushrisk.score.stage.v1", "rushrisk.score.endless.v1":
            return "\(player)|\(destination)"
        case "rushrisk.score.endless-weekly.v1":
            // 1970-01-05 05:00 UTC, the first Monday on the approved schedule.
            let week = Int(floor((date.timeIntervalSince1970 - 363_600) / 604_800))
            return "\(player)|\(destination)|\(week)"
        default:
            return nil
        }
    }
}

struct GameCenterOutbox: Codable {
    private(set) var pending: [GameCenterSubmission] = []
    private var completed: Set<String> = []
    private var acknowledgedBest: [String: Int]?

    mutating func enqueue(_ item: GameCenterSubmission) -> Bool {
        guard !completed.contains(item.key), !pending.contains(where: { $0.key == item.key }) else { return false }
        if let slot = item.bestScoreSlot, let score = item.score {
            guard (acknowledgedBest?[slot] ?? Int.min) < score,
                  !pending.contains(where: { $0.bestScoreSlot == slot && ($0.score ?? Int.min) >= score }) else { return false }
            pending.removeAll { $0.bestScoreSlot == slot }
        }
        pending.append(item)
        return true
    }

    func next(player: String, excluding attempted: Set<String>) -> GameCenterSubmission? {
        pending.first { $0.player == player && !attempted.contains($0.key) }
    }

    mutating func acknowledge(_ item: GameCenterSubmission) {
        pending.removeAll { $0.key == item.key }
        if let slot = item.bestScoreSlot, let score = item.score {
            var best = acknowledgedBest ?? [:]
            best[slot] = max(best[slot] ?? Int.min, score)
            acknowledgedBest = best
        } else {
            completed.insert(item.key)
        }
    }

    static func acceptsWeeklyScore(earned: Date, now: Date, start: Date, duration: TimeInterval) -> Bool {
        let end = start.addingTimeInterval(duration)
        return start <= earned && earned <= now && now < end
    }

    mutating func retireWeeklyScores(player: String, confirmedStart: Date) -> Set<String> {
        let board = "rushrisk.score.endless-weekly.v1"
        let prefix = "\(player)|\(board)|"
        let currentWeek = Int(floor((confirmedStart.timeIntervalSince1970 - 363_600) / 604_800))
        let expired = pending.filter { $0.player == player && $0.destination == board && $0.date < confirmedStart }
        let keys = Set(expired.map(\.key))
        pending.removeAll { keys.contains($0.key) }
        acknowledgedBest = acknowledgedBest?.filter { key, _ in
            guard key.hasPrefix(prefix), let week = Int(key.dropFirst(prefix.count)) else { return true }
            return week >= currentWeek
        }
        return keys
    }
}

@MainActor
final class GameCenterSync {
    private let defaults: UserDefaults
    private let key: String
    private var outbox: GameCenterOutbox
    private var flushing = false
    private var rerun = false
    private var retryNotBefore: [String: Date] = [:]
    private var failureCounts: [String: Int] = [:]
    private(set) var failures: [String: String] = [:]
    private(set) var scoredSubmissionRevision = 0

    init(defaults: UserDefaults = .standard, key: String = "rushRisk.gameCenter.outbox.v1") {
        self.defaults = defaults
        self.key = key
        outbox = defaults.data(forKey: key)
            .flatMap { try? JSONDecoder().decode(GameCenterOutbox.self, from: $0) } ?? GameCenterOutbox()
    }

    func enqueue(_ item: GameCenterSubmission) {
        if outbox.enqueue(item) { save() }
    }

    func retireWeeklyScores(player: String, confirmedStart: Date) {
        for key in outbox.retireWeeklyScores(player: player, confirmedStart: confirmedStart) {
            failures.removeValue(forKey: key)
            retryNotBefore.removeValue(forKey: key)
            failureCounts.removeValue(forKey: key)
        }
        save()
    }

    private func save() {
        if let data = try? JSONEncoder().encode(outbox) { defaults.set(data, forKey: key) }
    }

    func flush(playerID: () -> String?, now: () -> Date = { .now },
               submit: (GameCenterSubmission) async throws -> Void) async {
        if flushing { rerun = true; return }
        flushing = true
        defer { flushing = false }
        repeat {
            rerun = false
            guard let player = playerID() else { return }
            var attempted = Set(retryNotBefore.compactMap { $0.value > now() ? $0.key : nil })
            while playerID() == player, let item = outbox.next(player: player, excluding: attempted) {
                attempted.insert(item.key)
                do {
                    try await submit(item)
                    failures.removeValue(forKey: item.key)
                    retryNotBefore.removeValue(forKey: item.key)
                    failureCounts.removeValue(forKey: item.key)
                    outbox.acknowledge(item)
                    save()
                    if item.score != nil { scoredSubmissionRevision += 1 }
                } catch GameCenterDisposition.retired {
                    continue
                } catch {
                    failures[item.key] = error.localizedDescription
                    let count = min(7, (failureCounts[item.key] ?? 0) + 1)
                    failureCounts[item.key] = count
                    retryNotBefore[item.key] = now().addingTimeInterval(Double(1 << count))
                }
            }
        } while rerun
    }
}

struct GameCenterRank: Equatable {
    let name: String
    let rank: Int
    let score: Int
}

struct GameCenterRankings: Equatable {
    let personal: GameCenterRank?
    let worldwide: [GameCenterRank]
    let totalPlayers: Int
}

enum GameCenterReadError: Error, Equatable {
    case authenticationRequired, accountChanged, invalidRange, unavailable
}

@MainActor
func loadGameCenterRankings(
    start: Int, count: Int, playerID: () -> String?,
    load: (NSRange) async throws -> GameCenterRankings
) async throws -> GameCenterRankings {
    guard start > 0, (1...100).contains(count), start <= Int.max - count else {
        throw GameCenterReadError.invalidRange
    }
    guard let player = playerID() else { throw GameCenterReadError.authenticationRequired }
    let rankings = try await load(NSRange(location: start, length: count))
    guard playerID() == player else { throw GameCenterReadError.accountChanged }
    return rankings
}

struct RunScore: Codable, Equatable, Identifiable {
    var id = UUID()
    let score: Int
    let level: Int
    let highestCombo: Int
    let date: Date
}

final class ProgressStore {
    private let defaults: UserDefaults
    private let key = "rushRisk.progress.highestUnlocked"
    init(defaults: UserDefaults = .standard) { self.defaults = defaults }
    var highestUnlockedLevel: Int { max(1, min(20, defaults.integer(forKey: key))) }
    var endlessUnlocked: Bool { highestUnlockedLevel >= 20 && defaults.bool(forKey: "rushRisk.progress.completed20") }
    func complete(level: Int) {
        defaults.set(max(highestUnlockedLevel, min(20, level + 1)), forKey: key)
        if level >= 20 { defaults.set(true, forKey: "rushRisk.progress.completed20") }
    }
    func isUnlocked(_ level: Int) -> Bool { level <= highestUnlockedLevel }
}

final class HighScoreStore {
    private let defaults: UserDefaults
    private let key = "rushRisk.scores"
    init(defaults: UserDefaults = .standard) { self.defaults = defaults }
    var scores: [RunScore] {
        guard let data = defaults.data(forKey: key), let values = try? JSONDecoder().decode([RunScore].self, from: data) else { return [] }
        return values.sorted { $0.score > $1.score }
    }
    var personalBest: Int { scores.first?.score ?? 0 }
    @discardableResult func record(_ score: RunScore) -> Bool {
        guard !scores.contains(where: { $0.id == score.id }) else { return false }
        let isNewBest = score.score > personalBest
        let updated = Array((scores + [score]).sorted { $0.score > $1.score }.prefix(10))
        defaults.set(try? JSONEncoder().encode(updated), forKey: key)
        return isNewBest
    }
}

struct GameSettings: Codable, Equatable {
    var audioEnabled: Bool
    var musicVolume: Double
    var effectsVolume: Double
    var hapticsEnabled: Bool
    var reducedMotion: Bool

    init(audioEnabled: Bool = false, musicVolume: Double = 0.15, effectsVolume: Double = 0.2,
         hapticsEnabled: Bool = true, reducedMotion: Bool = false) {
        self.audioEnabled = audioEnabled
        self.musicVolume = min(0.25, max(0, musicVolume))
        self.effectsVolume = min(0.3, max(0, effectsVolume))
        self.hapticsEnabled = hapticsEnabled
        self.reducedMotion = reducedMotion
    }

    private enum CodingKeys: String, CodingKey { case audioEnabled, musicVolume, effectsVolume, hapticsEnabled, reducedMotion }

    init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        self.init(
            audioEnabled: try values.decodeIfPresent(Bool.self, forKey: .audioEnabled) ?? false,
            musicVolume: try values.decodeIfPresent(Double.self, forKey: .musicVolume) ?? 0.15,
            effectsVolume: try values.decodeIfPresent(Double.self, forKey: .effectsVolume) ?? 0.2,
            hapticsEnabled: try values.decodeIfPresent(Bool.self, forKey: .hapticsEnabled) ?? true,
            reducedMotion: try values.decodeIfPresent(Bool.self, forKey: .reducedMotion) ?? false
        )
    }
}

enum AudioPlaybackPolicy {
    static func isAutomation(arguments: [String], environment: [String: String]) -> Bool {
        arguments.contains("-deterministicSmoke") || arguments.contains("-uiTesting") ||
        arguments.contains("-silentAudio") || environment["XCTestConfigurationFilePath"] != nil
    }
}

final class SettingsStore {
    private let defaults: UserDefaults
    private let key = "rushRisk.settings"
    init(defaults: UserDefaults = .standard) { self.defaults = defaults }
    var value: GameSettings {
        get { defaults.data(forKey: key).flatMap { try? JSONDecoder().decode(GameSettings.self, from: $0) } ?? GameSettings() }
        set { defaults.set(try? JSONEncoder().encode(newValue), forKey: key) }
    }
}
