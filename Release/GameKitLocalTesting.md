# Local GameKit qualification

Use the shared Rush or Risk scheme in Xcode 27.2. Run uses Debug with GameKit Debug Mode enabled and the local development arguments. The local resource IDs use periods where the live IDs use hyphens because Xcode's editor rejects hyphens. Local and live-development queues use separate storage keys.

Once installation is explicitly approved, select a physical iPhone running iOS 18.4 or later that can receive this development build without replacing the accepted Build 5. Run under Xcode. In Debug → GameKit → Manage Game Progress, select the device and Rush or Risk project. Verify the three boards, seven achievements, and Weekly Rush's current and next occurrences. Check native sign-in, play a qualifying campaign and Endless session, inspect personal and worldwide ranking diagnostics, and inspect achievement progress. In the local session, verify account switching, queue recovery, and duplicate prevention. Keep GameKit Debug Mode enabled throughout the local test. Do not sync the bundle with App Store Connect.

Record Xcode version, OS version, tested IDs, returned scores and ranks, achievement progress, and errors. Local Game Progress Manager results and live Apple results are separate acceptance gates. No device run has been performed during setup.
