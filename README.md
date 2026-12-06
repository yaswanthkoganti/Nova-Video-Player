# Nova Player v0.4

Android video player with Media3 and libVLC engines, subtitle tools, playback controls, and a Compose UI.

## Feature notes

- Subtitle placement follows the displayed video aspect ratio in Media3; invalid dimensions and out-of-range settings fall back safely. Manual cue timing adjustment is supported by the subtitle timing utilities and can shift cues earlier or later without negative start times.
- libVLC retains subtitle format coverage, selection, scale and delay controls. Subtitle positioning is applied only where supported by the engine/API; advanced ASS/SSA style tags remain owned by libVLC.
- Media3 provides a live shader for sharpening and colour adjustments with presets. Hardware/device HDR playback is left to Media3's decoder and display path; the shader is an image filter, not AI super-resolution or an HDR tone-mapping implementation. Scaling/cropping modes are separate from enhancement.
- Whisper-compatible services may be configured by API root or with the transcription endpoint suffix. OpenAI, Groq and self-hosted endpoints are supported when they expose the OpenAI-compatible audio transcription route and accept the configured model/key.
- The adaptive launcher icon includes a themed monochrome layer.
- CI runs JVM unit tests, Android lint, debug APK assembly and release APK assembly on pushes and pull requests.

## Build

Requires JDK 17, Android SDK 35 and Gradle 8.9. Run `gradle testDebugUnitTest lintDebug assembleDebug assembleRelease`.

Cloud transcription uploads decoded audio to the endpoint configured in Settings. Review the endpoint's privacy and data-retention policy before use.
