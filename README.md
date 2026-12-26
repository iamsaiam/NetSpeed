# ⚡ NetSpeed 3.0

[![Android API](https://img.shields.io/badge/API-24%2B-brightgreen.svg?style=flat-square)](https://android-arsenal.com/api?level=24)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-37-blue.svg?style=flat-square)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-orange.svg?style=flat-square)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20%2F%20Material%203-4285F4.svg?style=flat-square)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/License-MIT-green.svg?style=flat-square)](LICENSE)

A modern, fast, and feature-packed Android network speed meter and data usage tracker built 100% with **Jetpack Compose**, **Material 3**, and **Kotlin Coroutines**.

![NetSpeed Banner](play-store/feature-graphic-1024x500.png)

---

## ✨ Features

### 🚀 Real-time Speed Monitoring
- **Live Status Bar Notification**: Real-time download and upload speed monitor in your status bar and notification panel.
- **Home Screen Widget**: Customizable widget for live speed updates right on your home screen.
- **Quick Settings Tile**: Toggle the speed meter service instantly from your Quick Settings panel.

### 🧪 Advanced Speed Test Engine
- **Accurate Measurement**: Multi-threaded engine to test Latency (Ping), Jitter, Download, and Upload speeds.
- **Auto Server Discovery**: Automatically selects optimal testing servers worldwide.
- **Result Sharing**: Generate and share beautiful speed test result cards on social media.

### 📊 Data Usage Analytics
- **App Usage Breakdown**: Track data usage per app for both Wi-Fi and Mobile Networks.
- **Data Cycle & Daily Limits**: Set custom billing cycles, data caps, and get notified on daily limits.
- **CSV Data Export**: Easily export your historical usage data for external analysis.

### 🎨 Modern UI & UX
- **Warm & Clean Design**: Claude-inspired warm color palette with Material 3 components.
- **Custom Typography**: Enhanced readability using **Inter** & **Source Serif 4** fonts.
- **Edge-to-Edge Layout**: Full support for system bar insets and dynamic light/dark themes.

### 🔒 Privacy & Compliance
- **IP Protection**: Hide public IP addresses from the main dashboard UI.
- **UMP Consent**: Google User Messaging Platform (UMP) integration for privacy and EEA/UK/Switzerland consent regulations.

---

## 🛠️ Tech Stack & Architecture

- **Language**: [Kotlin](https://kotlinlang.org/)
- **UI Framework**: [Jetpack Compose](https://developer.android.com/jetpack/compose) with Material 3
- **Async & Reactive**: [Kotlin Coroutines](https://kotlinlang.org/docs/coroutines-overview.html) & `StateFlow` / `SharedFlow`
- **Architecture**: MVVM (Model-View-ViewModel) pattern
- **Database / Storage**: Room / SharedPreferences & DataStore
- **Monetization & Ads**: Google Mobile Ads SDK (AdMob) with UMP Consent SDK
- **Build System**: Gradle KTS with Version Catalogs (`libs.versions.toml`)

---

## 📱 Screenshots & Graphics

| App Icon | Feature Graphic |
| :---: | :---: |
| <img src="play-store/icon-512.png" width="120" alt="NetSpeed Icon"/> | <img src="play-store/feature-graphic-1024x500.png" width="300" alt="Feature Graphic"/> |

---

## 🚀 Getting Started

### Prerequisites
- **Android Studio**: Ladybug (2024.2.1) or newer
- **JDK**: Java 11 or higher
- **Android SDK**: `compileSdk = 37`, `minSdk = 24`

### Build & Run

1. **Clone the repository**:
   ```bash
   git clone https://github.com/iamsaiam/NetSpeed.git
   cd NetSpeed
   ```

2. **Build the Debug APK**:
   ```bash
   ./gradlew assembleDebug
   ```

3. **Run Unit Tests**:
   ```bash
   ./gradlew testDebugUnitTest
   ```

### 🔐 Release Build Setup
To configure signing for release builds, copy `keystore.properties.example` to `keystore.properties` in the root directory and fill in your signing key details:

```properties
storeFile=your-keystore.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

---

## 📂 Project Structure

```text
NetSpeed/
├── app/
│   ├── src/main/java/com/aroet/netspeed/
│   │   ├── ads/          # AdMob & UMP Consent management
│   │   ├── data/         # Repositories, DB & Speed Test Engine
│   │   ├── service/      # Foreground Speed Notification Controller
│   │   ├── ui/           # Jetpack Compose Screens, Components & Themes
│   │   ├── util/         # Network inspectors, Ping tester & Usage providers
│   │   └── widget/       # Home Screen Widget Provider
│   └── src/main/res/     # Fonts, Drawables, Layouts & Resources
├── play-store/           # Store graphics and promotional assets
├── build.gradle.kts      # Project build configuration
└── settings.gradle.kts   # Module settings
```

---

## 📄 License

Distributed under the MIT License. See `LICENSE` for more details.

---

<p center>Crafted with ❤️ by <a href="https://github.com/iamsaiam">iamsaiam</a></p>
