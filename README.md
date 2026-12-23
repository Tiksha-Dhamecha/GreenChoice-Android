# 🌿 GreenChoice – AI-Powered Sustainable Shopping Assistant

> **GreenChoice** helps you shop consciously — inspect products right inside shopping apps via an on-screen floating assistant or Android Share, compare sustainable options on screen, chat with GreenChoice AI, and revisit your saved scans offline.

---

## ✨ Features

| Feature | Status | Details |
|---|---|---|
| 🏠 **Home** | ✅ Implemented | Quick actions (`Ask GreenChoice`, `Scan History`), Floating Assistant activation & permission status, and `Recent scans` (latest 3 saved scans) |
| ✨ **Ask GreenChoice** | ✅ Implemented | Multi-turn sustainability chat via `POST /chat` (general Ask and saved-product `"Ask about this product"` context), slow-server notice, cancellation, and retry |
| 🕒 **History** | ✅ Implemented | Offline Room-backed history (`Home · Ask · History · Settings`), newest first, with retailer & grade badges |
| 🔍 **Product Details** | ✅ Implemented | Local Room lookup by scan ID: score out of 10, grade, materials (`"Material not identified."` fallback), explanation, metadata, `"Ask about this product"`, and `"Remove from history"` |
| ⚙️ **Settings** | ✅ Implemented | Floating Assistant toggle & permission row, `"Clear scan history"` confirmation, profile & preference controls |
| 🌿 **Floating Shopping Assistant** | ✅ Implemented | Draggable `56dp` Deep Emerald FAB over Amazon, Flipkart, Myntra, Meesho (and Chrome for testing) with in-place 4-screen panel navigation (`Menu`, `Analysis Result`, `Why This Grade`, `Product Comparison`) |
| 📊 **Why This Grade Breakdown** | ✅ Implemented | Weighted factor progress bars (`Materials` 50%, `Lifespan & reuse` 25%, `End of life` 20%, `Evidence in listing` 5%), per-item CO₂ & water estimates, and expandable details |
| 📸 **On-Screen Capture & OCR** | ✅ Implemented | Explicit-consent `MediaProjection` capture + ML Kit on-device text recognition (`ScreenCaptureService` + `CaptureConsentActivity`) |
| 🏆 **Multi-Product Screen Ranking** | ✅ Implemented | Scroll-based comparison (`BestOnScreenClient`) with live on-screen bounding-box highlight for the greenest pick |
| 📤 **Android Share Analysis** | ✅ Implemented | `ShareReceiverActivity` handles `ACTION_SEND` (`text/plain`) product shares, analyses them, and saves identifiable results to Room |

> **Note:** Render deployment of the `/chat` Flask route and physical-device end-to-end testing remain separate verification steps; unit tests verify HTTP contracts and Room behaviour locally with mocked responses.

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin `2.0.21` |
| **UI Framework** | Jetpack Compose (`compose-bom 2024.10.01`, Material 3) |
| **Local Storage** | AndroidX Room `2.6.1` (KSP `2.0.21-1.0.28`) |
| **On-Device OCR** | Google ML Kit Text Recognition (`com.google.mlkit:text-recognition:16.0.1`) |
| **Networking** | `HttpURLConnection` + `org.json` (`BackendClient`, `BestOnScreenClient`, `ChatClient`) |
| **State & Lifecycle** | `AskChatViewModel` + `StateFlow` / `Flow` + `SharedPreferences` (`ServiceStateManager`) |
| **Overlay & Capture** | `WindowManager` (`TYPE_APPLICATION_OVERLAY`), bundled `Inter` font & vector drawables (`OverlayUiComponents`), `MediaProjection`, Foreground Services |
| **Build System** | Gradle `8.11.1` (AGP `8.8.2`, Kotlin DSL) |
| **Android SDK** | `compileSdk 36` · `minSdk 26` · `targetSdk 36` · `buildToolsVersion 36.0.0` |
| **JDK** | Java `17` |
| **Unit Tests** | JUnit 4 · Robolectric `4.14.1` · AndroidX Test Core · `kotlinx-coroutines-test` |

---

## 📂 Project Structure

```
GreenChoice-Android/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── debug/
│       │   └── AndroidManifest.xml                  # Debug cleartext traffic flag
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/greenchoice/app/
│       │   │   ├── MainActivity.kt
│       │   │   ├── capture/
│       │   │   │   ├── CaptureConsentActivity.kt    # System MediaProjection consent prompt
│       │   │   │   └── ScreenCaptureService.kt      # One-shot / scroll capture + ML Kit OCR
│       │   │   ├── data/
│       │   │   │   ├── ProductIdentityExtractor.kt  # Retailer/URL/variant ID extraction
│       │   │   │   ├── ScanConverters.kt            # Room TypeConverters (List<String>)
│       │   │   │   ├── ScanHistoryDao.kt            # Room DAO queries & mutations
│       │   │   │   ├── ScanHistoryDatabase.kt       # App-scoped Room singleton
│       │   │   │   ├── ScanHistoryEntity.kt         # scan_history table entity
│       │   │   │   └── ScanHistoryRepository.kt     # Transactional upsert, retry, delete
│       │   │   ├── model/
│       │   │   │   └── ProductItem.kt               # ChatMessage & suggested prompts
│       │   │   ├── network/
│       │   │   │   ├── BackendClient.kt             # POST /analyze and /analyze_text
│       │   │   │   ├── BestOnScreenClient.kt        # POST /best_on_screen & /best_across_screens
│       │   │   │   └── ChatClient.kt                # POST /chat with validation & error mapping
│       │   │   ├── service/
│       │   │   │   ├── FloatingAssistantService.kt  # Overlay button, state nav, highlights & save
│       │   │   │   └── OverlayUiComponents.kt       # Overlay colors, Inter fonts & screen builders
│       │   │   ├── share/
│       │   │   │   └── ShareReceiverActivity.kt     # ACTION_SEND text/plain share receiver
│       │   │   ├── ui/
│       │   │   │   ├── MainApp.kt                   # Root scaffold, tabs & detail routing
│       │   │   │   ├── components/
│       │   │   │   │   └── SavedScanCard.kt         # Shared scan row & empty-history card
│       │   │   │   ├── navigation/
│       │   │   │   │   └── NavigationState.kt       # NavTab (HOME, ASK, HISTORY, SETTINGS)
│       │   │   │   ├── screens/
│       │   │   │   │   ├── AskChatViewModel.kt      # Chat session state, cancel & retry
│       │   │   │   │   ├── AskScreen.kt             # General & saved-product AI chat UI
│       │   │   │   │   ├── HistoryScreen.kt         # Offline saved scans list
│       │   │   │   │   ├── HomeScreen.kt            # Assistant control, quick actions, recent 3
│       │   │   │   │   ├── ProductDetailScreen.kt   # Saved scan details, Ask & Remove actions
│       │   │   │   │   └── SettingsScreen.kt        # Assistant settings & Clear scan history
│       │   │   │   └── theme/
│       │   │   │       ├── Color.kt                 # Eco Tech Rich palette
│       │   │   │       └── Theme.kt                 # Material 3 color scheme
│       │   │   └── util/
│       │   │       ├── NotificationHelper.kt        # Foreground assistant notification
│       │   │       ├── OverlayPermissionHelper.kt   # SYSTEM_ALERT_WINDOW helpers
│       │   │       ├── ScanFormatters.kt            # Score, grade & timestamp formatting
│       │   │       └── ServiceStateManager.kt       # SharedPreferences assistant state
│       │   ├── assets/fonts/
│       │   │   ├── Inter.ttf                        # Bundled SIL OFL variable sans-serif font
│       │   │   └── OFL.txt
│       │   └── res/
│       │       ├── drawable/                        # Overlay vector icons (ic_gc_*.xml)
│       │       └── values/
│       │           ├── strings.xml
│       │           └── themes.xml
│       └── test/java/com/greenchoice/app/
│           ├── data/
│           │   ├── ProductIdentityExtractorTest.kt
│           │   └── ScanHistoryRepositoryTest.kt
│           ├── network/
│           │   └── ChatClientTest.kt
│           ├── service/
│           │   └── OverlayUiComponentsTest.kt
│           └── ui/screens/
│               └── AskChatViewModelTest.kt
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       └── gradle-wrapper.properties
├── preview/
│   └── index.html                                   # Static/interactive HTML UI prototype
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```

---

## 🎨 Design System

### Main App — Eco Tech Rich

| Token | Hex | Usage |
|---|---|---|
| **Deep Teal** | `#285C52` | Primary brand, buttons, headings, selected nav |
| **Deep Teal Dark** | `#1E463E` | Dark teal accent |
| **Dusty Blue** | `#8AA6B8` | Secondary accents, inactive nav |
| **Dusty Blue Tint** | `#DFE9EF` | Secondary tinted surfaces & badges |
| **Rich Mint** | `#B9D6C8` | Grade badges, positive indicators |
| **Rich Mint Tint** | `#E2EFE8` | Tinted action/score containers |
| **Ice Blue** | `#EAF0F4` | Main screen background |
| **Pure White** | `#FFFFFF` | Cards, bottom bar, input containers |
| **Dark Text** | `#24343A` | Primary text |
| **Secondary Text** | `#71818A` | Supporting text & metadata |
| **Border** | `#DCE5E9` | Subtle card borders |

### Floating Overlay — Emerald System (Inter Typography)

| Token | Hex | Usage |
|---|---|---|
| **Primary Emerald** | `#006B54` | Icons, CTA buttons, progress bar fill, grade `B` badge |
| **Deep Emerald** | `#005746` | Floating leaf FAB, chip/rank text, tracking banner |
| **Light Mint** | `#E7F7F1` | Score card, icon containers, material chips, rank tiles |
| **Mint Accent** | `#D6F2E6` | Score badge pill, check circle, chip border |
| **Primary / Secondary Text** | `#17211F` / `#52615E` | High-contrast body copy and supporting labels |
| **Dividers / Track** | `#E5EBE9` / `#DCE6E3` | Card borders, row dividers, progress track |

---

## ⚙️ Getting Started

### Prerequisites

| Requirement | Version |
|---|---|
| OS | Windows 11 |
| JDK | 17 |
| Android SDK | API 36 (platform + build-tools `36.0.0`) |
| ADB / Platform Tools | Latest |
| IDE | Any editor (Android Studio **not** required) |

### Environment Setup

```text
ANDROID_HOME = D:\Android\SDK
PATH += D:\Android\SDK\platform-tools
```

### Build (Debug APK)

```powershell
cd D:\GreenChoice-Android
.\gradlew.bat assembleDebug --offline
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Run Unit Tests

```powershell
cd D:\GreenChoice-Android
.\gradlew.bat testDebugUnitTest --offline
```

Unit test coverage (28 tests across 5 suites):
- `OverlayUiComponentsTest` — Floating overlay menu, analysis result chips/score card, factor breakdown & estimates, tied comparison rows, and grade badge colors.
- `ProductIdentityExtractorTest` — Amazon ASIN, Flipkart `pid`, short-link non-merging, package-to-retailer mapping.
- `ScanHistoryRepositoryTest` — Room ordering, latest-3 query, variant deduplication vs. title non-merging, retry idempotency, deletion.
- `ChatClientTest` — Local `ServerSocket` HTTP tests for `/chat` headers/payload limits, `"(assumed)"` preservation, `429`, `404`, HTML `502`, malformed JSON, and timeouts.
- `AskChatViewModelTest` — General & saved-product chat, follow-up history limits, retry without duplicate bubbles, product-switch cancellation, and Room timestamp immutability.

### Install to Device

```powershell
adb devices
adb install app\build\outputs\apk\debug\app-debug.apk
```

> ⚠️ Play Protect may display a warning when sideloading a debug APK that requests `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, and `PACKAGE_USAGE_STATS` without a launcher icon (`android:icon`) or Play Store release signing.

---

## 🌿 How the Core Flows Work

### 1. Floating Shopping Assistant & Screen Analysis
1. Grant **Draw Over Other Apps** (`SYSTEM_ALERT_WINDOW`) and optionally **Usage Access** (`PACKAGE_USAGE_STATS`) so the button auto-shows over supported apps (`Amazon`, `Flipkart`, `Myntra`, `Meesho`, and `Chrome` for testing).
2. Enable the assistant from **Home** or **Settings** (`FloatingAssistantService`).
3. Tap the floating button to open the in-place overlay menu:
   - **Analyse this product**: requests explicit `MediaProjection` consent (`CaptureConsentActivity`), grabs one non-blank frame, runs ML Kit OCR (`ScreenCaptureService`), posts text to `POST /analyze_text` (`BackendClient`), shows the Product Analysis Result view (score card, material chips, explanation, **Why this grade?** button), and saves identifiable scans to Room History (with **Retry save** if a local DB write fails).
   - **Why this grade?**: shows weighted sustainability factor progress bars, CO₂/water estimates per item, and expandable extra details (reusing the recent analysis when available or capturing once).
   - **Find sustainable product**: captures scrolled search-result screens (`ScreenCaptureService`), ranks products via `POST /best_across_screens` (`BestOnScreenClient`), tracks and highlights the top pick on screen, and displays the ranked comparison view (`N products compared` / tie count) without writing candidates to History.

### 2. Android Share Flow
- Sharing a product link/text (`ACTION_SEND`, `text/plain`) to GreenChoice opens `ShareReceiverActivity`, runs `POST /analyze_text`, extracts canonical retailer/URL/variant IDs via `ProductIdentityExtractor`, and saves identifiable scans to Room History.

### 3. Local Scan History & Ask GreenChoice
- Successful single-product scans are persisted locally in `greenchoice_history.db` (Room).
- **Home** shows the latest 3 scans; **History** lists all saved scans offline newest-first; **Product Details** opens any record offline without altering its scan timestamp and provides **Ask about this product** and **Remove from history**.
- **Ask GreenChoice** sends `POST /chat` via `ChatClient` using `BackendClient.BASE_URL` and `X-GC-Key`, either for general sustainability questions or grounded in a single selected Room record.

---

## 🔐 Permissions & Privacy

| Permission | Purpose |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the floating assistant button, panel, and winner highlight over shopping apps |
| `INTERNET` | Send `/analyze`, `/analyze_text`, `/best_on_screen`, `/best_across_screens`, and `/chat` requests to the Flask backend |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the user-enabled floating assistant alive with a persistent notification |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Run explicit user-approved screen capture for product OCR |
| `POST_NOTIFICATIONS` | Display active assistant / screen-capture notifications |
| `PACKAGE_USAGE_STATS` | Optional foreground-app detection so the floating button appears only over supported shopping apps |

Privacy safeguards enforced in code:
- **No background screen monitoring**: `MediaProjection` starts only after a user tap and system consent prompt; one-shot capture stops immediately after acquiring a frame.
- **Minimal local persistence**: Room stores only parsed product results (title, grade, numeric score, materials, explanation, confidence, scan time, and optional retailer/URL/variant ID) — never screenshots, raw OCR text, full Share payloads, or API keys.
- **No automatic service restart on boot**: No `BOOT_COMPLETED` receiver is registered.

---

## 🧪 Browser Prototype

An early interactive HTML UI prototype is kept at:

```text
preview/index.html
```

It is a static desktop browser mockup for visual reference and is not wired to the Room database, screen capture, or Flask backend.

---

<p align="center">
  Built with 🌿 by the GreenChoice team · Kotlin · Jetpack Compose · AndroidX Room · ML Kit
</p>
