# Rush or Risk commercial release

App Store Connect app 6836868998 · iOS · com.APLDEVO.Rush-or-Risk

## Game Center configuration draft

| Proposed identifier | Display name | Configuration |
| --- | --- | --- |
| rushrisk.score.stage.v1 | Arcade Champions | Classic, highest first, cumulative campaign total |
| rushrisk.score.endless.v1 | Endless Legends | Classic, highest first, best integer Endless score |
| rushrisk.score.endless-weekly.v1 | Weekly Rush | Recurring, seven-day duration and restart interval, highest first, Endless only |

Ranked Arcade Champions runs start at Level 1 and continue through Next Level in the same play session. Each terminal stage contributes its existing score once, including the last stage's partial score on game over. A Level 20 clear also finalizes the run. Pause and backgrounding retain the run in memory. Exit, app termination, retry, and replay forfeit an unfinished ranked run. Start again from Level 1 to enter a fresh ranked run. Later level selection and Endless never contribute. Highest level remains local progression. Bind the result to the Game Center player at campaign start and keep unsigned runs local.

Use integer best-score ranking, high to low, on all three boards. Leave optional range limits unset, since Endless has no fixed upper scoring limit. Weekly Rush repeats every seven days with a seven-day active window and an owner-approved UTC start.

Present native Game Center from an explicit menu entry. Use GKLocalPlayer authentication and GKGameCenterViewController. Offline and unauthenticated play continue with local personal bests. Keep beta scores local and never derive production submissions from UserDefaults high scores or progression unlocks.

Record new ranked results at the guarded terminal transition with one immutable run ID. Use a durable outbox keyed by player identity, run ID, and destination. Only retry for the same authenticated player. Keep unsigned runs local if no player was known when the run started. Keep classic maxima and expire weekly entries when the current Apple leaderboard occurrence no longer matches the occurrence in which the run finished. If the occurrence cannot be established, retain the classic results and skip the weekly submission. A crash after Apple accepts a request can still generate a retry, so use best-score boards and absolute achievement completion to avoid additive effects.

Reject inconsistent result records and derive score and achievement events from accepted game-session events. Client-side checks cannot establish that a modified client played honestly. High scores and unusual legal play are not evidence of fabrication. Preserve the owner's strategy and do not infer or investigate it.

## Achievement draft

| Achievement | Proposed trigger |
| --- | --- |
| First Record (`rushrisk.achievement.first-record.v1`) | First accepted catch |
| Combo Master (`rushrisk.achievement.combo-master.v1`) | 24 consecutive accepted catches, the existing 4× breakpoint |
| Bird Survivor (`rushrisk.achievement.bird-survivor.v1`) | Catch the same record after a bird carries and releases it |
| Storm Survivor (`rushrisk.achievement.storm-survivor.v1`) | Finish an active wind event alive and catch at least one record during it |
| Earthquake Survivor (`rushrisk.achievement.earthquake-survivor.v1`) | Finish an active quake alive and catch at least one record during it |
| Halfway There (`rushrisk.achievement.halfway-there.v1`) | Complete Level 10 |
| Arcade Legend (`rushrisk.achievement.arcade-legend.v1`) | Complete Level 20 |

No hazard achievement for warnings, canceled events, or replayed callbacks. Treat Shield use as survival. Verify thresholds on device before publishing achievement descriptions.

## Paid storefront draft

- Set the US base price to USD 3.99 as a one-time paid download, with no free edition, subscriptions, in-app purchases, or in-game advertising. Use Apple's generated regional equivalents in the pricing preview. Keep regional overrides empty unless approved. Existing purchasers retain full access after future price increases, which require owner approval.
- Estimated proceeds before tax and adjustments are $3.3915 at 15% or $2.793 at 30%. Small Business Program enrollment remains unverified. Proposed first-month marketing ceiling is $100, with a target acquisition cost of $1.50 or less. No advertising campaign is scheduled.
- Use native Apple Game Center. Dedicated AWS cost target is $0/month, with no Render dependencies.
- Confirm the Paid Apps Agreement in Business → Agreements, banking and tax completion, Small Business Program status, and the legal seller identity. Confirm the displayed developer name and seller match the owner's OES branding before submission.
- Confirm privacy disclosures for the final GameKit data flow, complete the current age-rating questionnaire, and prepare actual landscape screenshots from iPhone and iPad. Verify the bundled music at low volume on physical hardware and capture route and transition behavior.
- Use native Game Center with zero incremental backend hosting in this design. Confirm the applicable Apple membership and commission terms on the account.

## Store description draft

Primary category: Games → Arcade.

Promotional text: Catch falling records, outsmart hazards, and chase your best score across 20 Detroit-inspired arcade levels and Endless Mode.

Subtitle: Detroit Record-Catching Arcade

Keywords: records,vinyl,detroit,catch,arcade,combo,birds,reflex,endless,leaderboard

Copyright: 2026 Otis Execution Systems LLC

Support URL: https://otisexecutionsystems.com/rush-or-risk/support

Privacy URL: https://otisexecutionsystems.com/rush-or-risk/privacy

Both routes returned HTTP 200 on December 9, 2026. The website still displays the earlier planned $2.99 price; the approved $3.99 proposal requires a separate owner-authorized website correction before commercial launch. Support copy should ask for model, OS, build, mode, and reproduction steps. Disclose the final Game Center player, score and achievement data flow after reviewing Apple’s current App Privacy questionnaire and OES’s handling of support feedback.

Screenshot sequence: capture actual landscape gameplay on iPhone and iPad, followed by earned power-ups, a bird carrying a record, native Game Center competition, and the level-select progression screen. Capture after verifying the signed build and approved Game Center setup.

Catch falling records in a Detroit-inspired arcade game that keeps changing the rhythm. Tap or drag your catcher through 20 levels, earn Shield and Slow Motion, and watch for gusts, record-stealing birds, and earthquakes.

Start at Level 1 and see how far a single campaign can take you. Clear the final mix to unlock Endless Mode and chase an all-time or weekly best. Compete through Game Center or play on iPhone and iPad with local scores and progression.

## Physical acceptance

### Offline metadata checks

- Screenshot capture targets are native gameplay on a supported Dynamic Island iPhone and a 13-inch iPad. Capture opening gameplay, active power-ups, a bird carrying a record, level progression, and Game Center only after runtime verification. Existing icon art can be reused. Required final screenshots remain outstanding.
- Prepare age-rating answers from the shipped game. Review stylized arcade hazards, Game Center competition and user display names, and whether any platform-provided communication applies. Confirm the final questionnaire before saving.
- Privacy review must account for on-device settings, scores and progression, the local submission queue, and eligible Game Center player, score and achievement data sent to Apple. Confirm the approved support contact, live support and privacy URLs, and support data handling before publishing.
- In one authenticated Apple session, inventory the existing app and Game Center records, verify configuration and signing entitlement, verify Paid Apps Agreement, banking and tax completion, Small Business Program and OES seller identity, inspect metadata/privacy/age rating, and preview USD 3.99 and regional equivalents. Use the Account Holder for required agreements and financial details. Release archive and upload are gated on engineering acceptance.

### Android follow-on

After iOS qualification, use a native Kotlin Android project with an Android game rendering/audio layer. Port the deterministic scoring, levels, spawn patterns, hazards, physics tolerances, progression and pause rules, and validate parity with shared replay fixtures. Reuse original artwork in Assets.xcassets, bundled WAV loops and effects, approved app icon source, and level/trigger specifications after confirming platform rights. Keep iOS and Android saves local unless a separately approved design changes that.

Configure Google Play Games Services authentication, three equivalent leaderboard experiences, and the seven existing achievements. Validate recurring competition support before committing to identical weekly semantics. Use dedicated tester profiles, debug and release signing fingerprints, physical-device tests, and GitHub source control. Prepare Play Console store listing, Data safety, content rating, signing, test tracks and paid availability. Target USD 3.99, one purchase, no ads or in-app purchases, and no dedicated backend. Android implementation has not started.

- Preserve the accepted Build 5 installation and its local scores and progression. Test any future in-place update only after approval and only from the actual installed baseline; do not uninstall, downgrade, or replay older Build 2→3→4 migrations on the iPhone 15 Pro.
- Sign in with a test player. Clear Level 1, continue into Level 2, and verify one combined Arcade Champions result after game over. Repeat with a retry and with direct Level 2 entry and confirm neither produces a ranked campaign result.
- Earn First Record and exercise a hazard achievement. Repeat the qualifying event and confirm completion is stable. Verify the other five triggers against the achievement table.
- End an Endless run offline after signing in. Switch to a second player and reconnect, then return to the original player to confirm only that account can sync the queued score. Run once inside a weekly occurrence and once across a rollover using test configuration.
- On physical iPhone and iPad, review landscape layout, pause and resume, app backgrounding, interruption recovery, and audible menu/gameplay music with player-enabled sound at normal volume. Capture screenshots from the accepted build.

### Mac follow-on

Keep Mac Catalyst and the Apple silicon iOS-on-Mac destination disabled for the iPhone and iPad release. If Mac is approved, first enable iOS-on-Mac in an isolated development configuration and run the existing iPad interface on Apple silicon. Check click and trackpad click-drag against the existing tap and drag behavior. If the system's touch mappings miss a gesture, translate pointer input into the existing bounded catcher movement. Use the current gameplay input and timing rules.

Give menu and stage controls visible keyboard focus and support Tab, Shift-Tab, Return, and Escape. Add arrow-key catcher movement with key-up and focus-loss handling, and route Escape to the existing pause action. Test minimum and expanded windows, focus changes, and resizing mid-stage with scores and lives preserved. Use window geometry for the adaptive layout. Evaluate Catalyst separately if iOS-on-Mac cannot meet these requirements or a dedicated macOS build is desired. Confirm public Mac availability separately in App Store Connect.
