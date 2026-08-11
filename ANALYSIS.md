# TubeView — Project Analysis & Fixes

*Repo: `devendrsinghchundawat78-ship-it/Tubeview` (branch `main`) · Updated: 2026-08-11*

## ✅ Status

| Check | Result |
|---|---|
| CI build (latest commit) | ✅ GREEN |
| Workspace | ✅ Clean — 5 MB, no build artifacts (ZIP download works) |
| PoToken support | ✅ **ADDED** (WebView BotGuard) |
| NewPipeExtractor | ✅ v0.25.2 → **v0.26.4** |

---

## 🔧 Fixes Applied (this session)

### 1. 🚨 PoToken Missing → **FIXED** (sabse bada issue)
YouTube ne 2025 se PoToken mandatory kar diya — bina iske app ko bot samjha jata hai aur streams block ho jati hain.
- **New files:** `data/extractor/potoken/` (5 files — `PoTokenProviderImpl.kt`, `PoTokenWebView.kt`, `PoTokenGenerator.kt`, `PoTokenException.kt`, `JavaScriptUtil.kt`) — official NewPipe app ka implementation ported
- **New asset:** `assets/po_token.html` — BotGuard challenge runner (from NewPipe)
- **New downloader:** `data/extractor/TubeViewDownloader.kt` — shared OkHttp downloader (extractor + BotGuard requests)
- **Registered** via `YoutubeStreamExtractor.setPoTokenProvider(PoTokenProviderImpl)` in `StreamResolver.ensureInit()`
- **Deps added:** RxJava3, RxAndroid, nanojson

### 2. 🔴 NewPipeExtractor outdated → **FIXED**
`v0.25.2` → **`v0.26.4`** (latest, July 2026). Sab APIs verify kiye — getters (getWidth/getHeight/getFps/getItag/getItagItem/getContent), PoTokenProvider, PoTokenResult constructor, `setPoTokenProvider` — sab v0.26.4 me exist karte hain.

### 3. 🔴 InnerTube client version hardcoded/purana → **FIXED**
- WEB client: `2.20250222.00.00` → **`2.20260120.01.00`** (v0.26.4 ka current)
- ANDROID client: `20.10.38` → **`21.03.36`**

### 4. 🟠 Main thread pe network call → **FIXED**
`YouTubeRepository` ke saare methods ab `withContext(Dispatchers.IO)` me wrap hain — main thread pe kabhi network nahi hoga (no NetworkOnMainThreadException / freeze).

### 5. 🟠 visitorData generate nahi hota → **FIXED**
Legacy `visitor_id` endpoint YouTube ne band kar diya tha. Ab visitorData **homepage HTML** se extract hota hai (`"visitorData":"..."` regex), purana endpoint sirf fallback hai.

### 6. 🟡 Stream URL expiry → **IMPROVED**
`StreamRefresher` already exists (in-memory cache + expiry + auto-refresh on player error). Ab PoToken ke saath fresh URLs properly resolve hongi.

### 7. 🟡 Age-restricted/private videos → **IMPROVED**
PoToken se kuch age-restricted videos ab resolve ho jayengi; baaki gracefully error UI dikhati hain (crash nahi).

### 8. 🟡 Build environment (JDK) → **CONFIRMED OK**
CI workflow pehle se JDK 17 set hai (`actions/setup-java@v4`, temurin 17). Sandbox me JDK 11 hai isliye local build yahan possible nahi — CI pe build hoga.

### 9. 🔴 UpdateManager galat URL (Echo Music ka!) → **FIXED**
`update.json` URL ab TubeView ke apne repo pe point karta hai. Note: user ko `update.json` file host karni hogi (GitHub Releases/Pages) — instructions code me diye hain.

### 10. 🟠 `isFavorite()` hamesha false → **FIXED**
Ab sahi se DataStore se read karta hai (`data.first()[key]`).

### 11. 🟠 MusicService auto-start crash risk → **FIXED**
`startForegroundService(MusicService)` app launch pe hataya — Android 8+ pe `ForegroundServiceDidNotStartInTimeException` crash hota tha.

### 12. ⚙️ `java.time.Instant` minSdk issue → **FIXED**
PoTokenWebView me `java.time` (API 26+) ko `System.currentTimeMillis()` se replace kiya — minSdk 24 pe bhi chalega.

---

## 📂 File Map (changed)

**Added:**
```
app/src/main/assets/po_token.html
app/src/main/java/com/tubeview/data/extractor/TubeViewDownloader.kt
app/src/main/java/com/tubeview/data/extractor/potoken/PoTokenException.kt
app/src/main/java/com/tubeview/data/extractor/potoken/PoTokenGenerator.kt
app/src/main/java/com/tubeview/data/extractor/potoken/JavaScriptUtil.kt
app/src/main/java/com/tubeview/data/extractor/potoken/PoTokenWebView.kt
app/src/main/java/com/tubeview/data/extractor/potoken/PoTokenProviderImpl.kt
```

**Modified:** `StreamResolver.kt` (PoToken register + shared downloader), `InnerTubeClient.kt` (visitorData + client versions), `YouTubeRepository.kt` (IO dispatchers), `LibraryStore.kt` (isFavorite), `UpdateManager.kt` (URL), `MainActivity.kt` (no auto-start), `libs.versions.toml` + `app/build.gradle.kts` (deps)

---

## 🐛 Remaining Known Limitations (pre-existing, not errors)

- Age-restricted videos now work when signed in (Settings → Account). Region-locked / rentals / live-only videos may still fail.
- Login cookie capture depends on YouTube's WebView sign-in flow staying stable.
- Library continue-watching position tracking stores `lastPositionMs` but UI doesn't write position periodically yet (can add as a feature)
- Related videos via `next` may be sparse
- OTA: workflow ready — user bas tag push kare (`git tag v1.1 && git push --tags`), GitHub Release ban jayega aur update.json latest APK pe point karega

## 🔑 YouTube Channel Login (WebView, no Firebase)

1. **Settings → Account → Sign in** opens a WebView with Google's sign-in page.
2. After the user signs in, the app detects the `SAPISID` auth cookie, captures all
   youtube/google cookies, and persists them in DataStore (`AccountStore`).
3. `SessionManager` injects `SAPISIDHASH` auth + `Cookie` headers into:
   - InnerTube requests (`InnerTubeClient.post`)
   - NewPipe extractor requests (`TubeViewDownloader`) → PoToken + age-restricted streams
4. Signed-in features: **Subscriptions feed** (Library → Subscriptions), personalized feed, age-restricted videos.
5. Sign out clears cookies (Settings → Account → Sign out).
6. Session auto-restores on next app launch.

Files: `data/local/AccountStore.kt`, `data/auth/SessionManager.kt`, `data/auth/SapisidAuthHelper.kt`, `ui/screens/LoginScreen.kt`, `ui/screens/SubscriptionsScreen.kt`, changes in `MainActivity` / `SettingsScreen` / `LibraryScreen` / `InnerTubeClient` / `TubeViewDownloader` / `YouTubeRepository`.

## 📥 Build Instructions (local machine)

```bash
# Requires: JDK 17+ and Android SDK (platform 35)
export ANDROID_HOME=~/Android/Sdk
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

**ZIP download:** workspace clean hai (~5 MB) — download karke directly khol sakte ho.

## 🔑 OTA update — no Firebase needed (GitHub Releases)

1. Bump `versionCode`/`versionName` in `app/build.gradle.kts` **aur** `update.json`
2. `git tag v1.1 && git push origin v1.1`
3. Workflow `.github/workflows/release.yml` APK build karke GitHub Release banata hai
4. `update.json` ka stable URL (`.../releases/latest/download/app-debug.apk`) hamesha latest APK deta hai — in-app "Check for update" usi ko read karta hai
