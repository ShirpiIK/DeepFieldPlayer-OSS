# DeepField Player

**Open-source Android video player designed for Vivo phones with built-in DeepField audio support.**

[Download signed APK](https://github.com/ShirpiIK/DeepFieldPlayer-OSS/releases/latest) · [GPL-3.0 license](LICENSE)

## Device compatibility

| Device | Playback | DeepField effect |
|---|---|---|
| Vivo T2x 5G / Android 15 | Earlier versions tested by the developer | Device-provided DeepField tested; v0.14 still needs a device smoke test. |
| Other Vivo phones with built-in DeepField support | Intended for Android 8.0 or newer | Depends on the model, OS, wired/Bluetooth output, and audio session; not all models have been tested. |
| Non-Vivo Android phones | Standard video playback may work on Android 8.0 or newer | Vivo DeepField is not provided by this app. Other device audio effects may be available. |

The player uses the device's own Android audio effects panel and audio session. It does **not** include or redistribute Vivo's proprietary processing engine, firmware, audio-effect libraries or APKs. This is an independent community project, not an official Vivo product. See the [Vivo audio effects FAQ](https://www.vivo.com/ph/support/questionList?categoryId=54474) for device-specific support.

## Main features

- Local video library, embedded audio/subtitle tracks, adjustable audio and subtitle delay.
- Direct authorized HTTPS streams (HLS, DASH and supported media URLs), Android external player intents.
- Double-tap play/pause, triple-tap customizable seek, swipe controls, zoom, picture sizing and PiP.
- Device audio effects and volume boost; effect availability depends on the hardware and playback path.

## Version 0.14

Local and external Android video player. Choose local videos with Add. Long-press files in the system picker to select several. Only granted files appear in the library. Tap a thumbnail for details or scene jumps. Removing a library entry leaves the original file intact.

## Playback
Tap to show or hide controls. Double-tap the video to play/pause. Triple-tap the right half to skip forward, or the left half to skip backward. The default is 10 seconds; use More (•••) → Seek interval to choose 5, 10, 15, 20, or 30 seconds. The setting is saved and also updates the on-screen skip buttons. Double-tap waits briefly to distinguish a triple-tap, which seeks without pausing. Drag horizontally to seek, vertically on the left for brightness or right for media volume. Pinch to zoom or hold for 2×. Fit cycles fit, crop and stretch. The square corners button changes orientation. More (•••) offers picture in picture and Movie/Music mode. Lock disables touch gestures until unlocked.

Use the language and Subtitles buttons for embedded tracks. Tamil audio is preferred. Uses Jellyfin's Media3 FFmpeg decoder as fallback. For DeepField, connect earphones, tap DeepField and select Audio effect. Processing depends on the phone. Compare the same passage at fixed volume.

## Smoke test
Check a stereo clip and a multilingual movie. Test single taps, double-tap pause/resume, triple-tap right/left while playing and paused, seek interval persistence, and skip near the beginning/end. Confirm a triple tap does not toggle play/pause, and that drags, pinches, long-press and screen lock do not trigger a pending tap. Test every language, subtitles off/on, Movie/Music, DeepField, rotate, PiP, screen lock, hold/release speed, background pause, resume after restart, search, watchlist and removal. Test on device for animation smoothness.

## Build and install

JDK 17, SDK 35, Gradle 8.11.1. Android 8.0 (API 26) or newer is required. Download the official signed APK from [Releases](https://github.com/ShirpiIK/DeepFieldPlayer-OSS/releases). Source builds use `gradle :app:testDebugUnitTest :app:assembleDebug`. For a locally signed release, see [BUILD_RELEASE.md](BUILD_RELEASE.md).

The official v0.14 APK was built from the stable Player source and signed with certificate SHA-256 `D3:F2:18:A8:74:12:77:C9:49:42:88:FB:39:FD:01:E2:46:9A:D3:B5:47:00:96:8B:3F:E7:6B:02:68:BD:D5:C1`. The developer's signing key and passwords are not published. New official updates retain the same application ID and certificate. Development builds use a different key, so a one-time migration from a debug installation may require backup and reinstall.

## License

Copyright 2026 ShirpiIK. Original Player source is licensed under [GPL-3.0-only](LICENSE). See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for third-party licenses and exact corresponding sources.

## Red cinema update

Use Size or ••• → Picture size. Fit preserves the complete image. Fill crops to cover. Stretch changes proportions. Width and height fit one edge. Fixed ratios reshape the source into a centered frame. Choose Fit to clear pinch zoom.

Audio or ••• → Volume boost uses Android LoudnessEnhancer on this session only. 100% releases it. 200% targets approximately +6 dB before compression. Start with low device volume. Output and interaction with DeepField depend on the device. Boost resets when opening a video. Test both modes, switching tracks, rotation and PiP.

Choose Size → Auto crop during a bright scene to sample the video surface for embedded borders. Repeat to rescan. The sample stays in memory only. Pinch for manual zoom. Fit resets the crop. Some picture edges can be lost when filling the display.

## Audio sync
Open the language button → Audio delay or ••• → Audio delay. For late dialogue try −200 ms. For early dialogue try +200 ms. Offsets apply to all tracks of this video. Reset returns to 0. The clock correction may briefly hold or advance the picture. Test after a seek, with DeepField, and in both landscape orientations. The gradients should extend behind the cutout while buttons stay clear.

## Subtitle sync
Subtitles → Subtitle delay or ••• → Subtitle delay. Negative values show subtitles earlier and positive values show them later. The offset is shared across selectable subtitle tracks for this video and saved independently from audio delay. It cannot move text burned into the image. Check the next few lines after adjustments, then seek backward, switch languages and reopen the video to verify the saved offset.

## External playback
In NewPipe use the external video player action. Choose DeepField Player → Just once. Test a regular video with audio, check DeepField with earphones, press Back and open a second video. Also try Open with from a file manager that grants content URI access.

Accepts Android VIEW with typed HTTPS video URLs, HLS, DASH, SmoothStreaming and shared content videos. Requires INTERNET for streaming. No extraction of watch pages, external cookies, DRM keys, HTTP cleartext or separate audio URLs. Some providers may reject third-party requests. External playback does not add the URI to the library or save progress or timing preferences. Local playback remains available offline.

## 0.9 external stream diagnostics
For direct HTTPS googlevideo.com /videoplayback URLs, try the regular GET first. On HTTP 400, 403 or 405, try a NewPipe-style media POST once and use that method for this source's subsequent media ranges. No cookie import, signature changes or persistent URL storage. The error panel reports the final HTTP status, with Retry and Return to source app. Retry reuses the same link. For expired links request a new stream from NewPipe.

## Share a YouTube link
In YouTube or NewPipe select Share → DeepField Player. Tap Play inside YouTube's embedded player. Normal watch, Shorts, live, embed and youtu.be links are accepted. Rotate for a larger player. Rotate back for Reload or Open in YouTube if embedding is restricted. This path uses YouTube's WebView player and requires internet. It does not import videos into the library. The system effects button is experimental and cannot target a WebView audio session. ExoPlayer controls remain separate.

## Stream
Tap Stream on Home to paste a URL. Direct HTTPS media uses Media3. Optional matching direct audio is intended for separate video-only and audio-only files with compatible timelines. Use the ordinary YouTube share URL for embedded playback. No native effects are guaranteed for embeds. NewPipe's Open with path remains available and receives only the stream it sends.

## Pair audio from NewPipe
Enable both external players in NewPipe. Open a video via the external player in DeepField Player, choose ••• → Pair NewPipe audio. Within three minutes use Background on that same video and select DeepField Player. Verify the title before choosing Play together. One pending video is held only in process memory. Android may discard it. The two HTTPS links must be playable and have compatible timelines. Titles are a matching hint, not unique IDs. Test with a regular on-demand video, then seek and try DeepField. Share uses a different path.
