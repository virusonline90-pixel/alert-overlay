# Alert Overlay (Android)

**Languages:** [Português (Brasil)](README.md) · **English** · [Español](README.es.md)

A **universal** native Android app (Kotlin, Views + Material 3, MVVM, DataStore,
Coroutines) that shows up to **3 simultaneous floating windows**
(`SYSTEM_ALERT_WINDOW`) over other apps, each with its own **URL** (http/https)
and alert style defined by the user. There is no built-in default URL. It
includes a generic **Game Mode** (compatible with any game, with no
title-specific exclusivity) and a **capture diagnostic** based on
`MediaProjection`.

### What is new in 2.7.8
- **2.7.8 (Ocean Gaming):** new deep-blue palette with cyan `#18C8FF` and violet `#9B5CFF`; 22dp cards with a blue outline, pill buttons without uppercase, gradient bars and panels. Home gained a hero panel with title, subtitle and the status card inside it, plus a "Quick controls" section with the action grid and shortcuts. New texts in all three languages. No functional changes.

### What is new in 2.7.7
- **2.7.7 (Gaming HUD):** new look across the app — near-black `#05070D` background, neon cyan `#00F0FF` as primary, green `#39FF14` as accent, rounded cards (20dp) with a 1dp cyan outline, pill buttons with uppercase bold labels and letter spacing. Home gained a HUD-style header (`// ALERT OVERLAY`) and the status banner became a rounded HUD panel; the banner text colour follows the state (green live, amber hidden, blue-grey inactive). The Game tab gained the `// GAME MODE / OVERLAY CONTROL` header. The launcher icon moved to cyan/green and the login screen now shows the Twitch icon on the sign-in button. No functional changes.

### What is new in 2.7.6
- **2.7.6 (Retro Arcade):** new visual identity across the app — neutral dark base with coral `#FF6B6B`, yellow `#FFD23F` and blue `#38BDF8`, square corners and 2dp outlines on cards and buttons. Home is reorganized: a large **status banner** at the top (colour follows the state: blue live, orange hidden, grey inactive), a **2×2 action grid** (enable overlay, test alert, hide, reload), the last alert card and shortcuts to Game and Diagnostics. The side menu stays, with a readable highlighted current item, and the launcher icon follows the new palette. No functional changes.

### What is new in 2.7.5
- **2.7.5 (side menu + glass):** navigation moved to a **side menu** opened from the icon at the top, with a header, icons and the current tab highlighted; back closes the menu. Cards on all five tabs got a **glass** surface (translucent fill over an opaque base, cyan outline, 24dp corners), keeping the neon palette and 22/14/16sp typography. The duplicated Home title is gone (the toolbar already shows the name) and inner spacing stays at 24dp. All five tabs keep the same content.

### What is new in 2.7.4
- **2.7.4 (Neon redesign):** new visual identity across the app — neon palette (cyan `#22D3EE` as primary, magenta `#E879F9` as accent), 28dp card corners, pill buttons, larger typography (titles 22sp, body 16sp, labels 14sp) and uniform 24dp inner spacing on all five tabs. Home now highlights the status at the top, the launcher icon matches the new palette, and the `colorOnSecondary`/tonal button contrast issues were fixed. No functional changes.

### What is new in 2.7.3
- **2.7.3 (Ocean Redesign theme):** new ocean-blue palette applied across the app and launcher icon (background `#061321`, surfaces `#0B2035`/`#123451`, primary `#087CCB`, accent `#20D7E8`); light status/navigation bar icons and `bg_list_item`/`bg_preview` using the shared color tokens. No functional changes.

### What is new in 2.7.2
- **2.7.2 (Twitch live diagnostics):** while streaming, the status line also shows what the Twitch API sees: `Twitch: live · N viewers` or `Twitch has not detected the live yet` (refreshed every 15 s via `/helix/streams`). `RtmpsTunnel` logs to Logcat (tag `RtmpsTunnel`) how many bytes were forwarded every 5 s, to confirm data is leaving the tunnel.

### What is new in 2.7.1
- **2.7.1 (timer and video):** the live timer now stores its start time in the stream controller, so it keeps counting if the app screen is recreated/closed and reopened during the live. While live, the status line also shows the bitrate reported by the encoder (e.g. `2,500 kbps`) to help tell whether video is being sent; Logcat (tag `TwitchStreamService`) logs bitrate and sent/dropped video frames. In landscape the capture is no longer rotated/stretched (camera orientation fixed at 0, as RootEncoder recommends for `ScreenSource`).

### What is new in 2.7.0
- **2.7.0 (RTMPS streaming reworked):** a new `RtmpsTunnel` makes RootEncoder speak plain RTMP with `127.0.0.1` and relays the bytes over a TLS connection to Twitch, fixing the `checkServerTrusted` error caused by per-domain network configuration. The ingest probe tests RTMPS and RTMP before capture, with specific messages for DNS, blocked port, TLS and mid-stream drops. 60 fps now uses a 50% higher bitrate (up to 6 Mbps), and the System tab shows `NSC ok` next to the version. Full guide in [`PASSO_A_PASSO_TWITCH.md`](PASSO_A_PASSO_TWITCH.md).

### What is new in 2.6.9
- **2.6.9 (ingest probe):** before starting screen capture, the app tests DNS, TCP and TLS against Twitch ingest servers and picks the first one that responds; if none responds, the screen shows the reason (DNS, blocked port or TLS) instead of staying on “Connecting”. On Android 14+ the app no longer recreates the capture to try another ingest; below that the fallback remains. New `TwitchIngestProbe.kt` and new messages in PT/EN/ES.

### What is new in 2.6.8
- **2.6.8 (stream diagnostics):** streaming to Twitch now writes diagnostic steps to Logcat (encoder preparation, connection start, ingest failure/fallback, disconnect and authentication error) to make device troubleshooting easier. ProGuard rules were also updated to preserve RootEncoder in release builds.

### What is new in 2.6.7
- **2.6.7 (more live options):** the **Stream to Twitch** card now has more settings: frame rate **30/60 fps** (60 fps available at 720p/1080p; 480p stays at 30 fps), audio quality (**96/128/160 kbps**), a countdown before starting (**off, 3 s, 5 s or 10 s**), a **keep the screen on while streaming** option and a live elapsed-time counter in the status. Preferences are saved on the device.

### What is new in 2.6.6
- **2.6.6 (streaming stability):** a partial `WakeLock` and a high-performance `WifiLock` are held while the live is active and released on stop/failure, so Android does not suspend the CPU or network with the screen off/in the background. Codecs are explicitly set to **H.264 + AAC** before `prepare`, keeping a keyframe every **2 s**, 30 fps, 44.1 kHz/128 kbps audio and the existing 480p/720p/1080p bitrates.

### What is new in 2.6.5
- **2.6.5 (official ingest + connection timeout):** endpoints switched to the ones published by Twitch: global RTMPS `rtmps://ingest.global-contribute.live-video.net:443/app/` and São Paulo RTMP fallback `rtmp://sae10.contribute.live-video.net:1935/app/`. Each attempt has a **30 s** timeout (cancelled on connect, failure or stop); if RootEncoder stays stuck on “Connecting”, the app moves to the fallback and shows an error if needed. The status shows the protocol in use (`Connecting to Twitch (RTMPS/RTMP)…`). Fix from `alert-overlay-twitch-fix.zip`, with the new messages translated in all 3 languages.

### What is new in 2.6.4
- **2.6.4 (“Stopped” after starting):** RootEncoder's `onDisconnect` could fire during connection/retry and reset the status to `IDLE` (“Stopped.”), hiding the error and ending the service before the fallback. `onDisconnect` is now ignored while the connection is `PREPARING` or a failure/retry is in progress (`failureInProgress`/`retryingEndpoint`), so the error or ingest switch shows correctly.

### What is new in 2.6.3
- **2.6.3 (RTMPS connection):** if the RTMPS ingest (`rtmps://live-api-s.twitch.tv:443/app/`) fails to connect, the app automatically tries the legacy ingest (`rtmp://live.twitch.tv/app/`) with the same capture session; if both fail, the status screen shows both reasons. **Stop stream** and cancellation keep working during the retry.

### What is new in 2.6.2
- **2.6.2 (streaming fix):** capture sources (`ScreenSource` and audio) are now created in the `GenericStream` constructor, before `prepareVideo`/`prepareAudio`. Previously, swapping sources after `prepare` left screen capture and audio uninitialized (width/height 0), so the live stream never started. Upload now uses Twitch's official RTMPS ingest (`rtmps://live-api-s.twitch.tv:443/app/`), keeping the stream key encrypted in transit.

### What is new in 2.6.1
- **2.6.1:** security adjustments.
- **2.6.0:** mandatory sign-in with a Twitch account through **Supabase Auth** (OAuth 2.0 + PKCE) and per-user profiles in Supabase. The session and tokens stay outside backups/exports. With the account connected, the app fetches the **stream key automatically** from the Twitch Helix API (scope `channel:read:stream_key`) — no need to paste the key; manual entry still works. Backend setup in [`AUTH_SETUP.md`](AUTH_SETUP.md).
- **2.4.0:** built-in Twitch streaming over RTMP in the System tab (screen capture with `MediaProjection` + RootEncoder encoder), with 480p/720p/1080p quality and audio (microphone, internal or both). The stream key stays only on this device and is not included in backups/exports.
- **2.3.0:** Game Mode no longer has a master switch. Safe placement, show only during alerts, passive mode, reduced animations, hide controls and minimum duration are now independent options; enable only the ones you want.
- **2.2.5 fix:** the widget now uses the window's usable width and height (proportional zoom), the 34 px controls strip is removed in Game Mode, and the 10%-200% alert scale is applied to the content without cropping at normal size.
- **2.2.4 fix:** alerts and images now fill the whole window (width and height) instead of being cropped; image/QR pages are fitted to the window keeping their aspect ratio.
- **2.2.3 fix:** image URLs (e.g. a QR code) now show in Game Mode: image/QR URLs stay visible automatically, redirects to another host (CDN) are followed inside the window instead of opening the browser, and the image reloads when the window becomes visible again.
- **2.2.2 fix:** static content windows (e.g. a donation QR code) can stay visible in Game Mode even with “Show overlay only during alerts” on. Enable “Keep visible in Game Mode” in the Windows tab.
- **2.2.1 fix:** in Game Mode the alert is no longer shortened; the configured duration prevails and the in-game duration acts as a floor.
- **Native card for real donations** (optional, per window): uses the same card as the test instead of the widget visual; the WebView stays loaded to detect donations.
- **Voice reading (TTS)** of the message, with volume, character limit and a blocked-word list.
- **Amount tiers** (small/medium/large) with their own duration, alert size and sound; unreadable amounts use the small tier.
- **Import/export settings** as JSON, validated before applying and with no passwords/tokens.
- **Mandatory update** with a 2-day warning before blocking, release notes in the dialog and mandatory SHA-256 verification.
- **Twitch sign-in (Supabase Auth)**: mandatory start screen with **Sign in with Twitch** (official OAuth + PKCE); Supabase profiles; session and tokens protected; **Sign out** button on the account card.
- **Automatic stream key**: with the account connected, the app fetches the key from the Helix API (`GET /helix/streams/key`) and fills the field; **Fetch stream key from account** button and fetch before starting a stream. The `channel:read:stream_key` scope is requested at sign-in.
- **Built-in Twitch streaming (RTMP)**: System tab → **Stream to Twitch** card. Captures the device screen (including the overlay) with `MediaProjection` and sends it to `rtmps://ingest.global-contribute.live-video.net:443/app/<stream key> (RTMPS/TLS; fallback `rtmp://sae10.contribute.live-video.net:1935/app/`)`, with no need for the Twitch app. Quality 480p/720p/1080p and audio (microphone, internal or both; internal requires Android 10+). The stream key stays in private preferences and is **not** included in backups/exports.
- **Gradle 8.9 wrapper** included in the project, so `./gradlew assembleDebug` works.

- **Package:** `gg.alertoverlay.app` (version 2.7.8 / versionCode 38; new package,
  install it as a new app — it does not update over the old `gg.livepix.overlay`)
- **minSdk:** 26 (Android 8) · **targetSdk / compileSdk:** 34 / 35
- **URL:** set by the user for each window (**Windows** tab); the app ships with no default URL
- **Download the ready-made APK (no build required):**
  [GitHub Releases — AlertOverlay-debug.apk](https://github.com/virusonline90-pixel/alert-overlay/releases/latest)
  (local build: `AlertOverlay-debug.apk`; SHA-256 `fec1b526f9c32fc7e028d36f78cf1f1525f739a423915631f15f28a5329e472a`)

> Also read [`LIMITACOES.md`](LIMITACOES.md) and [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md)
> (currently in Portuguese). In short: the APK was compiled and structurally
> verified in this environment, but **it could not be run on a physical device**
> during development. Compatibility with the official Twitch app **has not been
> proven** and depends on a stream test performed by you (guide below).

---

## 1. Implemented features

### Multiple windows and custom URL
- Up to **3 simultaneous windows** (each one is its own WebView), with
  **independent URL, name, size, position, opacity, border and alert style**
  (saved per window in DataStore).
- In the **Windows** tab: chips to select the active window, **Add window** /
  **Remove window** buttons, and a **Window URL (http/https)** field with
  **Apply URL and reload**. The URL is validated (`http://` or `https://` with a
  host); when it changes, the window reloads the new page.
- Each window has its own compact control bar (drag, reload, close) and can be
  closed individually; closing the last one stops the service. The notification
  and the Home screen show the consolidated state.
- The native test alert is displayed in the **selected window** on the Windows tab.
- Cleartext HTTP is enabled (`usesCleartextTraffic=true`) to accept http:// URLs
  chosen by the user; HTTPS is still recommended.

### Widget (transparent WebView)
- **Important:** the official LivePix widget template (`notification` type) only
  draws the card when an alert arrives. Between alerts the window stays
  transparent/empty; this is the widget's normal behavior, not a failure. Use
  **Test alert** to confirm that the window is working.
- The LivePix widget card is **600×130 CSS px**. That is why the window starts at
  **600×172 dp** (the whole card fits in landscape). `dom_observer.js` only
  applies LivePix-specific adjustments (`#app` and `fit` on the
  `.livepix--widget--animation-container` container) when the host is
  `livepix.gg`; on other URLs the script only tries to make the background
  transparent and observe alerts.
- On connection, the message "Connected — waiting for alerts" appears for 8 s.
- No address bar, tabs, zoom or browser controls; transparent background;
  JavaScript/DOM storage enabled; audio allowed without a user gesture
  (`mediaPlaybackRequiresUserGesture = false`); `allowFileAccess = false`.
- Navigation is restricted to the configured URL's host and its subdomains
  (ignoring `www.`); any other link is blocked inside the overlay and opened in
  the external browser. The JS bridge only receives events from pages within
  the configured domain.
- SSL errors are **not** ignored (the handler cancels the connection).
- Load error handling (network/HTTP/SSL/renderer errors) with a message in the
  window and **automatic reconnection with backoff** (2 s, 4 s, 8 s, 16 s, 32 s,
  60 s) plus a countdown in the notification and on the Home screen.
- Best-effort script injection in `assets/dom_observer.js`:
  1. tries to make the document background transparent;
  2. observes DOM insertions to **detect** alerts displayed by the widget and
     feed the app's queue/history. It does not forge or replace real alerts.
- No personal data is collected; alert history and captures stay only in the
  app's private storage (`filesDir`).

### Floating window (`WindowManager`)
- `TYPE_APPLICATION_OVERLAY` with:
  - `FLAG_NOT_FOCUSABLE` — never steals focus/keyboard from the game;
  - `FLAG_NOT_TOUCH_MODAL` — touches outside the window go to the layer below;
  - `FLAG_HARDWARE_ACCELERATED`.
- Customization: width, height, opacity, rounded corners, border, margin,
  position lock, show/hide controls, show/hide window and close overlay.
- The window is **interactive by default** (drag, buttons and the resize handle
  work). Drag by the top bar; resize with the handle in the bottom-right corner
  (respecting minimum/maximum size and margins). Position and size are saved
  automatically (DataStore) and restored when reopening.
- Coordinate positioning (X/Y in pixels) and restoration of the default position.

### Alerts
- FIFO queue with a configurable limit, a **clear queue** button, and persisted
  history (max. 100 by default) with a **clear history** button.
- **Test alert** button: displays a native test card inside the overlay (labeled
  "TEST ALERT"; it is **not** a real LivePix alert).
- Style configurable **per window** (font, **separate message size**, colors,
  background, opacity, padding, spacing, corners, show name/amount/message,
  display time, enter/exit animation, sound and volume) applied to the **native
  test/preview alerts** and to the scale of that window's real alert. The Alerts
  tab always edits the window selected on the Windows tab.
- The **"Alert size"** control (Alerts tab, **10%–200%**) scales the whole card
  (text, spacing, padding, corners) without changing the window size or the
  control bar. On the native test/preview card the scale is exact; on real
  alerts the app measures the WebView with a minimum width of 600 CSS px (the
  widget's native card), centers it and scales the WebView itself (browser-style
  visual zoom), which captures everything the widget draws — including iframe
  content. At 100% the alert fills the window width without side clipping, even
  in windows smaller than 600 dp; below 100% there are transparent margins on
  the sides. Above 100% the alert may exceed the window bounds and be clipped;
  resize the window if you want to see it larger.
- The **"Message size"** control (Alerts tab, **10%–200%**) changes only the
  message text, without changing the window size or the name/amount. On test
  alerts it acts on the native card; on real alerts it injects CSS into the
  widget (best-effort) to shrink/enlarge the message text. The appearance and
  audio of **real** alerts are defined by the LivePix widget itself — the app
  cannot restyle its internal content (see `LIMITACOES.md`).

### Game Mode (generic, for any game)
- Game Mode is a global setting (it does not change each window's
  size/position/style): when enabled, all windows use safe-corner positioning,
  passive mode, reduced animations and the in-game alert duration. The
  **Windows** tab still edits the selected window.
- It works with any game: there is no package detection, presets or references
  exclusive to a specific title. The user configures the preferred corner and
  which generic control regions (minimap/top-left, action buttons/bottom-right,
  joystick/bottom-left, top HUD strip) should be avoided.
- "Show only during alerts": the window collapses (1×1 px, invisible, not
  touchable, WebView stays loaded) and appears only when there is an alert.
- Passive mode (`FLAG_NOT_TOUCHABLE`) in game: touches pass through the window
  to the game; in this state the controls are hidden and control is done through
  the app or the notification.
- Safe positioning: the app tries the preferred corner and, if it collides with
  an active blocked region, picks the next free corner (`SafeAreaManager`).
- Separate in-game alert duration and an option to reduce animations to save
  CPU/GPU.

### In-app mandatory update
- On launch (or when returning to the app after 1 h), the app checks the latest
  public GitHub release (`releases/latest`) over HTTPS. If a newer version than
  the installed one exists, it shows a **non-cancelable** mandatory update
  dialog, blocking use of the app.
- The APK is **downloaded inside the app itself** (with a progress bar and
  SHA-256 verification when the release provides the digest) and saved to the
  private cache. The app never opens GitHub or the browser to update.
- If Android does not yet allow "install unknown apps" for Alert Overlay, the
  dialog explains it and offers the permission shortcut; on return, the system
  installer opens automatically. Final confirmation is done on the standard
  Android screen (an action required by the system).
- Without internet or if the API fails, the app opens normally and tries again
  later; the check does not interfere with offline use.

### Capture and Twitch diagnostic
- `CaptureDiagnosticService` (FGS `mediaProjection`, explicit consent via
  `createScreenCaptureIntent` on every test):
  1. hides the overlay and captures frame A;
  2. shows the overlay and captures frame B;
  3. compares pixels inside the overlay area vs. outside it.
- The result is saved to `filesDir/captures/` (PNGs + `.txt` report) and shown
  on the **System** screen, with a copy-report button.
- The test answers **only** whether Android's own screen projection includes the
  `SYSTEM_ALERT_WINDOW` window. It **does not** access or evaluate the Twitch
  app.
- **RTMP streaming (`TwitchStreamService`)**: FGS `mediaProjection|microphone`,
  `GenericStream` encoder (RootEncoder) + `ScreenSource` + `MixAudioSource`.
  Uses the stream key entered by the user and reports the state (preparing, live,
  error) on the System screen and in the notification. Capture requires Android
  consent per session; apps with `FLAG_SECURE`/DRM appear black.

### App languages
- Interface available in **Portuguese (Brazil)** (default), **English** and
  **Spanish**, with a **Follow system** option in **System → App language**.
  The choice is persisted and applied immediately (the Activity is recreated),
  without restarting the app.
- All visible app text comes from Android resources (`res/values`,
  `res/values-en`, `res/values-es`): tabs, screens, buttons, tips, toasts,
  dialogs, notification states, widget loading/SSL/network errors, capture
  diagnostic report and verdicts, and the mandatory update dialog.
- The bottom navigation, default window names ("Janela 1" / "Window 1" /
  "Ventana 1") and Game Mode area labels are also translated; custom window
  names are preserved. Translation applies to the app interface, not to the
  content loaded from each site/URL. `locales_config.xml` declares pt-BR, en and
  es for the Android 13+ per-app language picker.

### Interface
- Dark theme with purple/blue accents, Material 3, rounded corners, bottom
  navigation with 5 screens: **Home**, **Windows**, **Alerts**, **Game**,
  **System**.
- Window bar: drag `⠿`, **move mode `✥`** (small button that enables a drag layer
  over the whole window, so you can reposition it from any point), reload `⟳`
  and close `✕`.
- Home screen: overlay status, widget/connection state, active mode
  (Normal/Game) and passive state, enable/disable, show/hide, reload, test alert
  and a shortcut to Game Mode.
- System screen: permissions (overlay, notifications, battery optimization),
  auto-start on boot, capture diagnostic, Twitch installed status, app
  information and resource-saving tips.

---

## 2. Architecture

```
app/src/main/java/gg/alertoverlay/app/
  AlertOverlayApp.kt            Application (initializes DataStore/AlertCenter)
  MainActivity.kt               Single Activity + BottomNavigationView
  BootReceiver.kt               Optional auto-start (BOOT_COMPLETED)
  storage/
    AppSettings.kt              Models + manual JSON (org.json); windows, URL and per-window styles
    SettingsRepository.kt       DataStore Preferences (versioned JSON document)
  overlay/
    OverlayController.kt        State StateFlow + OverlayCommands (Intents)
    OverlayService.kt           specialUse FGS; orchestrates up to 3 windows, URLs, queue, notification
    OverlayWindowManager.kt     Per-window WindowManager, flags, layout, drag/resize
  web/
    WidgetWebView.kt            Transparent per-window WebView, configurable URL + reconnect backoff
    WidgetWebClient.kt          Configured-host restriction, errors, script injection
    AlertJsBridge.kt            @JavascriptInterface -> AlertEvent (sanitized)
  alerts/
    AlertEvent.kt / AlertCenter.kt  Model, persisted history, queue, presenter
    AlertPresenter.kt           Sequential display, animations, reveal/hide in Game Mode
    AlertCardFactory.kt         Native card (test/preview)
    AlertSound.kt               Short test sound (SoundPool + res/raw/alert_preview.wav)
  gaming/
    SafeAreaManager.kt          Safe corner / generic blocked regions
  capture/
    CaptureDiagnosticService.kt mediaProjection FGS + ImageReader + VirtualDisplay
    CaptureAnalyzer.kt          Per-region frame diff
    CaptureReport.kt            Report/verdict
  ui/
    MainViewModel.kt            MVVM (StateFlows derived from DataStore/Controller)
    HomeFragment.kt / WindowSettingsFragment.kt / AlertSettingsFragment.kt
    GamingModeFragment.kt / SystemFragment.kt / AlertHistoryAdapter.kt
  util/
    Ui.kt (dp/px, screen size) / Permissions.kt / WindowGeometry.kt (on-screen clamp)
    Localization.kt             saved language (AppCompat), localized context and default window names
app/src/main/assets/dom_observer.js
app/src/main/res/              layouts, Material 3 theme, vector icons, menu
app/src/main/res/values*/       strings.xml in pt (default), en and es; locales_config.xml (pt-BR, en, es)
```

- Kotlin + AndroidX + Material 3 + ConstraintLayout + RecyclerView +
  Lifecycle/ViewModel + DataStore Preferences + Coroutines. No unnecessary
  libraries.
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `SYSTEM_ALERT_WINDOW`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`,
  `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `POST_NOTIFICATIONS`,
  `RECEIVE_BOOT_COMPLETED`. It does not use root, ADB, accessibility, location,
  camera, microphone or contacts.

---

## 3. How to build

> The Gradle 8.9 wrapper is already included (`gradlew`, `gradlew.bat` and `gradle/wrapper/`).

### Option A — Android Studio (recommended)
1. Open the `LivePixOverlay` folder in Android Studio (Ladybug/2024.2+; AGP
   8.7.3, Kotlin 2.0.21, Gradle 8.9 via wrapper).
2. Accept the Android SDK 35 / build-tools download.
3. `Build > Build Bundle(s)/APK(s) > Build APK(s)` or `./gradlew assembleDebug`
   (on Windows `gradlew.bat assembleDebug`).
4. The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Option B — Manual script in Termux (how the delivered APK was generated)
The development environment was an Infinix X6531 (Android 14, arm64) with
Termux, without an x86_64 Android SDK. The script uses Termux's native tools:

```bash
pkg install openjdk-17 gradle kotlin aapt2 d8 apksigner zip unzip python
mkdir -p ~/sdk && cd ~/sdk
curl -L -o platform-35.zip https://dl.google.com/android/repository/platform-35_r02.zip
unzip -q platform-35.zip -d .
cd ~/LivePixOverlay
./scripts/build-apk.sh            # generates AlertOverlay-debug.apk
# Optional variables: ANDROID_JAR=... KOTLIN_LIB=...
```
The script: resolves the Android dependencies through Gradle (`tools/deps`, a
helper project that downloads AARs/JARs from Google Maven/Maven Central),
compiles resources with `aapt2` (including AAR resources), compiles `R.java` and
the Kotlin code, generates the DEX with `d8`, packages it and signs it with
`apksigner` using its own debug keystore (`debug.keystore`, password `android`,
alias `androiddebugkey`).

For sign-in and the automatic stream key to work, configure the Supabase backend
and the Twitch Developer app as described in [`AUTH_SETUP.md`](AUTH_SETUP.md) and
set `SUPABASE_URL`, `SUPABASE_ANON_KEY` and `TWITCH_CLIENT_ID` before building (the
script generates `BuildConfig.java` with these values). Without them the APK still
builds but opens the "server not configured" screen and does not fetch the stream
key.

---

## 4. Installation and first use

1. Copy the APK to the device and install it (allow "install unknown apps" for
   the file manager). Requires Android 8.0+.
2. Open **Alert Overlay** (install it as a new app; the package changed to
   `gg.alertoverlay.app`). On the start screen, tap **Sign in with Twitch** and
   authorize on Twitch's official page; the app only opens after validating the
   session (see [`AUTH_SETUP.md`](AUTH_SETUP.md)).
3. **System** tab → **Grant overlay** (Android opens "Display over other apps" →
   allow it). Also grant notifications (Android 13+). Optional: disable battery
   optimization for the app and enable "Start overlay when the device boots".
4. **Home** tab → **Enable overlay**. The persistent "Alert Overlay — Active"
   notification appears; the floating window loads the URL you set on the
   **Windows** tab. With no URL set, it shows a message asking you to configure
   the address.
5. **Windows** tab: choose the window in the chips, edit the **URL** (any
   http/https), add up to 3 windows and adjust each one's size/position/
   appearance. Tap **Test alert** on the **Home** or **Alerts** tab to confirm
   that the selected window and the test card appear.
6. To play: **Game** tab → enable **Game Mode**, choose the preferred corner and
   the control regions to avoid. It works with any game. Start the game and, if
   you are streaming, start the stream in the official Twitch app.

---

## 5. Twitch streaming

Alert Overlay streams the screen to Twitch itself over RTMP, without relying on the
official Twitch app.

1. Sign in with your Twitch account on the app's start screen (mandatory).
2. Open **System** → **Stream to Twitch** card.
3. The **stream key** is fetched automatically from the connected account (Twitch
   Helix API, scope `channel:read:stream_key`) and filled in; the **Fetch stream key
   from account** button repeats the fetch whenever you want. If the field is empty
   when you tap **Start stream**, the app fetches the key before connecting.
   * Manual alternative: paste the stream key (Twitch → Creator Dashboard →
     Settings → Stream). Either way it is stored only on this device (private
     preferences) and is not included in backups/exports.
4. Choose the **quality** (480p/720p/1080p) and the **audio** (microphone, internal
   or both). Internal/mixed audio requires Android 10+; on older versions the app
   warns and uses the microphone.
5. Tap **Start stream**, accept Android's screen capture and the microphone
   permission. The button becomes **Stop stream** and the notification shows the
   state.
6. Open your live on another device to check.

Limitations: the Twitch token lasts about 4 h; if it expires, sign out and sign in
again to fetch a new stream key (an already saved key keeps working). The
`channel:read:stream_key` scope must be authorized at sign-in. Apps/games with
`FLAG_SECURE` or DRM appear black on the stream; Android asks for capture consent
on every session; the microphone is required when audio is on. The capture
diagnostic remains available to check whether the overlay is part of the system
projection.

## 6. Tests performed

See [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md) (in Portuguese). In short:
- Full compilation validated (aapt2 compile/link, javac, kotlinc, d8,
  apksigner).
- `aapt2 dump badging` and `apksigner verify` run on the final APK.
- Device tests (launch, widget, Game Mode, Twitch streaming) **could not be
  executed** in this environment and are described as a manual validation guide
  in the report.

## 7. Open source and contributing
- **MIT** license (see [`LICENSE`](LICENSE)) — use, modify, distribute and
  contribute freely, keeping the copyright notice.
- Contribution guide in [`CONTRIBUTING.md`](CONTRIBUTING.md).
- The `.github/workflows/android.yml` workflow builds the debug APK on GitHub
  Actions on every push/PR to `main`.
- To publish on GitHub:
  ```bash
  git init -b main
  git add .
  git commit -m "Initial commit: Alert Overlay"
  git remote add origin https://github.com/YOUR_USERNAME/alert-overlay.git
  git push -u origin main
  ```
- **Never** commit `debug.keystore`, `*.jks`, `*.apk`, `local.properties`,
  `build/` or `tools/deps/out/` — `.gitignore` already excludes them. For
  releases, generate your own keystore and keep it outside the repository.

## 8. Privacy and security

- Security adjustments were applied to the app and the backend; details are not disclosed.
- No data collection, no analytics, no root/ADB/accessibility.
- Alert history and diagnostic captures stay in the app's `filesDir`.
- **Account:** sign-in uses Supabase Auth with the Twitch provider; your password never goes through the app. Session and tokens stay outside backups/exports and are deleted on sign-out.
- **Stream key:** never included in backups/exports or logs.
- **Import/export:** the settings JSON does not include passwords, session, tokens or stream key.
