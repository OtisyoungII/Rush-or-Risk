# Rush or Risk release candidate checklist

Current engineering source targets version 1.0, build 5, bundle `com.APLDEVO.Rush-or-Risk`. The accepted Build 5 installation on the iPhone 15 Pro must remain in place. This checklist does not authorize an install, archive upload, price change, or App Store submission.

## Engineering gates

- [ ] Swift package tests pass on the release branch in GitHub Actions.
- [ ] An unsigned iOS Release simulator build passes on the macOS runner.
- [ ] The compiled Release app excludes `GameCenterResources.gamekit` and `gameCenterResources.json`.
- [ ] Confirm three production leaderboard identifiers and seven achievement identifiers remain consistent between source and the App Store Connect records.
- [ ] On an approved separate device or installation, verify Game Center sign-in, score acknowledgment and retrieval, achievement reporting, account switching, offline queue recovery, weekly rollover, and duplicate prevention.
- [ ] On approved hardware, verify campaign and Endless scoring, iPhone and iPad layout, audio, pause, backgrounding, interruptions, and progression preservation. Do not overwrite the accepted iPhone installation to manufacture an older-build migration test.
- [ ] Produce a signed Release archive only after these checks and owner approval for the release operation.

## Storefront and account gates

- [ ] Confirm the existing app record, Game Center capability, provisioning, three leaderboards, seven achievements, and the Monday 05:00 UTC seven-day Weekly Rush schedule. Do not create duplicate records or use local debug results as production evidence.
- [ ] Verify Paid Apps Agreement, banking, tax, Small Business Program status, and Otis Execution Systems LLC seller identity. The Account Holder handles agreements and financial entry.
- [ ] Preview the approved USD $3.99 one-time price and Apple's regional equivalents. Do not alter live pricing without explicit authorization.
- [ ] Review App Privacy for local settings, progression, scores, and queued submissions, plus player identifiers, scores, and achievements sent through Apple Game Center. Do not reuse the pre-Game-Center “Data Not Collected” declaration without review.
- [ ] Complete the age-rating questionnaire from shipped game behavior.
- [ ] Capture actual landscape gameplay screenshots at Apple's required Dynamic Island iPhone and 13-inch iPad sizes. Accepted Dynamic Island medium iPhone landscape resolutions include **2556 × 1179** and **2622 × 1206** pixels; accepted 13-inch iPad landscape resolutions include **2752 × 2064** and **2732 × 2048** pixels. Use the size emitted by the actual supported device. At least one screenshot is required for each supported device class; Apple accepts up to ten per size. See [Apple's screenshot specifications](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications).
- [ ] Confirm the public [product](https://otisexecutionsystems.com/rush-or-risk), [support](https://otisexecutionsystems.com/rush-or-risk/support), and [privacy](https://otisexecutionsystems.com/rush-or-risk/privacy) pages. The website currently advertises the earlier planned $2.99 price; prepare a separate, owner-authorized website correction before directing commercial buyers there. Preserve the official domain and routes.
- [ ] Review final description, subtitle, keywords, support contact, screenshots, and copyright in App Store Connect.

## Release controls

- [ ] Require explicit owner authorization before changing prices, accepting agreements, uploading a binary, submitting to review, merging this branch, or altering production website configuration.
- [ ] Never uninstall or overwrite the accepted Build 5 installation or clear its local scores and progression without separate approval.
