package com.otisexecutionsystems.rushorrisk

/** Logical destinations. Google resource IDs are assigned only after owner-controlled Play setup. */
object PlayGamesPlan {
    const val CAMPAIGN = "campaign_total"
    const val ENDLESS = "endless_best"
    const val WEEKLY = "endless_weekly"
    val leaderboards = listOf(CAMPAIGN, ENDLESS, WEEKLY)
    const val FIRST_RECORD = "first_record"
    const val COMBO_MASTER = "combo_master"
    const val BIRD_SURVIVOR = "bird_survivor"
    const val STORM_SURVIVOR = "storm_survivor"
    const val EARTHQUAKE_SURVIVOR = "earthquake_survivor"
    const val HALFWAY_THERE = "halfway_there"
    const val ARCADE_LEGEND = "arcade_legend"
    val achievements = listOf(FIRST_RECORD,COMBO_MASTER,BIRD_SURVIVOR,STORM_SURVIVOR,
        EARTHQUAKE_SURVIVOR,HALFWAY_THERE,ARCADE_LEGEND)
    // Google native weekly rankings reset Sunday 07:00 UTC. Apple uses Monday 05:00 UTC.
    // Never merge weekly scores across these periods.
}

interface PlayGamesGateway {
    fun submitScore(board: String, score: Int)
    fun unlockAchievement(key: String)
}

/** Safe development sink. No network or production IDs exist in this branch. */
class DeferredPlayGamesGateway : PlayGamesGateway {
    val scores = mutableListOf<Pair<String,Int>>()
    val achievements = mutableSetOf<String>()
    override fun submitScore(board: String, score: Int) { require(board in PlayGamesPlan.leaderboards); scores += board to score }
    override fun unlockAchievement(key: String) { require(key in PlayGamesPlan.achievements); achievements += key }
}

class PlayGamesEvents(private val gateway: PlayGamesGateway) {
    fun onCatch(session: GameSession, engine: GameEngine) {
        if (session.caught >= 1) gateway.unlockAchievement(PlayGamesPlan.FIRST_RECORD)
        if (session.highestCombo >= 20) gateway.unlockAchievement(PlayGamesPlan.COMBO_MASTER)
        if (engine.birdCatches > 0) gateway.unlockAchievement(PlayGamesPlan.BIRD_SURVIVOR)
        if (engine.windCatches > 0) gateway.unlockAchievement(PlayGamesPlan.STORM_SURVIVOR)
        if (engine.quakeCatches > 0) gateway.unlockAchievement(PlayGamesPlan.EARTHQUAKE_SURVIVOR)
    }
    fun onFinished(session: GameSession, highestCompleted: Int, campaignTotal: Int) {
        if (highestCompleted >= 10) gateway.unlockAchievement(PlayGamesPlan.HALFWAY_THERE)
        if (highestCompleted >= 20) gateway.unlockAchievement(PlayGamesPlan.ARCADE_LEGEND)
        if (session.endless) {
            gateway.submitScore(PlayGamesPlan.ENDLESS,session.score)
            gateway.submitScore(PlayGamesPlan.WEEKLY,session.score)
        } else if (session.level.number == 20 && session.phase == Phase.COMPLETE && highestCompleted >= 20)
            gateway.submitScore(PlayGamesPlan.CAMPAIGN,campaignTotal)
    }
}
