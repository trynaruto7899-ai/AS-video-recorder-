# AS Video Recorder

A starter Android screen-recorder project (Kotlin) using Android MediaProjection and MediaRecorder.

## Build from a phone using GitHub
1. Create a GitHub repository in Chrome and upload the contents of this ZIP (not the ZIP itself).
2. Open the repository's **Actions** tab.
3. Select **Build AS Video Recorder APK** and tap **Run workflow** (or push to `main`).
4. Open the completed workflow run, open **Artifacts**, and download `AS-Video-Recorder-debug`.
5. Extract the downloaded artifact ZIP and install `app-debug.apk`. Allow installation from your browser/files app if Android asks.

## Notes
- The first recording requires Android's system screen-capture consent dialog.
- Audio capture is not implemented in this starter; the current build records screen video only.
- Videos are saved in the app-specific Movies folder. They may not appear in the normal Gallery app.
- Pause/resume depends on Android MediaRecorder support.
- This is a starter project; test it on your device before relying on it. A production release should add a recordings browser, error reporting, orientation handling, and signed release configuration.
