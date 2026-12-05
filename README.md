# 🌿 GreenChoice – AI-Powered Sustainable Shopping Assistant

<p align="center">
  <img src="preview/assets/banner.png" alt="GreenChoice Banner" width="100%" />
</p>

> **GreenChoice** helps you shop consciously — scan products, discover greener alternatives, track your carbon impact, and get instant AI sustainability insights while browsing your favourite shopping apps.

---

## ✨ Features

| Feature | Status |
|---|---|
| 🏠 **Home screen** – Eco-Tech Rich dashboard with AI swap recommendations | ✅ Done |
| ✨ **Ask GreenChoice** – AI chat interface for sustainability advice | ✅ Done |
| 📊 **Impact dashboard** – Monthly CO₂ saved, bar charts, achievements | ✅ Done |
| ⚙️ **Settings** – Profile, preferences, notification toggles | ✅ Done |
| 🔍 **Product Details** – Per-product sustainability deep-dive | ✅ Done |
| 🌿 **Floating Shopping Assistant** – Draggable overlay over Amazon / Flipkart / Myntra | ✅ Done |
| 🤖 **AI backend integration** | 🔜 Planned |
| 📸 **Screen-capture product analysis** (MediaProjection, explicit consent only) | 🔜 Planned |

---

## 📱 Screenshots

> _Screenshots and UI previews will be added after first physical device test._

For a live browser preview of all five screens, open:

```
preview/index.html
```

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.0.21 |
| UI Framework | Jetpack Compose (Material 3) |
| Build System | Gradle 8.11.1 (Kotlin DSL) |
| Android SDK | compileSdk 36 · minSdk 26 · targetSdk 36 |
| JDK | Java 17 |
| Architecture | Stateful Composables + SharedPreferences (no ViewModel yet) |
| Overlay | `WindowManager` · `TYPE_APPLICATION_OVERLAY` · Foreground Service |

---

## 📂 Project Structure

```
GreenChoice-Android/
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/greenchoice/app/
│       │   ├── MainActivity.kt
│       │   ├── model/
│       │   │   └── ProductItem.kt           # Data models + mock data
│       │   ├── service/
│       │   │   ├── FloatingAssistantService.kt  # Overlay foreground service
│       │   │   └── ScreenCaptureService.kt      # Phase 6 stub
│       │   ├── ui/
│       │   │   ├── MainApp.kt               # Root composable + bottom nav
│       │   │   ├── navigation/
│       │   │   │   └── NavigationState.kt   # NavTab enum
│       │   │   ├── screens/
│       │   │   │   ├── HomeScreen.kt
│       │   │   │   ├── AskScreen.kt
│       │   │   │   ├── ImpactScreen.kt
│       │   │   │   ├── SettingsScreen.kt
│       │   │   │   └── ProductDetailScreen.kt
│       │   │   └── theme/
│       │   │       ├── Color.kt             # Eco Tech Rich palette
│       │   │       └── Theme.kt             # Material 3 color scheme
│       │   └── util/
│       │       ├── NotificationHelper.kt
│       │       ├── OverlayPermissionHelper.kt
│       │       ├── ScreenCaptureManager.kt  # Phase 6 prep (stub)
│       │       └── ServiceStateManager.kt
│       └── res/
│           └── values/
│               ├── strings.xml
│               └── themes.xml
├── preview/
│   └── index.html                           # Interactive 5-screen browser prototype
├── gradle/
│   ├── libs.versions.toml                   # Version catalog
│   └── wrapper/
│       └── gradle-wrapper.properties
├── build.gradle.kts                         # Root build file
├── settings.gradle.kts
└── gradle.properties
```

---

## 🎨 Design System — Eco Tech Rich

| Token | Hex | Usage |
|---|---|---|
| **Deep Teal** | `#285C52` | Primary brand, buttons, headings |
| **Deep Teal Dark** | `#1E463E` | Gradient dark stop (impact card) |
| **Dusty Blue** | `#8AA6B8` | Secondary accents, inactive nav |
| **Rich Mint** | `#B9D6C8` | Eco badges, positive indicators |
| **Ice Blue** | `#EAF0F4` | App background |
| **Pure White** | `#FFFFFF` | Cards, search, containers |
| **Dark Text** | `#24343A` | Primary text |
| **Secondary Text** | `#71818A` | Supporting text |
| **Border** | `#DCE5E9` | Subtle card borders |

---

## ⚙️ Getting Started

### Prerequisites

| Requirement | Version |
|---|---|
| OS | Windows 11 |
| JDK | 17 (required) |
| Android SDK | API 36 (platform + build-tools 36.0.0) |
| ADB / Platform Tools | Latest |
| IDE | Any text editor (Android Studio **not** required) |

> **Note:** No Android Emulator is required. The browser prototype (`preview/index.html`) is available for local UI review.

### Environment Setup

If not already done, set the following Windows **User** environment variables:

```
ANDROID_HOME = D:\Android\SDK
PATH += D:\Android\SDK\platform-tools
```

### Build (Debug APK)

```powershell
cd D:\GreenChoice-Android
.\gradlew.bat assembleDebug --offline
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

### Install to Device

```powershell
adb devices                                       # verify device listed
adb install app\build\outputs\apk\debug\app-debug.apk
```

> ⚠️ Play Protect may show a warning on sideloaded debug builds that use `SYSTEM_ALERT_WINDOW`. This is expected for debug APKs. See **[Security Notes](#security--privacy-notes)** below.

---

## 🌿 Floating Shopping Assistant

The core feature of GreenChoice — a floating leaf button that appears over Amazon, Flipkart, and Myntra to give real-time sustainability insights.

### How It Works

1. **Grant Permission**: The app requests the Android `Draw Over Other Apps` permission (`SYSTEM_ALERT_WINDOW`).
2. **Enable Assistant**: Tap "Enable Floating Assistant" on the Home screen or in Settings.
3. **Switch to a Shopping App**: The 🌿 leaf button floats over the app.
4. **Tap the Button**: A compact panel appears with three quick actions:
   - 🔍 Analyse this product
   - 🌿 How sustainable is this?
   - ♻️ Find greener alternatives
5. **Drag to Reposition**: The button is freely draggable around the screen.
6. **Disable**: Swipe away the persistent notification or tap "Disable" in the app.

> ⚠️ **Physical device required** to test overlay behaviour over third-party apps. The browser prototype (`preview/index.html`) includes a simulated overlay for desktop preview.

### Required Android Permissions

| Permission | Purpose |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw floating button over other apps |
| `FOREGROUND_SERVICE` | Keep service alive while assistant is active |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Required for assistive-technology foreground services (API 34+) |
| `POST_NOTIFICATIONS` | Show "GreenChoice Assistant is active" persistent notification |

---

## 🔐 Security & Privacy Notes

- **Zero network access**: No `INTERNET` permission — the app makes no network calls in this phase.
- **Zero screen monitoring**: The assistant never reads, captures, or monitors screen content automatically.
- **Explicit consent only**: Future screen-capture analysis (Phase 6) will use `MediaProjectionManager` with the system-provided user consent dialog before capturing a single frame.
- **No background auto-start**: The overlay service does **not** register a `BOOT_COMPLETED` receiver and never starts without explicit user action.
- **Debug APK & Play Protect**: Sideloaded debug APKs requesting overlay permissions may trigger a Play Protect warning on some devices. This is a heuristic block, not an indication of malware — 0/66 VirusTotal vendors flag this APK. A properly signed, Play Store-distributed release build resolves this.

---

## 🧪 Browser Prototype

An interactive multi-screen HTML prototype is available for rapid UI review without a physical device or emulator:

```
preview/index.html
```

Open it in any modern browser. It simulates:
- All five app screens (Home, Ask, Impact, Settings, Product Details)
- The floating leaf button and quick-action panel
- Navigation, chat, search, and toggles

---

## 🗺️ Roadmap

| Phase | Feature | Status |
|---|---|---|
| ✅ 1 | Native Android project (Kotlin + Jetpack Compose) | Done |
| ✅ 2 | Eco Tech Rich design system | Done |
| ✅ 3 | 5 screens + bottom navigation | Done |
| ✅ 4 | Floating shopping assistant (UI + foreground service) | Done |
| 🔜 5 | Screen-capture product analysis (Phase 6) | Planned |
| 🔜 6 | AI backend integration (Gemini API) | Planned |
| 🔜 7 | Barcode scanning | Planned |
| 🔜 8 | Play Store release (signed, minified build) | Planned |

---

## 📄 License

This project is currently **private and proprietary**. No licence is granted to third parties.

---

<p align="center">
  Built with 🌿 by the GreenChoice team · Kotlin · Jetpack Compose · Material 3
</p>
