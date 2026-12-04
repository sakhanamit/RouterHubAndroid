<div align="center">

# 🌐 RouterHub Android

### *The Ultimate Modern Network Administrator & Security Companion for Android*

[![Live Webpage](https://img.shields.io/badge/🌐_Website-Live_Landing_Page-6366f1?style=for-the-badge)](https://sakhanamit.github.io/RouterHubAndroid/)
[![Download APK](https://img.shields.io/badge/📥_Download-APK_v1.5.0-10b981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.5-release.apk)
[![Build Status](https://img.shields.io/badge/Build-Passing-brightgreen?style=for-the-badge&logo=githubactions&logoColor=white)](https://github.com/sakhanamit/RouterHubAndroid)
[![Latest Release](https://img.shields.io/badge/Release-v1.5.0-blue?style=for-the-badge&logo=github)](https://github.com/sakhanamit/RouterHubAndroid/releases)
[![Platform](https://img.shields.io/badge/Platform-Android_8.0+-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com/)
[![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![License](https://img.shields.io/badge/License-MIT-orange?style=for-the-badge)](LICENSE)

<br/>

### 🚀 **Quick Download Links (v1.5.0)**

| Package | Direct Download Link | Description |
| :--- | :--- | :--- |
| 🟢 **Latest Release APK (v1.5.0)** | [**📥 Download RouterHub-v1.5-release.apk**](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.5-release.apk) | Production v1.5.0 Build |
| 🌐 **Live Webpage** | [**Visit Webpage**](https://sakhanamit.github.io/RouterHubAndroid/) | Interactive Demo & Documentation |
| 📜 **Release Notes** | [**View Release Notes**](RELEASE_NOTES.md) | Version 1.5.0 Changelog |

</div>

---

## 📱 Screenshots

| Routers Dashboard | Devices Scanner | Speed Test | Security Audit |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/routerhub_dashboard.png" width="210" alt="Routers Dashboard"/> | <img src="screenshots/routerhub_devices.png" width="210" alt="Devices Scanner"/> | <img src="screenshots/routerhub_speedtest.png" width="210" alt="Speed Test"/> | <img src="screenshots/routerhub_security.png" width="210" alt="Security Audit"/> |

---

## ⚡ Introduction

**RouterHub** is a high-performance, privacy-focused Android application designed to put professional network administration, router management, device discovery, speed testing, and security auditing into your pocket.

Built from the ground up with **Kotlin Coroutines**, **Jetpack Compose**, **Material 3**, and **Hardware Encryption**, RouterHub eliminates the friction of discovering local IP addresses, accessing router dashboards, identifying connected Wi-Fi hosts, and auditing home networks for security vulnerabilities.

---

## 🆕 What's New in v1.5.0

* 🛰️ **Multi-Stage Discovery Engine:**
  * **Stage 1 (ARP Sweep):** Broadcasts ARP-triggering probes across the `/24` subnet and reads `/proc/net/arp` + `ip neigh` to map IPs to MACs.
  * **Stage 2 (OUI Vendor Database):** Extracts OUI prefixes via `OuiVendorDatabase` to identify hardware manufacturers (including Amazon, Motorola, TP-Link, HP, Apple, Huawei, etc.).
  * **Stage 3 (Protocol Discovery):** Queries devices via **mDNS** (`WifiManager.MulticastLock` + unicast `in-addr.arpa`), **NetBIOS** (`137/udp`), **UPnP/SSDP**, router local DNS, and TCP port fingerprinting (`62078`, `7000`, `5357`, `3389`, `5555`).
* 🔒 **Security Hardening:** Scoped WebView SSL certificate bypass strictly to local/private router hosts, disabled WebView file/content access, added `network_security_config.xml`, and enabled R8 minification & resource shrinking for release builds.

---

## 📦 Previous Releases

### What's New in v1.4.0

* 🎨 **Fresh Modern UI Overhaul:** Introduced a new Material 3 slate & sky-blue/indigo theme, edge-to-edge layout, gradient Connected Gateway hero card, custom radial Security Score ring, and modularized Compose screens.
* 🔍 **Accurate IP & MAC Device Identification:** Fixed `scanSubnet` post-ARP re-classification, added `ip neigh` fallback for Android 10+, added NetBIOS (`137/udp`) hostname resolution, fixed gateway randomized-MAC labeling, and expanded OUI vendor prefixes.
* 🧹 **Project Cleanup:** Removed legacy APK/AAB binaries and standalone scripts, and split the monolithic `MainActivity.kt` into clean UI modules.

---

## 📦 Previous Releases

### What's New in v1.3.0

* 🌐 **Google Speed Test Engine:** Powered by Google's Global Edge Network (GFE / Google Cloud Storage endpoints) and Google Public DNS latency measurement.
* 🎯 **Zero-Scroll Speedometer UX:** Fixed the viewport UX where users had to scroll down to start and scroll back up to watch. The `START GOOGLE SPEED TEST` button is now directly below the gauge on screen load.
* 📶 **Strict Wi-Fi Only Enforcement:** Added startup Wi-Fi connectivity verification. Blocks execution over mobile cellular data with a direct one-tap shortcut to Android Wi-Fi settings.
* ⚡ **High-Speed Subnet Scanning:** Fail-fast reachability and parallel port probes on active hosts reduce subnet sweep time by ~80% (from ~25s down to 3–5s).
* 🛡️ **Concurrent Security Audit:** Port security probes now run in parallel via Kotlin coroutines, slashing audit check times by ~75%.
* 🔒 **WebView Auto-Login Hardening:** Dedicated JavaScript string sanitization (`escapeJsString`) prevents syntax breaks and script injection with special characters and quotes.
* 🧹 **Connection Lifecycle Fix:** Enforced strict `try / finally` HTTP connection cleanup across network scanner stream reads.
* 🧪 **Comprehensive Test Coverage:** 21/21 passing unit tests covering Google speed test defaults, Wi-Fi connection enums, IP arithmetic, and security audits.

---

## 📦 Previous Releases

### What's New in v1.2.0

* ⚡ **Accurate Multi-Stream Speed Test:** Resolved premature ~5s termination. Implemented full-duration TCP saturation (10s multi-stream download, 8s upload, 1.5–2s latency/jitter test) using Cloudflare Anycast edge servers with FCC/Ookla warm-up filtering.
* 📈 **Live Throughput Wave (Sparkline):** Real-time stream chart showing live speed fluctuations with gradient fill.
* 🎯 **Dynamic Adaptive Speedometer:** Gauge scale automatically scales (100, 250, 500, or 1000 Mbps) with radial graduation ticks, glowing pointer, and tabular digital readouts.
* 🎬 **Network Capability Assessment:** Automatic verdict for 4K/8K Video Streaming, Low-Latency Gaming, HD Video Conferencing, and Cloud Backups.
* 📱 **UI & Layout Bug Fixes:** Fixed top app bar title squishing, resolved "ONLI / NE" gateway badge line-breaks, fixed gateway router misclassification as "Smartphone/PC", added scroll clearance to prevent FAB overlap, and made WebView credential bar horizontally scrollable.
* 🛡️ **DNS Security Auditor Fix:** Resolved false-positive "Unrecognized External DNS Resolver" alerts by detecting Android Private DNS (DoT) and recognizing standard ISP resolvers as compliant.
* ✨ **Silky Smooth Navigation:** Added Compose `Crossfade` transitions across tabs and streamlined top app bar with overflow menu.

---

## 📥 Direct Download & Installation Guide

### Option 1: Direct APK Download
1. Click [**Download RouterHub-v1.5-release.apk**](https://github.com/sakhanamit/RouterHubAndroid/raw/refs/heads/master/RouterHub-v1.5-release.apk) to get the latest APK.
2. Transfer or open the file on your Android device (Android 8.0+ / API 26+).
3. Enable **"Install from Unknown Sources"** if prompted by Android.
4. Tap install and launch **RouterHub**!

---

## 🏗️ System Architecture

```mermaid
flowchart TD
    subgraph Network Layer
        A[Wi-Fi Interface] --> B[Default Gateway & Subnet Resolver]
    end

    subgraph Core Features
        B --> C1[Router Management Hub]
        B --> C2[Subnet Coroutine Scanner]
        B --> C3[Security Audit Engine]
        B --> C4[Anycast Multi-Stream Speed Test]
    end

    subgraph Security & Storage
        C1 --> D1[Encrypted Credentials Vault\nAES-256 GCM]
        C1 --> D2[Embedded Web Console\nCustom WebView]

        C2 --> E1[ARP Table Inspector\n/proc/net/arp]
        C2 --> E2[Categorized Host Classification]
        C2 --> E3[Protocol Badges & Latency Colors]

        C3 --> F1[Weak Credential Probe]
        C3 --> F2[Unencrypted HTTP Detector]
        C3 --> F3[Risky Port Probe\nTelnet / FTP / SMB]
        C3 --> F4[Dedicated Rescan Engine]
    end

    F1 & F2 & F3 & F4 --> G[Security Health Score\n0 - 100]
```

---

## 🔥 Key Feature Comparison

| Capability | RouterHub Android | Standard Wi-Fi Apps |
| :--- | :---: | :---: |
| 📡 **Smart Gateway Discovery** | ✅ Instant Auto-Detect & Dynamic Polling | ❌ Manual IP Entry |
| 🔐 **Encrypted Credentials Store** | ✅ Hardware AES-256 GCM | ❌ Plaintext / None |
| ⚡ **Subnet Coroutine Sweep** | ✅ Categorized Devices + Protocol Badges | ⚠️ Slow / Uncategorized |
| 🚀 **High-Speed Anycast Speed Test** | ✅ Multi-Stream 10s Saturation + Live Wave | ❌ None / Basic Ping |
| 🛡️ **Automated Security Audit** | ✅ 0–100 Rating + Dedicated Rescan | ❌ Basic Ping Only |
| 🔒 **100% On-Device & Privacy Masking** | ✅ Zero Analytics + IP/MAC Masking | ❌ Cloud Telemetry |

---

## 🚀 Module Deep-Dive

<details font-size="16px">
<summary><b>📡 1. Multi-Router Administration & Management</b> (Click to Expand)</summary>

<br/>

* **Dynamic Gateway Resolver:** Automatically identifies active gateway router IPs (`ConnectivityManager` & route tables) with dynamic 3s polling.
* **Router Profiles:** Store and manage configurations for multiple routers (home, office, secondary APs).
* **Embedded Configuration Portal:** Custom-tuned WebView with desktop user-agent switching, HTTP basic auth support, and self-signed SSL bypass for local router dashboards.
* **Hardware Credential Security:** Router login passwords encrypted via `EncryptedSharedPreferences` (AES-256 GCM + Android Keystore).
</details>

<details font-size="16px">
<summary><b>🔍 2. High-Speed Subnet & Port Scanner</b> (Click to Expand)</summary>

<br/>

* **Concurrent Subnet Sweep:** Asynchronously probes all 254 hosts on a `/24` subnet using Kotlin Coroutine dispatchers.
* **Categorized Device Identification:** Auto-classifies hosts as *Gateways & Routers, Smartphones & Mobile, Computers & Laptops, Smart TVs & Media, Smart Home & IoT, Printers & Cameras, or Network Storage*.
* **Comprehensive Host Diagnostics:**
  * IP & MAC address resolution via ARP inspection (`/proc/net/arp`).
  * Protocol badges (`HTTP`, `HTTPS`, `SSH`, `TELNET`, `SMB`, `RTSP`, `WEB`).
  * Color-coded ping latency (`⚡ 12ms` green, `📶 48ms` amber, `🐢 165ms` red).
* **Privacy Data Masking:** One-tap top bar toggle to mask IP (`192.168.1.***`) and MAC (`50:C7:BF:**:**:**`) for privacy and screenshots.
</details>

<details font-size="16px">
<summary><b>🚀 3. Anycast Multi-Stream Speedometer Test</b> (Click to Expand)</summary>

<br/>

* **Cloudflare Anycast CDN:** High-bandwidth speed test engine powered by Cloudflare Anycast global edge servers (`speed.cloudflare.com`).
* **Continuous Multi-Stream Saturation:** Parallel coroutine download workers continuously streaming chunks for true TCP saturation over a full 10-second download and 8-second upload window.
* **Dynamic Adaptive Speedometer:** Radial graduation ticks with automatic scale switching (100, 250, 500, 1000 Mbps).
* **Live Throughput Wave & Capabilities:** Real-time sparkline speed curve and automated streaming/gaming/video call quality verdicts.
* **Zero-Allocation Memory Engine:** Static buffer reuse (`REUSABLE_BUFFER`), eliminating Garbage Collection overhead and OutOfMemory crashes.
</details>

<details font-size="16px">
<summary><b>🛡️ 4. Automated Wi-Fi Security Audit Engine</b> (Click to Expand)</summary>

<br/>

* **0–100 Security Rating:** Real-time health score with color-coded severity levels (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, `INFO`).
* **Dedicated Rescan Button:** On-demand security re-auditing button with real-time status animation.
* **Multi-Point Vulnerability Checks:**
  * Unencrypted HTTP router management portals.
  * Exposed high-risk legacy ports (Telnet 23, FTP 21, SMB 445).
  * Weak/default administrative credential exposure risks.
</details>

---

## 🛠️ Build from Source

### Prerequisites
* **Android Studio:** Ladybug (2024.2.1+) or newer
* **JDK:** Java 17+
* **Android SDK:** Target SDK 34 (Android 14) / Min SDK 26 (Android 8.0)

### Quick Build Commands
```bash
# Clone repository
git clone https://github.com/sakhanamit/RouterHubAndroid.git
cd RouterHubAndroid

# Assemble debug and release builds
./gradlew assembleDebug assembleRelease
```

---

## 🔒 Privacy & Permissions

RouterHub strictly enforces a **Zero-Telemetry, 100% On-Device Data Policy**:
* 🚫 **No Tracking:** Zero analytics SDKs or remote logging.
* 🔒 **Local Execution:** All port scans, ARP queries, and security checks execute exclusively on your local hardware.

| Permission | Reason |
| :--- | :--- |
| `INTERNET` | Perform local socket probes, speed test, and subnet ping checks |
| `ACCESS_NETWORK_STATE` | Read active Wi-Fi IP, gateway, and subnet mask |
| `ACCESS_WIFI_STATE` | Verify active Wi-Fi connection state |

---

## 📄 License & Attribution

Distributed under the **MIT License**. See [`LICENSE`](LICENSE) for details.

<div align="center">
  <sub>Designed & Developed for Privacy-Conscious Android Network Engineers.</sub>
</div>
