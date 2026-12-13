# Physical qualification — 2026-12-12

Historical baseline for commit `5a03cfc`. Its character-origin records and Android-specific opening pace were superseded by the iPhone parity correction documented in `IOS_PARITY_AUDIT.md`.

## Device and package

- ADB listed one physical device, Motorola moto g play (2023), serial `ZY22JMDHLS`, Android 13/API 33. The owner approved installation. No tablet was connected.
- Debug APK: `rush-or-risk-api36-physical-parity-debug.apk`, 5,794,201 bytes, SHA-256 `32274A4B1B68AB686AEE8CC78F802CBE247550DE808F9986F21F4D86678CFFB2`.
- Verified with Android build tools before installation: package `com.otisexecutionsystems.rushorrisk`, version `0.1.0-android-dev`, compile SDK 36, target SDK 36. Installed with `adb install -r --no-incremental`; no uninstall or data clear. The saved preference file's SHA-256 remained `32890e324dafb983c750484cd76aac26e790c2b1345eec168f6e342043b2e682` across reinstall.

## Results

- `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:app:testDebugUnitTest` succeeded; 9 unit tests passed. Four Android instrumented tests passed on the physical Motorola. These cover all 20 stage completion rules, the opening throw and catch, timed hazard cues and pause, and both original music files decoding and resuming. Music playback in the instrumented test used zero player volume.
- All 20 stages were launched on the physical screen through debug qualification without a process failure. This checks rendering and startup, not a human playthrough of each stage.
- A marked stage 20 debug qualification run completed its 60-second survival objective on the device (`phase=COMPLETE`, score 2260). Device logs during that run show wind, bird, and earthquake cues. Debug runs use extra lives and do not write campaign progress.
- Physical home and gameplay screenshots were captured under `outputs/android/physical-moto-g-play-2023/` in the task workspace. The current-build examples are `final-home-current.png` and `final-wind.png`. The home screen's text fits its buttons. `uiautomator dump` exposed the custom Canvas controls as virtual accessibility nodes.
- The owner's physical play feedback found records appearing from the sky and stages 1–2 too slow, with stage 2's 14-catch target too long. The Android branch now launches records from the character, shortens the opening targets to 6 and 8 catches, and increases early throw pacing. These are intentional Android differences pending owner acceptance against iOS.
- Original bundled art and audio were byte compared with their iOS source files: 18 PNGs and 2 WAVs, zero differences.

## Still required for acceptance

- Owner playthrough of all stages and Endless on the updated APK, including subjective scoring, power-ups, hazard feel, audio, pause, and background recovery against accepted iOS gameplay. Automated rules and debug runs do not establish full human gameplay parity.
- Physical tablet layout and TalkBack/switch access testing. No physical Android tablet was available.
- Audible music check on a physical device, ownership/licensing confirmation for original art and music, and approved Android Play Games credentials with test resources. The current gateway is deferred and makes no production calls.
- Commercial configuration, signed release bundle, and physical owner acceptance before any Play Store submission.
