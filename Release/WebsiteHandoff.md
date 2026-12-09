# Rush or Risk website copy for OES

## /rush-or-risk

# Rush or Risk

Catch falling records in a Detroit-inspired arcade game. Tap or drag your catcher through 20 levels, earn Shield and Slow Motion, and watch for wind, record-stealing birds, and earthquakes.

Start at Level 1 to build a campaign score. Clear the final mix to unlock Endless Mode and chase a personal best. Play on iPhone or iPad with local high scores.

Planned US App Store price is $3.99 as a one-time purchase. All 20 levels, Endless Mode, Game Center leaderboards and achievements are included. No free edition, ads, subscriptions, in-app purchases, or paid power-ups. Existing purchasers retain full access if the storefront price increases.

Link Support and Privacy to the two relative routes below. Add an App Store link when the production listing is ready.

## /rush-or-risk/support

# Rush or Risk Support

Use the approved OES support contact. Include your device model, iOS or iPadOS version, game version and build, stage or mode, and the steps that reproduce the issue. For audio issues, mention whether you used the speaker, headphones, or Bluetooth. Give us a screenshot if it helps and remove any personal information first.

Local scores and progression are stored on your device. If you are troubleshooting an update, keep the existing installation in place so you retain the local app data.

## /rush-or-risk/privacy

# Rush or Risk Privacy

Rush or Risk is developed by Otis Execution Systems LLC.

**On your device.** The app stores game settings, progression, and recent top local scores in its app preferences. Local score records include a score, level, highest combo, date, and a game-generated run identifier.

**Apple Game Center.** If you sign in, the game uses an Apple player identifier to associate eligible scores and achievements with your account. Eligible reports go to Apple and may wait in an on-device queue until the same account reconnects. Earlier beta scores are not imported into public leaderboards. Local gameplay and personal bests remain available without Game Center.

**Advertising and purchases.** The app contains no ads, in-app purchases, subscriptions, or separate OES leaderboard service. Apple handles the App Store purchase.

**Questions.** Contact Otis Execution Systems LLC using the approved contact on the Rush or Risk Support page.

## Website implementation notes

Use the existing OES navigation, layout, typography, and contact components. The game uses system cyan for arena accents and SwiftUI cyan for branding, with no fixed hex in its AccentColor asset. The exact source-defined dark-blue gradient stop is sRGB (0.02, 0.15, 0.28), which rounds to `#052647` in CSS. Use it as the game-specific dark surface and keep the website's existing palette rules for accents.

Before publishing, confirm the support contact and review the OES site's own hosting, analytics, forms, and support retention separately from the iOS app. This copy does not describe those website practices. Verify the three production routes after deployment.
