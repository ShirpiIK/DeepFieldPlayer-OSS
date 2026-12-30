# Third-party notices and corresponding source

The original DeepField Player code is GPL-3.0-only. Third-party components retain their own copyright and license notices.

## AndroidX Media3 1.6.1
Apache License 2.0. Upstream source: https://github.com/androidx/media/tree/1.6.1
License: [Apache-2.0](licenses/Apache-2.0.txt). Used for ExoPlayer, local and network playback, HLS, DASH, SmoothStreaming, UI, and audio effects integration.

## Jellyfin Media3 FFmpeg decoder 1.6.1+2
The dependency `org.jellyfin.media3:media3-ffmpeg-decoder:1.6.1+2` is distributed under GPL-3.0 according to the upstream project. Exact release and source (including build scripts): https://github.com/jellyfin/jellyfin-androidx-media/releases/tag/v1.6.1%2B2 and https://github.com/jellyfin/jellyfin-androidx-media/tree/v1.6.1%2B2. GPL license: [LICENSE](LICENSE). For the matching nested source, clone recursively:

```sh
git clone --branch 'v1.6.1+2' --recurse-submodules https://github.com/jellyfin/jellyfin-androidx-media.git
```

Upstream source pins AndroidX Media commit `ae9a2339679826f870690092509a135dffc0d7e4` (https://github.com/androidx/media/tree/ae9a2339679826f870690092509a135dffc0d7e4) and FFmpeg commit `d388c347d41e4eb516dec05910551c5461e65615` (https://github.com/FFmpeg/FFmpeg/tree/d388c347d41e4eb516dec05910551c5461e65615). The exact upstream build script identifies included audio decoders and NDK 26.1.10909125. Follow its build instructions/workflows to build the matching extension.

## FFmpeg
FFmpeg and its contributors retain copyright. The licensing terms depend on configured components. See the [upstream license notes](licenses/FFmpeg-LICENSE.md) for the pinned source, [LGPL-2.1](licenses/LGPL-2.1.txt), [GPLv3](LICENSE), and licenses shipped in the pinned FFmpeg source tree. No proprietary Vivo code is incorporated or redistributed.

## Kotlin and JUnit
Kotlin (and Kotlin standard library): Apache-2.0, source https://github.com/JetBrains/kotlin/tree/v2.1.20. JUnit 4.13.2 is a test-only dependency: https://github.com/junit-team/junit4/tree/r4.13.2, Eclipse Public License 1.0.

## Other device and service names
Vivo and DeepField identify the manufacturer's built-in audio feature. Android, YouTube and other names identify their respective platforms; this software is independent and does not imply affiliation or endorsement. Use external streams only where authorized by the provider and rights holder.
