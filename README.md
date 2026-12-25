# DOZAX EDITOR 0.2

An Android photo/video editing starter app with a dark interface and English, Arabic, and Kurdish (Sorani) UI strings.

## Currently implemented
- Pick a photo from Android's document picker.
- Preview photo adjustments: brightness, contrast, saturation, and warmth.
- Rotate a photo in 90-degree steps.
- Save the adjusted photo to `Pictures/DOZAX`.
- Pick multiple videos.
- Export selected clips as a sequence with percentage-based trimming, speed adjustment, optional grayscale, and selectable output height (720p through 4320p), using AndroidX Media3 Transformer.
- Save exported MP4 files to `Movies/DOZAX`.

## Build an APK
1. Open this project folder in Android Studio (Giraffe or newer recommended).
2. Allow Gradle sync and install Android SDK 34 if prompted.
3. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

Alternatively, push the contents of this folder to a GitHub repository and run the **Build APK** workflow from the Actions tab. Download the `DOZAX-EDITOR-apk` artifact after the workflow succeeds.

## Important limitations
This is an early functional build, not a full CapCut/Lightroom replacement. It does not yet include a multi-track timeline, interactive video preview, keyframes, transitions, text overlays, music mixing, subtitles, chroma key, stabilization, AI tools, curves/HSL/LUTs, or MOV export. The 4320p option depends on the device encoder and source media; not every phone can export 8K. Test exports on the target Android device before relying on them.

Minimum Android version: Android 10 (API 29). Compile SDK: 34.
