# SjivoOS v0.2 beta vs. Official tiann/iDroid APK — Comprehensive Architectural Comparison

Ten dokument przedstawia szczegółowe, kompleksowe porównanie architektury, silnika, bibliotek natywnych, mostków IPC oraz interfejsu użytkownika pomiędzy oficjalną aplikacją **tiann/iDroid** a stworzonym przez nas środowiskiem **SjivoOS v0.2 beta**.

---

## 1. Architektura i Jądro (Engine & Execution)

| Komponent | tiann/iDroid (Oficjalny) | SjivoOS v0.2 beta | Status / Zgodność |
| :--- | :--- | :--- | :--- |
| **Identyfikator Pakietu** | `dev.idroid.panel` (lub zmienny) | `com.aistudio.sjivoos.krmvxa` | Unikalny identyfikator SJIVO (zgodny z TRADEMARKS.md) |
| **Metoda Wirtualizacji** | Natywny sjikernel (`libikernel.so`) przez seccomp | Natywny sjikernel (`libikernel.so`) przez seccomp | **100% Zgodności** (Te same binaria ARM64) |
| **Wsparcie Androida** | Android 10 – 14 | Android 8.0 (API 26) do Android 17 (API 37) | **Rozszerzone wsparcie** w SjivoOS |
| **Automatyczna Detekcja SoC** | Podstawowe dopasowanie | Zaawansowana uniwersalna detekcja (Snapdragon, Kirin, Exynos, Tensor) | **Usprawnione w SjivoOS** |

---

## 2. Biblioteki Natywne (`lib/arm64-v8a/`)

Obie aplikacje pakują ten sam zestaw 14 natywnych bibliotek ELF ARM64 z wydania beta 648bf35:

| Biblioteka | Rola w systemie | Status w SjivoOS |
| :--- | :--- | :--- |
| `libikernel.so` | Jądro XNU, emulacja syscalli `svc #0x80`, Mach IPC | **Zintegrowane** (z parserem `ikernel.args`) |
| `libgpuhost.so` | Proces hosta GPU obsługujący Metal → Vulkan | **Zintegrowane** (z logowaniem `-v` i trybami PanVK/Turnip) |
| `libreims_vgpu.so` | Translator shaderów Metal do SPIR-V (reims-vgpu) | **Zintegrowane** |
| `libreims_vgpu_compile.so` | Kompilator shaderów SPIR-V | **Zintegrowane** |
| `libfwprep.so` | Rozpakowywanie obrazów IPSW/AEA/APFS i budowa dyld cache | **Zintegrowane** (z awaryjnym fallbackiem 16MB) |
| `libidroidpanel.so` | JNI DisplayLink do prezentacji klatek SurfaceFlinger | **Zintegrowane** |
| `libidroidrelay.so` | Przekazywanie ramek między hostem GPU a oknem | **Zintegrowane** |
| `libidroid_vulkan.so` | Warstwa wyboru sterownika systemowego / PanVK / Turnip | **Zintegrowane** |
| `libvulkan_panfrost.so` | Mesa PanVK dla układów ARM Mali (Kirin) | **Zintegrowane** |
| `libvulkan_freedreno.so` | Mesa Turnip dla układów Qualcomm Adreno | **Zintegrowane** |
| `libfile_redirect_hook.so` | Hook przekierowania plików w przestrzeni użytkownika | **Zintegrowane** |
| `libgsl_alloc_hook.so` | Hook alokacji pamięci GPU | **Zintegrowane** |
| `libhook_impl.so` | Implementacja hooków systemowych | **Zintegrowane** |
| `libmain_hook.so` | Główny punkt wejścia hooków procesu | **Zintegrowane** |

---

## 3. Mostki Komunikacyjne IPC (13 Sockets)

| Nazwa Mostka | Plik gniazda / Pipe | Oficjalny iDroid | SjivoOS v0.2 beta |
| :--- | :--- | :--- | :--- |
| **Panel Link** | `panel.sock` | `PanelLink.java` | `PanelLink.java` + `DisplayLink.java` |
| **Audio Link** | `audio.sock` | `AudioLink.java` | `AudioLink.java` (32-bit float & 16-bit PCM) |
| **Battery Link** | `battery.sock` | `BatteryLink.java` | `IosBatteryBridge.kt` |
| **Network Link** | `network-v4`, `network-dns` | `NetworkLink.java` | `IosNetworkBridge.kt` |
| **Wi-Fi Link** | `wifi.sock` | `WifiLink.java` | `IosWifiBridge.kt` |
| **Cellular Link** | `cellular.sock` | `CellularLink.java` | `IosCellularBridge.kt` |
| **Bluetooth Link** | `bluetooth.sock` | `BluetoothLink.java` | `IosBluetoothBridge.kt` |
| **Haptic Link** | `haptic.sock` | `HapticLink.java` | `IosHapticBridge.kt` |
| **Torch Link** | `torch.sock` | `TorchLink.java` | `IosTorchBridge.kt` |
| **Location Link** | `location.sock` | `LocationLink.java` | `IosLocationBridge.kt` |
| **Clipboard Link** | `clipboard.txt` | `GuestClipboard.java` | `IosClipboardBridge.kt` |
| **Microphone Link**| `mic.sock` | `MicLink.java` | `IosMicrophoneBridge.kt` (AudioRecord 48kHz) |
| **Gamepad Link** | `gamepad.sock` | `Gamepad.java` | `IosGamepadBridge.kt` (Obsługa padów MFi) |

---

## 4. Przechowywanie Danych i IPSW

| Cecha | Oficjalny iDroid | SjivoOS v0.2 beta |
| :--- | :--- | :--- |
| **Lokalizator IPSW** | Wewnętrzny katalog sandbox (`context.filesDir`) | Publiczny folder `/sdcard/Download/SjivoOS/` lub MicroSD (`SjivoOS_SD`) |
| **Przetrwanie odinstalowania** | Pliki IPSW kasowane przy odinstalowaniu | **Pliki zachowane** (nie usuwają się przy odinstalowaniu) |
| **Automatyczny skaner** | Wymaga ponownego wskazania | **Automatycznie skanuje** foldery publiczne przy starcie |
| **Zatwierdzanie folderu (Android 10+)**| Brak | **Natywny SAF (`OpenDocumentTree`)** z uprawnieniami zapisu |

---

## 5. Interfejs Użytkownika (UI & UX)

| Element UI | Oficjalny iDroid | SjivoOS v0.2 beta |
| :--- | :--- | :--- |
| **Styl Graficzny** | Klasyczne widoki Android XML / Material 2 | Nowoczesny **JetBrains Compose Material 3** (Dark Obsidian) |
| **Zakładka Specyfikacja** | Brak | **Dedykowana zakładka „Spec”** z pełną telemetrią i probami |
| **Profile Sprzętowe** | Ręczny wybór w menu | **Całkowicie usunięte z UI** (pełna auto-adaptacja w tle) |
| **Animacje Rozruchu** | Pojedyncza animacja | **5 stylów do wyboru** (Sjivo Neon, Apple Classic, Cyberpunk, Dynamic Wave, Minimal) |
| **Diagnostyka i Logi** | Podstawowe logi | **1-klikowy eksport ZIP** (zawiera raport, ikernel.log, gpu-host.log, wszystkie 8 logów mostków oraz `system_info.txt`) |

---

## Wniosek
**SjivoOS v0.2 beta** integruje **100% oryginalnych binariów i architekturę gniazd tiann/iDroid**, wzbogacając je o nowoczesny interfejs JetBrains Compose Material 3, uniwersalne wsparcie dla wszystkich marek telefonów (bez faworyzowania Huawei), trwały publiczny magazyn IPSW (odporny na czyszczenie przy odinstalowaniu), pełne wsparcie dla 13 mostków IPC oraz zaawansowane narzędzia diagnostyczne.
