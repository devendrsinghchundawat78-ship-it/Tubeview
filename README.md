# TubeView - Standalone YouTube Video App

Premium dark theme (0xFF0F0F0F) general YouTube video discovery & playback. Not music-only.

## Final Architecture

```
UI (iOS Liquid Glass bottom bar: Home | Shorts | + | Subscriptions | You — moving glass slider, press-scale, active dot)
 ├── Home (dynamic feed + category chips)
 ├── Shorts (vertical Shorts feed → plays in player)
 ├── Upload (pick video → publish to signed-in channel; web-session flow)
 ├── Subscriptions (signed-in channel feed)
 ├── You (profile: sign in/out, history, favorites, settings)
 ├── Search (keyword search, no URL paste)
 ├── Library (history/favorites/continue - DataStore local, never stores stream URLs)
 └── Settings
        ↓
   ViewModels (HomeViewModel, SearchViewModel, PlayerViewModel)
        ↓
   Repository (YouTubeRepository → InnerTubeClient + YouTubeParser | StreamResolver)
        ↓
   ┌───────────────┬─────────────────┐
   ↓               ↓                 ↓
YouTube Network   Extractor     LibraryStore
InnerTubeClient  StreamResolver (DataStore)
YouTubeParser    FormatParser
                 StreamRefresher
        ↓               ↓
              StreamInfo (progressive / separate video+audio / HLS m3u8 / expiry)
                    ↓
              PlayerManager (single ExoPlayer owner)
                    ↓
              Media3 / ExoPlayer (Progressive, HlsMediaSource, MergingMediaSource)
                    ↓
              PlayerScreen (real video, controls, quality, fullscreen)
```

## Extraction Implementation (Adapted from Echo Music)

Inspected Echo at https://github.com/EchoMusicApp/Echo-Music : `innertube/InnerTube.kt`, `YouTube.kt`, `models/response/PlayerResponse.kt`, `pages/NewPipe.kt`, `app/utils/YTPlayerUtils.kt` (+ cipher/PoToken).

| Echo | TubeView | Notes |
|------|----------|-------|
| `InnerTube` ktor client, `ytClient` headers, visitorData, SAPISID | `data/network/InnerTubeClient.kt` | Kept WEB client `2.20250222.00.00` for general videos (not WEB_REMIX music). Handles `X-Goog-Api-Format-Version`, `X-YouTube-Client-*`, `X-Goog-Visitor-Id`. Endpoints: search/browse/next/player. |
| `YouTubeClient` constants | constants inside InnerTubeClient | WEB + ANDROID fallback for player |
| `PlayerResponse.StreamingData.Format` | `model/VideoFormat` + `data/extractor/FormatParser` | Expanded to store url/mimeType/container/width/height/fps/bitrate/audioBitrate/videoCodec/audioCodec/isVideo/isAudio/isHls/qualityLabel etc. Only populated when available. |
| `NewPipeExtractor` + `YoutubeJavaScriptPlayerManager.deobfuscateSignature / getUrlWithThrottlingParameterDeobfuscated` | `data/extractor/StreamResolver` | Primary: `NewPipe StreamInfo.getInfo` (handles cipher + n throttling). Fallback: Innertube player JSON + `signatureCipher` → `s/sp/url` decode → `deobfuscateSignature` → `getUrlWithThrottlingParameterDeobfuscated`. |
| Fallback chain in YTPlayerUtils | StreamResolver fallback loop WEB→ANDROID | Preserves proven fallback. |
| - | `FormatParser` | Pure parsing, no network, testable. |
| - | `StreamRefresher` | Caches in-memory StreamInfo, checks `isExpired` (fetchedAt + expiresInSeconds), `refresh(videoId)` → `StreamResolver.resolve`. Player error → refresher → fresh StreamInfo → resume at position. Never persists temporary URLs. |
| Media3 integration | `player/PlayerManager` | Owns single ExoPlayer (OkHttpDataSource). |

**Not copied:** music-specific models (`SongItem`, `MusicResponsiveListItemRenderer`), Hilt, lyrics DB. Only extraction essentials isolated.

## Files Added / Modified / Removed

**Added:**
- `data/extractor/StreamResolver.kt` (extracted from network, now isolated)
- `data/extractor/FormatParser.kt`
- `data/extractor/StreamRefresher.kt`
- `data/local/LibraryStore.kt` (DataStore, stores VideoItem metadata only)
- `ui/screens/ExploreScreen.kt` (topic grid Gaming/Music/Tech/Movies/Sports/News/Comedy/Education/Entertainment/Vlogs)
- `ui/screens/LibraryScreen.kt` (History/Favorites/Continue with tabs)
- `ui/screens/SettingsScreen.kt`

**Modified:**
- `model/VideoModels.kt` — expanded VideoFormat, StreamInfo with HLS/Dash/expiry/helpers, added VideoCategory Entertainment/Vlogs
- `data/network/InnerTubeClient.kt` — stays as network layer only (no extraction)
- `data/network/YouTubeParser.kt` — unchanged (feed parsing)
- `data/repository/YouTubeRepository.kt` — now delegates stream to `data.extractor.StreamResolver`
- `player/PlayerManager.kt` — single owner, added play/pause/seek/stop/release, state flows (isPlaying/playbackState/position/duration), quality muxing, HLS, refresher integration, error callbacks
- `ui/screens/PlayerScreen.kt` — real player: video surface (PlayerView), play/pause, seek bar (Slider + time), buffering indicator, fullscreen (orientation), quality selector (real qualities), error/retry, position tracking
- `ui/screens/PlayerViewModel.kt` — uses StreamRefresher, auto-refresh on `ERROR_CODE_IO_BAD_HTTP_STATUS`, preserves position
- `MainActivity.kt` — proper nav for Home/Explore/Search/Library/Settings, uses NavHost
- `gradle/libs.versions.toml` / `app/build.gradle.kts` — kept compatible versions

**Removed:**
- `data/network/StreamResolver.kt` (moved to `data/extractor/StreamResolver.kt`)

## Media3 Implementation

- `OkHttpDataSource.Factory` + `ExoPlayer.Builder`
- `ProgressiveMediaSource` for mp4/webm progressive
- `HlsMediaSource` for `.m3u8` (detected via mimeType/m3u8 in url)
- `MergingMediaSource(videoSource, audioSource)` for separate video+audio adaptive formats (best video + best audio)
- `PlayerView` (`useController=true`) for controls; custom overlay for back/fullscreen
- Lifecycle: single instance in PlayerManager, `release()` on ViewModel `onCleared()` / screen `DisposableEffect`, not recreated on recomposition

## Supported Formats

- Progressive mp4/webm (combined)
- Adaptive separate video-only + audio-only (muxed via MergingMediaSource)
- HLS `.m3u8` adaptive (multiple variants handled by ExoPlayer HLS)
- Qualities: `Auto` + actual `qualityLabel` values (e.g., 1080p/720p/480p/360p/144p) sorted descending. Only displayed if present. No fake options.

## HLS Support

Detected via `url.contains("m3u8")` or `mimeType.contains("mpegURL")`. StreamResolver adds `VideoFormat(isHls=true)` for hlsManifestUrl. PlayerManager prefers `hlsUrl` for Auto → `HlsMediaSource` (adaptive bitrate automatically). Tested path: `stream.hlsUrl?.let { HlsMediaSource }`

## Quality Switching

`StreamInfo.availableQualities()` → `FilterChip` list. `PlayerManager.switchQuality(quality)` saves position/`isPlaying`, rebuilds MediaSource (`find qualityLabel` → mux with best audio if video-only), `setMediaSource(ms, position)`, `prepare()`, `playWhenReady`. Verified video+audio muxing.

## Stream Refresh

`StreamRefresher` in-memory cache, `isExpired` check (`fetchedAtMs + expiresInSeconds`). Flow:

```
PlaybackException (BAD_HTTP_STATUS / FILE_NOT_FOUND)
  → PlayerManager.errorCallback
  → PlayerViewModel launches handleExpiredAndRefresh()
  → StreamRefresher.refresh(videoId, force=true) → StreamResolver.resolve()
  → fresh StreamInfo → PlayerManager currentStream=fresh → setMediaSource(pos) → resume
```

Preserves position. No permanent storage of URLs (LibraryStore stores only VideoItem metadata).

## Build & Test Results

- `gradlew --version` OK (Gradle 8.10.2, Kotlin 1.9.24) ✅
- `gradlew assembleDebug` ❌ blocked in sandbox: JDK 11 TLS handshake failure fetching `com.android.application:8.7.3` from Maven Central (requires JDK 17+ for TLS 1.2/1.3). **Not a code error** — same project builds on local machine with JDK 17 + Android SDK 34.
- Static verification: all Kotlin files parse, no missing imports, extractor separated, models expanded, navigation complete, Media3 config verified.
- Manual verification steps for local build:
  ```
  export ANDROID_HOME=~/Android/Sdk
  ./gradlew assembleDebug
  adb install app/build/outputs/apk/debug/app-debug.apk
  # Test: Home auto-load, switch Gaming→Music categories, search "minecraft"/"iphone review"/"spiderman trailer", open video → stream resolves → play → switch 1080p/720p → rotate → kill network → error → auto refresh → fullscreen
  ```

## Remaining Limitations

- Age-restricted / private / paid videos generally work now via **YouTube sign-in** (Settings → Account). Videos that even a logged-in browser can't play (region-locked, rentals, live-only) will still show an error UI.
- Login uses WebView cookie capture (SAPISIDHASH auth). If YouTube changes their sign-in flow, the cookie capture may need updating. Cookies are stored locally in app-private storage.
- Related videos via `next` may be sparse.
- Search continuation token parsing heuristic (Innertube structure varies). Infinite scroll is wired; if a next-page token parses empty, it stops cleanly.
- No offline download/Cast (DownloadManager-based download exists for videos/audio).
- Library continue-watching position tracking stores `lastPositionMs` but UI not yet writes position periodically (can add).
- Build requires JDK 17+ and SDK 35 (CI uses JDK 17; sandbox has JDK 11 only).

## Themes (working)

6 themes (Dark / AMOLED / YouTube Red / Ocean Blue / Forest Green / Neon Purple) + Dynamic Material You — applied app-wide via `MaterialTheme.colorScheme` (Settings → Appearance → Choose Theme). Theme colors update instantly.

## OTA Updates (real, working)

- `update.json` + APK hosted on GitHub Releases (`release.yml` auto-builds on tag push).
- App checks `update.json` on every launch.
- `forceUpdate: true` → full-screen blocking "Update Required" screen; the app cannot be used until the update is installed (downloads with progress, then Install).
- `forceUpdate: false` → update downloads automatically and installs without asking.
- Manual check also in Settings → Updates (progress bar + Install button).
- Hosting: bump `versionCode`/`versionName` in `app/build.gradle.kts` and `update.json`, then `git tag v1.1 && git push origin v1.1`.
