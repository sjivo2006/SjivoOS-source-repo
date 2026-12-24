# SjivoOS v0.2 beta

> **Native iOS Virtualization Environment on ARM64 Android**  
> *Created by SJIVO ([@sjivo2006.techtok](https://www.tiktok.com/@sjivo2006.techtok))*

---

## ⚠️ Disclaimer / Ostrzeżenie
**English:** SjivoOS is experimental beta software. **Not everything has been tested across all Android devices, SoC chipsets, and iOS firmware versions.** Use at your own risk.  
**Polski:** SjivoOS jest eksperymentalnym oprogramowaniem w fazie beta. **Nie wszystko zostało przetestowane na wszystkich urządzeniach z Androidem, chipsetach SoC oraz wersjach oprogramowania iOS.** Używasz na własną odpowiedzialność.

---

## 🏛️ Upstream & Attribution (iDroid Repository)
SjivoOS builds upon the pioneering open-source **[tiann/iDroid](https://github.com/tiann/iDroid)** architecture (licensed under **GPL-3.0-or-later**). We express our gratitude to the original creators and contributors of iDroid for their groundbreaking work on XNU userspace translation (`libikernel.so`) and Metal-to-Vulkan graphics pipelines (`libgpuhost.so`, `libreims_vgpu.so`).

---

## 🚀 What's New & Changes Introduced in SjivoOS

SjivoOS enhances and modernizes the upstream iDroid architecture with significant modifications:

1. **Modern Jetpack Compose Material 3 UI:**
   - Replaced classic Android XML views with a sleek, premium **Dark Obsidian** UI.
   - Added a dedicated **"Spec" (Device Specification)** hardware HUD tab.
   - Completely removed legacy hardware profile selection tabs in favor of transparent, automatic hardware adaptation.

2. **Complete 13 IPC Bridges:**
   - Fully wired and active Unix domain sockets and pipes for:
     1. **Panel Link** (`panel.sock`) — Zero-copy display & touch.
     2. **Audio Link** (`audio.sock`) — PCM audio streaming with 32-bit float and 16-bit int support (`AudioTrack`).
     3. **Battery Link** (`battery.sock`) — Live battery percentage, voltage, and charging state.
     4. **Network Link** (`network-v4`, `network-dns`) — IPv4 routing and DNS resolver.
     5. **Wi-Fi Link** (`wifi.sock`) — Live SSID, RSSI, and link properties.
     6. **Cellular Link** (`cellular.sock`) — SIM card state, carrier name, and MCC/MNC.
     7. **Bluetooth Link** (`bluetooth.sock`) — Bluetooth adapter state.
     8. **Haptic Link** (`haptic.sock`) — Linear actuator and vibration feedback.
     9. **Torch Link** (`torch.sock`) — Device flashlight control.
     10. **Location Link** (`location.sock`) — GPS coordinates.
     11. **Clipboard Link** (`clipboard.txt`) — Host/guest text clipboard sharing.
     12. **Microphone Link** (`mic.sock`) — Real-time host microphone recording (`AudioRecord`).
     13. **Gamepad Link** (`gamepad.sock`) — Physical Bluetooth/USB gamepads (MFi controller bridge).

3. **Persistent Public IPSW Storage:**
   - IPSW firmware files are stored in public storage (`/sdcard/Download/SjivoOS/` or MicroSD `SjivoOS_SD`) so **they are never deleted when uninstantiating or uninstalling the app**.
   - Automatic scanning on startup restores previously downloaded firmwares instantly.
   - Native Android SAF Folder Confirmation (`OpenDocumentTree`) for modern Android (10–17).

4. **Universal Hardware Adaptation (Zero Vendor Bias):**
   - Automatically detects any Android device (Samsung, Google Pixel, Xiaomi, OnePlus, Motorola, Huawei) and SoC (Snapdragon / Adreno, Kirin / Mali, Exynos, Tensor, MediaTek).
   - Intelligent GPU backend routing (Mesa Turnip for Adreno, Mesa PanVK for Mali, System Vulkan, or Software CPU).

5. **Advanced Diagnostics & Comprehensive ZIP Exporter:**
   - 1-click diagnostics ZIP exporter packaging `raport.txt`, all root kernel logs (`ikernel.log`, `gpu-host.log`, `fwprep.log`), **all 8 bridge logs** (`bridges/*.log`), and complete system hardware telemetry (`system_info.txt` with `/proc/cpuinfo`).

6. **Boot Animations & Custom Kernel Arguments:**
   - 5 boot splash animation styles (Sjivo Neon Glow, Apple Classic, Cyberpunk Matrix, iOS Dynamic Wave, Minimal).
   - Custom `ikernel.args` text editor directly inside the Virtualization engine tab.

---

## 📦 Installation
Download `SjivoOS-v0.2-beta.apk` from the releases or build locally:
```bash
adb install -r SjivoOS-v0.2-beta.apk
```

---
*Created by SJIVO · TikTok [@sjivo2006.techtok](https://www.tiktok.com/@sjivo2006.techtok)*
