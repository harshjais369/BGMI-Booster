# 🚀 BGMI Scorched-Earth Booster

![Android Version](https://img.shields.io/badge/Android-7.1%2B-3DDC84?logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?logo=kotlin)
![Shizuku](https://img.shields.io/badge/Requires-Shizuku-red)
![Status](https://img.shields.io/badge/Status-Stable-brightgreen)

**BGMI Booster** is an aggressive, root-less (via Shizuku) system optimizer designed exclusively for *Battlegrounds Mobile India (BGMI)*. It acts as a "Scorched-Earth" booster by suspending background processes, pruning telemetry, killing animations, and allocating maximum possible hardware resources to the game.

---

## ⚠️ Disclaimer
> **Use at your own risk.** This app aggressively disables packages (freezes them) to free up RAM. If your phone reboots unexpectedly while the boost is active, some of your apps may remain frozen. You can easily unfreeze them by opening the app and tapping "Restore Normal State" or by manually enabling them via ADB/App Settings.

---

## ✨ Features

- **🛡️ Rootless System Modification:** Utilizes the [Shizuku](https://shizuku.rikka.app/) API. No Magisk or custom recovery required!
- **🔥 Scorched-Earth Optimization:** Completely freezes third-party applications, system bloatware, AI daemons, and unused telemetry overlays before launching the game.
- **🎮 Game Mode & PowerHAL:** Engages Qualcomm's fixed-performance mode, sets the screen refresh rate tightly to 60Hz, and forces the Game Manager into performance mode.
- **🔒 Dynamic Whitelisting:** Automatically protects your default Launcher and Keyboard from being frozen. You can also manually whitelist custom apps (like Discord for voice chat).
- **🚀 AOT Native Speed Compilation:** Forces `speed` compilation profile on BGMI ensuring native AOT speeds without JIT overhead.
- **🧹 Aggressive Memory Trim:** Forces Garbage Collection on SystemUI and Launcher to instantly free up RAM just before game execution.
- **⚡ Quick Settings Tile:** Toggle the boost directly from your notification panel!

---

## 🏗 Architecture & Workflow

The core of the application relies on an embedded Shell Script (`bgmi_boost.sh`) executed with high privileges via Shizuku.

### 🔄 Execution Flowchart

```mermaid
graph TD
    %% Define Styles
    classDef default fill:#1E1E1E,stroke:#4CAF50,stroke-width:2px,color:#FFF;
    classDef highlight fill:#4CAF50,stroke:#FFF,stroke-width:2px,color:#000;
    classDef error fill:#F44336,stroke:#FFF,stroke-width:2px,color:#FFF;

    A[User clicks 'Engage Boost'] --> B{Is Shizuku Active?}
    B -- No --> C[Prompt to start Shizuku]:::error
    B -- Yes --> D[Execute bgmi_boost.sh 'on']:::highlight
    D --> E[Read Custom Whitelist + Auto-Detect IME/Launcher]
    E --> F[Backup Launcher DB Layout]
    F --> G[Freeze 3rd Party & System Bloat packages]
    G --> H[Lock Animations, Disable Window Blurs & Auto-Rotate]
    H --> I[Engage Qualcomm PowerHAL & Force 60FPS target]
    I --> J[Trim Memory System-Wide]
    J --> K[Launch BGMI via Intent]:::highlight
    
    L[User clicks 'Restore'] --> M[Execute bgmi_boost.sh 'off']
    M --> N[Restore PowerHAL & Refresh Rate]
    N --> O[Enable all frozen packages from State File]
    O --> P[Restore Launcher DB Layout]
    P --> Q[Restore Animations & Notifications]
```

### 🧠 How the Script Works
1. **Dynamic Protection:** Discovers the current default Launcher (e.g., Nova, MIUI Launcher) and Keyboard (Gboard) via `cmd package resolve-activity` and whitelists them safely.
2. **Aggressive Freezing:** Uses `pm disable-user` on every user package not in the whitelist, immediately stopping their background services and RAM usage.
3. **Environment Lockdown:** Drops window animation scales to `0.0`, disables head-up notifications, and locks accelerometer rotation via `content call`.
4. **Restoration:** When toggled off, it parses `/sdcard/BGMI_Booster/.bgmi_frozen_state.txt` to perfectly re-enable only the packages it disabled.

---

## ⚙️ Prerequisites

1. **Android 7.1+** (Tested aggressively on Android 13/14).
2. **[Shizuku App](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api):** You MUST install and activate Shizuku (via Wireless Debugging or ADB).

---

## 📦 Installation

1. Download the latest `.apk` from the [Releases](https://github.com/your-username/bgmi-booster/releases) tab (or build it yourself via Android Studio).
2. Install the APK on your device.
3. Open the **Shizuku** app and ensure it says "Shizuku is running".
4. Open **BGMI Booster**. It will request Shizuku permission. Tap **Allow all the time**.

---

## 🎮 Usage Guide

### Main Dashboard
The Main UI gives you a real-time overview of your device's RAM usage, Battery Temperature, and Shizuku status.

1. **Whitelist Apps:** 
   - Tap **Whitelist Apps** to select applications you DO NOT want frozen (e.g., Discord, WhatsApp).
   - Your Keyboard and Launcher are auto-whitelisted.
2. **Custom Script (Advanced):**
   - You can toggle the switch to load your own custom shell script if you wish to modify the boost behaviors.
3. **Engage Boost:**
   - Tap the **Hero Toggle** at the top to start the boost. The app will freeze everything and automatically launch BGMI.
4. **Restore Device:**
   - After playing, open the app or use the Quick Settings Tile to turn the boost off. All your apps and notifications will be instantly restored!

### Quick Settings Tile
For faster access, pull down your notification shade, tap "Edit" (or the pencil icon), and drag the **BGMI Booster** tile into your active tiles. You can toggle the boost on and off seamlessly without opening the app!

---

## 📸 Screenshots
*(Placeholders for future screenshots)*
<p align="center">
  <img src="https://via.placeholder.com/250x500.png?text=Main+UI" width="25%" />
  <img src="https://via.placeholder.com/250x500.png?text=Whitelist+Screen" width="25%" />
  <img src="https://via.placeholder.com/250x500.png?text=Quick+Settings" width="25%" />
</p>

---

## 🛡️ Privacy & Open Source
This app operates 100% locally. It does not require internet access (except for ADB Wireless debugging if you use it). No data is collected, no analytics are sent.

---

### Built with ❤️ for the BGMI Community
