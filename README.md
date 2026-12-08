# Nova Player v0.4

A from-scratch rebuild. The previous round's attempt (handed to another AI session to continue)
came back with duplicate classes, invalid Kotlin, and placeholder screens that silently dropped
most of the app's real functionality. None of that was reused — this version was written fresh,
file by file, cross-checked for internal consistency, and is what actually implements the fixes
you asked for, in priority order.

## Get the APK
No Android SDK/compiler is available in the environment this was written in, so no APK is
bundled. Two ways to get one:

1. **GitHub Actions (no local setup):** push this folder to a repo. `.github/workflows/build-apk.yml`
   installs the SDK directly via `sdkmanager` (not `android-actions/setup-android`, which fails
   with "Failed to find package 'tools'" on current runners), runs the unit tests, then builds.
   Download `NovaPlayer-apk` → `app-universal-debug.apk` from the finished run; it's debug-signed
   and installs directly. If the build fails, the run's Summary tab has the compiler errors, and
   the `logs` artifact has full output — send me either and I'll fix it.
2. **Android Studio / CLI:** open the folder and Run, or `./build-apk.sh` (needs JDK 17 + Android
   SDK platform 35 + build-tools 35.0.0 + Gradle 8.9).

## What changed this round, in your priority order

### 1. Subtitle positioning — rebuilt, not patched
The previous version tried to approximate position via Media3's built-in `SubtitleView` padding,
which doesn't account for the actual letterboxed/pillarboxed picture — that's why manual
positioning "didn't work at all." This version:
- Switches off Media3's native subtitle rendering entirely and draws subtitles itself
  (`ui/SubtitleOverlay.kt`), positioned against the **real on-screen video rectangle** computed by
  `engine/SubtitleLayout.kt`'s `displayedVideoRect()` — correct for all five resize modes (Fit,
  Crop, Stretch, 16:9, 4:3), including letterbox bars, pillarbox bars, and Crop's overflow.
- Three position modes: **Manual** (fixed height from the screen bottom — a pure calculation,
  independent of the video, so it is guaranteed to move the subtitle), **Auto** (centers in the
  letterbox bar when there's room, otherwise sits just above the picture), **On picture** (always
  anchored to the video's own bottom edge).
- Adjustable live, on-screen, from the player (Tracks → "Adjust position on screen…") as well as
  in Settings.
- Both pure functions (`displayedVideoRect`, `subtitleBottomOffsetPx`) are unit tested with
  concrete numbers (`app/src/test/.../LogicTest.kt`) — letterboxing, pillarboxing, Crop overflow,
  forced 16:9/4:3 framing, and each position mode. I hand-verified the expected numbers
  independently (see the maths in that test file's comments) before writing the tests, not after.
- **Scope limit, stated honestly:** this only works on the Media3 engine. libVLC has no public
  per-cue text/timing API in libvlc-android, so it keeps rendering its own subtitles natively —
  you still see them, just not repositionable by the app. The UI says this explicitly rather than
  silently dropping subtitles (which an earlier draft of this feature did for libVLC/SMB sources).

### 2. Video enhancement (HDR-look / upscale) — now actually rebuilds the GPU pipeline
The previous version attached the shader once, lazily; later toggles only changed shader
*uniforms* without re-attaching it, so a first-time "off → on" could show no visible change.
`Media3Engine.setEnhance()` now explicitly rebuilds `player.setVideoEffects(...)` and re-seeks to
the current position whenever enhancement is switched on/off or Upscale is toggled (both change
the shader itself, not just its parameters). Added: **Clarity** (local contrast), an **HDR-style**
tone curve + vibrance boost, and a **bicubic upscale** toward the screen's resolution. The UI is
explicit that this is a GPU filter, not real HDR tone-mapping or AI super-resolution — keep it off
for genuine HDR10/Dolby Vision sources. Only on the Media3 engine (`caps.enhance`).

### 3. Open-source subtitle generation — no Whisper API dependency
Settings now has a **"Speech-to-text server"** field instead of an OpenAI API key: point it at a
server you run yourself — whisper.cpp's bundled `server` example, or a faster-whisper-based server
such as "speaches" / whisper-asr-webservice — all free and open source, speaking the same simple
upload API OpenAI's endpoint uses. The API key field is optional (most self-hosted servers don't
need one). Telugu, Tamil and Malayalam have no small offline model, so subtitle generation for
those always routes through this server; English, Hindi, Spanish, French, German, Italian,
Portuguese, Russian, Japanese and Chinese still work fully offline (Vosk). On-device translation
(ML Kit) covers everything except Malayalam, which ML Kit doesn't support — OpenSubtitles search
still covers it.

### New app icon
Completely redesigned from scratch (not a tweak of the one you called sloppy): one diagonal
indigo→violet→pink gradient, a single thin precise ring, one crisp glassy play triangle with a
soft drop shadow and highlight. Deliberately fewer elements than before — the earlier sparkle/dot
scatter was likely what read as cluttered.

## Also preserved from earlier rounds
Two-engine playback (Media3 + libVLC) with automatic fallback, MX-style gestures (brightness/
volume/seek swipes, double-tap seek, pinch zoom, hold-to-speed, lock), aspect modes, A-B loop,
frame step, bookmarks, sleep timer, per-video resume memory, equalizer (both engines), volume
boost, background audio with lock-screen controls, seek-bar thumbnail previews, SMB browsing,
DLNA/UPnP discovery+browse, Chromecast (local files served over HTTP), OpenSubtitles search,
start-orientation preference, and separate accent colours for the controls and seek bar.

## Material 3: stable, not "Expressive"
The alpha-only Material 3 Expressive artifact (`1.4.0-alpha*`) used in an earlier round was the
single biggest build-risk item — an alpha dependency whose API surface isn't guaranteed to match
what's described in Google's preview material. This version uses **stable Material 3** with a
hand-built skin (rounder shapes, bolder type, a spring-animated shape-morphing play button) to get
a similarly modern look without that risk.

## Honest risks (not compiled or run on a device from this environment)
- Every file was checked by hand for brace/paren balance, well-formed XML, and that every field
  and function referenced across files actually exists where it's declared (including the exact
  failure modes — duplicate classes, stale references — found in the previous broken attempt).
  Pure logic (subtitle position maths, SRT parsing, natural sort) was independently re-derived in
  Python and cross-checked against the Kotlin before the unit tests were written. None of this
  substitutes for an actual compiler.
- `androidx.media3.effect`'s `BaseGlShaderProgram`/`GlProgram` API and libVLC 3.6.0's reflection
  fallbacks (`nextFrame`, `setScale`, `getCurrentVideoTrack`) are used as best-effort/best-guess —
  the reflection calls are guarded with `runCatching` specifically because I can't verify they
  exist in this exact library version.
- Vosk model filenames (`Langs.offline`) are standard, long-published ones, but not re-verified
  live — if a download 404s, check alphacephei.com/vosk/models for the current name.
- Chromecast needs Google Play Services; casting works best with MP4/H.264 and can't cast `smb://`
  sources (no attempt is made to transcode).
