# 🚀 RouterHub Release Notes & Changelog

## 🆕 What's New in v1.5.0 (Build 6)

### 🛰️ 1. Multi-Stage Discovery Engine
* **Stage 1 — Subnet ARP Broadcast Sweep:** Concurrently probes all 254 hosts on the local `/24` subnet and merges `/proc/net/arp` with `ip neigh` to map IP addresses to MAC addresses.
* **Stage 2 — OUI Extraction & Vendor Database (`OuiVendorDatabase`):** Extracts 6-character OUI prefixes, detects locally-administered/randomized MACs, and resolves hardware manufacturers (expanded with Amazon, Motorola, TP-Link, HP, Huawei, and Sony prefixes).
* **Stage 3 — Active Protocol Discovery (`ProtocolDiscovery`):**
  * **mDNS / Bonjour (`224.0.0.251:5353`):** Acquires `WifiManager.MulticastLock` (`CHANGE_WIFI_MULTICAST_STATE`) and queries DNS-SD PTR/A/SRV records plus unicast `in-addr.arpa` reverse PTR.
  * **UPnP / SSDP (`239.255.255.250:1900`):** Broadcasts `M-SEARCH` and parses UPnP device XML descriptions (`<friendlyName>`, `<manufacturer>`, `<modelName>`).
  * **NetBIOS (`137/udp`) & TCP Fingerprinting:** Queries NetBIOS Node Status (`NBSTAT`), router local DNS (`53/udp`), and service ports (`62078` Apple Sync, `7000` AirPlay, `5357` Windows WSD, `3389` RDP, `5555` Android ADB).
* **Classification Fixes:** Fixed Private-MAC smartphone misclassification and eliminated `"Network Device Device"` duplicate naming.

### 🔒 2. Security & Stability Hardening
* **Scoped WebView SSL Handling:** Restricted `onReceivedSslError` bypass strictly to local/private RFC-1918 and `.local`/`.lan`/`.home` hosts (`isLocalOrPrivateHost`), cancelling invalid certs on public domains.
* **WebView Hardening & Lifecycle:** Disabled `allowFileAccess` and `allowContentAccess`, and added `DisposableEffect` cleanup to destroy WebView instances on exit.
* **Network Security Config:** Added `network_security_config.xml` enforcing HTTPS on external domains while permitting local router HTTP access.
* **R8 Release Optimization:** Enabled `isMinifyEnabled = true` and `isShrinkResources = true` with `proguard-rules.pro`.
* **Thread-Safe Scan Callbacks:** Marshaled `NetworkScanner` progress callbacks onto `Dispatchers.Main`.

---

## 📦 Download v1.5.0

* **Release APK:** [`RouterHub-v1.5-release.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.5-release.apk)
* **Live Webpage:** [sakhanamit.github.io/RouterHubAndroid](https://sakhanamit.github.io/RouterHubAndroid/)

---

## 🆕 What's New in v1.4.0 (Build 5)

### 🎨 1. Fresh Modern UI Overhaul & Modular Architecture
* **New Material 3 Theme (`RouterHubTheme`):** Introduced a crisp slate, electric sky-blue, and indigo color system with deep midnight-slate dark mode (`#090E1A`) and edge-to-edge rendering.
* **Redesigned Routers Dashboard:** Added a gradient **Connected Gateway** hero card with a live status pill, quick **Open Admin Portal** CTA, and **Save** action.
* **Refreshed Devices & Security Tabs:** Added clean latency pills, protocol chips, and a custom Canvas radial **Security Score** arc ring.
* **Modularized Codebase:** Split the monolithic `MainActivity.kt` into dedicated UI modules (`Theme.kt`, `RoutersScreen.kt`, `ScannerScreen.kt`, `SecurityScreen.kt`, `OnboardingAndDialogs.kt`).

### 🔍 2. Fixed IP & MAC Device Identification
* **Post-ARP Re-Classification:** Fixed `scanSubnet` so devices whose MAC addresses are resolved after batch probing are properly re-classified into their true `DeviceType` and `Gateway Router` role instead of remaining `UNKNOWN`.
* **Android 10+ `ip neigh` Fallback:** Added `ip neigh show` parsing alongside `/proc/net/arp` so MAC resolution works on newer Android versions where `/proc/net/arp` is restricted.
* **NetBIOS Hostname Resolution:** Added fast `137/udp` NetBIOS Node Status queries when reverse DNS returns no hostname, plus expanded OUI prefixes (TP-Link, HP, Huawei, Sony).
* **HTTP Probe Connection Cleanup:** Fixed variable shadowing in `fetchTitleAndBanner` so `HttpURLConnection` instances are always disconnected in `finally`.

### 🧹 3. Project Cleanup
* Removed legacy APK/AAB binaries and the standalone `RouterHub.main.kts` script from the repository root, and updated `.gitignore`.

---

## 📦 Download v1.4.0

* **Release APK:** [`RouterHub-v1.4-release.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.4-release.apk)
* **Live Webpage:** [sakhanamit.github.io/RouterHubAndroid](https://sakhanamit.github.io/RouterHubAndroid/)

---

## 🆕 What's New in v1.3.0 (Build 4)

### ⚡ 1. Google Speed Test Engine & Zero-Scroll UX
* **Google Global Edge Network Integration:** Replaced the speed test engine with Google's worldwide Content Delivery Network (GFE / Google Cloud Storage edge points) and Google Public DNS latency probing.
* **Immediate No-Scroll Layout:** Fixed the viewport UX flaw where users had to scroll down to start the speed test and scroll up to watch the speedometer. The prominent `START GOOGLE SPEED TEST` button is now positioned directly beneath the speedometer gauge in the initial viewport, completely eliminating scrolling.
* **Dual Re-Test Triggers:** Kept a secondary `RUN TEST AGAIN` action at the bottom of the capabilities view so tests can be triggered from anywhere.

### 📶 2. Strict Wi-Fi Enforcement (No Cellular / Mobile Data)
* **Wi-Fi-Only Operation Gate:** The app now strictly verifies active Wi-Fi transport on startup. If connected to mobile data (cellular) or offline, network features are locked behind an informative `WifiRequiredScreen`.
* **One-Tap System Settings:** Direct shortcut to launch Android Wi-Fi settings (`Settings.ACTION_WIFI_SETTINGS`) and retry network verification.
* **Cellular Router Pollution Guard:** Prevents carrier IP/gateway mislabeling by ensuring local router discovery only executes over true Wi-Fi networks.

### ⚡ 3. High-Performance Subnet Scanning
* **Fast-Path Host Reachability:** Subnet scanning detects offline IPs instantly via quick ICMP/HTTP reachability probes, eliminating up to 3 seconds of serial TCP timeouts per offline address.
* **Concurrent Multi-Port Probing:** Active hosts scan all 14 designated device ports concurrently using coroutines, cutting full subnet sweeps from ~25s down to 3–5s.
* **Resource Leak Prevention:** Enforced strict `try / finally` disconnect lifecycle handling on all HTTP scanner probe streams to prevent socket exhaustion.

### 🛡️ 4. Security Auditor & Auto-Login Hardening
* **Parallel Security Audit:** Port security probes (80, 443, 23, 21, 5000) execute concurrently, completing security audits in ~25% of previous run times.
* **Secure Credential Injection in WebView:** Added dedicated `escapeJsString` sanitization to prevent JavaScript syntax errors or script injection when autofilling credentials containing special characters, quotes, or slashes.

### 🧪 5. Robust Testing & Modern Android UI
* **Expanded Unit Test Suite:** 21 unit tests passing with full coverage for Google engine defaults, Wi-Fi connection enums, IP conversions, device categorization, and security formulas.
* **Modernized Navigation Icons:** Updated navigation icons to Android Material 3 AutoMirrored specifications.

---

## 📦 Download v1.3.0

* **Release APK:** [`RouterHub-v1.3-release.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.3-release.apk)
* **Latest Release APK:** [`RouterHub-release.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-release.apk)
* **Live Webpage:** [sakhanamit.github.io/RouterHubAndroid](https://sakhanamit.github.io/RouterHubAndroid/)

---

## 🆕 What's New in v1.2.0 (Build 3)

### ⚡ 1. Accurate Multi-Stream Internet Speedometer Test
* **Full-Duration TCP Saturation:** Solved the issue where speed tests terminated prematurely in ~5 seconds with inaccurate readings. Implemented true 10.0s multi-stream download, 8.0s upload, and 1.5–2.0s multi-host latency/jitter measurement (total ~20s test, conforming to FCC/Ookla broadband measurement standards).
* **Cloudflare Anycast CDN Integration:** Powered by Cloudflare's global Anycast edge network (`https://speed.cloudflare.com/__down` & `__up`), routing automatically to the closest geographic point of presence.
* **Continuous Multi-Stream Workers:** Parallel coroutine download workers continuously stream chunks. If a chunk finishes, the next chunk is immediately requested without stalling or hitting premature EOF.
* **FCC/Ookla Warm-Up Filtering:** Discards the initial 1.5s TCP slow-start ramp-up from sustained average calculation, eliminating skewed low throughput readings.
* **Uncapped High-Speed Support:** Full support for gigabit broadband and 5G connections up to 1,000+ Mbps without arbitrary clamping.

### 🎨 2. Redesigned Professional Speedometer & Real-Time Analytics
* **Adaptive Dynamic Speedometer Gauge:** Gauge scale dynamically scales (0–100, 250, 500, or 1000 Mbps) to match your connection speed.
* **Radial Graduation Ticks & Needle Glow:** Custom-drawn radial graduation marks with multi-stop sweep gradient arc, outer glow, and animated needle.
* **Live Throughput Wave (Sparkline):** Real-time stream chart showing live speed fluctuations with gradient fill under the curve.
* **Network Performance Capabilities Card:** Automatically evaluates network readiness for:
  * 🎬 **4K / 8K Video Streaming** (Netflix, YouTube, Prime Video UHD)
  * 🎮 **Online Gaming & Low Latency** (Multiplayer games, fast reaction time)
  * 📹 **HD Video Conferencing** (Zoom, Teams, Google Meet HD calls)
  * ☁️ **Fast Cloud Backups & Large Uploads** (Drive, Photos, large media syncing)
* **Comprehensive Metrics:** Displays Peak Download/Upload, Sustained Average, Total Transferred MB, Ping Latency rating (Ultra Low, Good, Fair), and Jitter stability.

### 📱 3. Fluid App Navigation & UI Polish
* **Streamlined Top Bar (Fixed Squished Header):** Collapsed secondary actions (Privacy masking toggle, Check Updates, Welcome Guide) into a clean 3-dot overflow dropdown menu, ensuring the "Router Hub" title and gateway subtitle never get truncated or squished.
* **Gateway Status Card Alignment (Fixed "ONLI / NE" Line-Break):** Enforced single-line rendering and flexible text allocation on the Connected Gateway card, eliminating badge line-breaks and IP address clipping.
* **Accurate Gateway Identification (Fixed "Smartphone / PC" Mislabel):** Prioritized gateway classification so primary routers with locally administered/randomized MAC addresses are accurately labelled as "Primary Gateway Router" instead of "Smartphone / PC (Private MAC)".
* **Eliminated FAB Layout Overlap:** Removed redundant Floating Action Buttons from the Speed Test and Security tabs (where full-width on-screen action buttons exist), and added 120dp bottom clearance on scrollable lists so the "Web Admin" button on device cards is never obscured.
* **Subnet Card & Button Scaling:** Compacted subnet header metadata (`Subnet: .../24 • GW • IP`) and action chip to prevent text clipping on smaller displays.
* **Horizontal Scroll for WebView Credential Bar:** Added smooth horizontal scrolling to the router login helper bar so "Copy User", "Copy Pass", and "Fill Credentials" buttons never clip against the screen edge.
* **Smooth Screen Transitions:** Integrated Jetpack Compose `Crossfade` across all tabs (Routers, Devices, Speed Test, Security) for silky-smooth switching.

### 🛡️ 4. Security Audit DNS Resolver Accuracy
* **Fixed False-Positive "Unrecognized External DNS Resolver":** Integrated Android Private DNS (DNS-over-TLS) detection via `LinkProperties.privateDnsServerName`.
* **Standard ISP & Gateway DNS Handling:** Standard ISP recursive resolvers and local gateway forwarders are now properly recognized as passed (`isPassed = true`) with helpful security guidance instead of triggering false high-severity red alarms.
* **Expanded Verified Secure Resolvers:** Added full IPv4/IPv6 support for Cloudflare (1.1.1.1, 1.0.0.1, 2606:4700::), Google (8.8.8.8, 8.8.4.4, 2001:4860::), Quad9 (9.9.9.9, 149.112.112.112), Cisco OpenDNS, AdGuard, CleanBrowsing, and ControlD.

---

## 📦 Download v1.2.0

* **Release APK:** [`RouterHub-v1.2-release.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.2-release.apk)
* **Debug APK:** [`RouterHub-v1.2-debug.apk`](https://github.com/sakhanamit/RouterHubAndroid/raw/master/RouterHub-v1.2-debug.apk)
* **Live Webpage:** [sakhanamit.github.io/RouterHubAndroid](https://sakhanamit.github.io/RouterHubAndroid/)

---

## 🚀 RouterHub v1.1.0 Release Notes

**RouterHub v1.1.0** introduced categorized device scanning, protocol badges, color-coded latency, an interactive speed test gauge, dynamic network resolution fixes, in-app update checks, and data masking privacy controls.

### 📱 Features in v1.1.0
* **Device Categorization:** Automatically groups discovered devices into structured categories (Gateways & Routers, Smartphones, Computers, Smart TVs, IoT, Printers/Cameras, NAS).
* **Protocol Icons & Badges:** Displays badges with protocol icons for open ports (`HTTP:80`, `HTTPS:443`, `SSH:22`, `TELNET:23`, `SMB:445`, `RTSP:554`, `WEB:8080`).
* **Color-Coded Response Times:** Fast (< 25 ms), Normal (25–100 ms), Slow (> 100 ms).
* **Dedicated Security Rescan:** Prominent re-run button in the Security tab hero card.
* **Dynamic Gateway Auto-Detection Fix:** Added reactive polling using `WifiManager.dhcpInfo` to instantly re-detect router IP and subnet range.
* **Privacy Data Masking Toggle:** One-tap toggle in top app bar to mask IP addresses and MAC addresses.
