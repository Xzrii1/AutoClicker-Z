<p align="center">
  <img src="app/src/main/res/drawable/ic_launcher.jpg" width="180" alt="Clicker Bot Zrexx logo">
</p>

<h1 align="center">Clicker Bot Zrexx</h1>

<p align="center">
  <strong>Android auto clicker &amp; swipe bot</strong><br>
  Jetpack Compose · Accessibility gestures · Floating overlay · Room profiles · Offline · No ads
</p>

<p align="center">
  <a href="AutoClickerPro-app-debug.apk"><strong>Download debug APK</strong></a>
  · <a href="https://github.com/Xzrii1">Developer Xzrii1</a>
  · <a href="https://github.com/Xzrii1/AutoClicker-Z">GitHub repository</a>
</p>

<p align="center">
  <code>com.autoclicker.pro</code> · API 26+ · Kotlin · Android 15 ready · Open source
</p>

**Clicker Bot Zrexx** adalah aplikasi Android native untuk membuat dan menjalankan sesi gestur otomatis **CLICK** dan **SWIPE**. Aplikasi ini memakai Jetpack Compose, Android Accessibility Service, floating overlay, Room, Hilt, dan Kotlin Coroutines.

Aplikasi ini **gratis, open-source, offline, tanpa iklan, analytics, billing, atau permission internet**.

## Download APK

**[Unduh AutoClickerPro-app-debug.apk](AutoClickerPro-app-debug.apk)** — debug APK siap install.

Link download langsung: https://github.com/Xzrii1/AutoClicker-Z/raw/main/AutoClickerPro-app-debug.apk

> Ini debug APK untuk testing, bukan release APK. Android memerlukan izin **Install unknown apps**. Jika sudah menginstal keystore signature lain dengan package `com.autoclicker.pro`, uninstall versi lama terlebih dahulu.

## Fitur

### Gestur & siklus

- **Klik** dan **swipe** berurutan dengan posisi presisi; node dapat ditempatkan/digeser bebas.
- Durasi gestur, jeda setelah setiap gestur, dan `repeatCount`.
- Urutan aksi `1, 2, 3, ...`; pengulangan satu node selesai sebelum lanjut ke node berikutnya.
- **Unlimited loop** (`0`) atau jumlah siklus penuh `N`.
- Countdown sebelum memulai (`0..3600` detik).
- Auto-stop timer (`0` = nonaktif, `>0` menit).
- Global start, pause/resume, stop, dan emergency stop.
- Nilai durasi, jeda, pengulangan, posisi, dan konfigurasi dibatasi/dinormalisasi agar valid.

### Floating Control Bar & target node

- Floating bar ramping **52.dp**, **RoundedCornerShape(8.dp)**, border `1.dp`, draggable, collapsible.
- Tombol **Play/Pause**, **Tambah Klik (+)**, **Tambah Swipe**, **Hapus Terakhir (-)**, **Save/Load Profil**, **Tutup Overlay**.
- **Save custom name**: tombol Save membuka panel `NAMA PROFIL`; nama profil bisa diubah sebelum `SIMPAN`/`UPDATE`; `BATAL`.
- **Status saved/unsaved**: `TERSIMPAN` / `BELUM TERSIMPAN`; perubahan node/profil menandai `BELUM`, status `TERSIMPAN` hanya ditetapkan setelah repository berhasil menyimpan; `UPDATE` memakai nama custom pada profil aktif.
- Tombol **Hide/Unhide Klik & Swipe**: sembunyikan atau tampilkan kembali **node target orange** untuk CLICK + SWIPE, termasuk `1`, `1A/1B`, `2`, `2B`, ... dan garis/panah connector; **menu + Klik/+ Swipe dan kontrol Floating Bar tetap tersedia**; setting/data node tidak dihapus.
- Node target presisi diameter **46.dp**, ring **2.dp** `#FF5500`, crosshair, nomor monospace.
- Node klik: `1`, `2`, `3`, ...
- Node swipe: `1A` → `1B`, `2A` → `2B`, ... dengan garis + panah.
- Drag posisi node klik/swipe.
- Tap node untuk mengedit `durationMs`, `delayAfterMs`, `repeatCount`, atau hapus node.
- Untuk dispatch gestur, overlay node dibuat `FLAG_NOT_TOUCHABLE`, lalu `FLAG_NOT_TOUCHABLE` dihapus kembali di `onCompleted` dan `onCancelled` agar sentuhan sintetis menembus node dan klik pengguna tetap berjalan.

### Anti-deteksi / humanizer

Opsi anti-deteksi bersifat tambahan dan memiliki batas aman:

- Random delay maksimal `0..10000` ms.
- Random duration maksimal `0..5000` ms.
- Random position radius `0..200` px.
- Polar randomization:
  - `r = radius × sqrt(random)`
  - `theta = 2π × random`
  - hasil posisi di-clamp ke area layar.
- Swipe memakai **quadratic Bézier**; titik kontrol digeser kecil ke arah tegak lurus dengan faktor acak `-0.08..0.08`.
- Jitter durasi/delay ditambahkan dalam rentang `0..maxJitter`, hasil akhir minimal `1` ms.
- Durasi `StrokeDescription` selalu `>= 1`.

### Keamanan hardware (fail-safe)

- **Auto-stop saat layar HP mati** (`ACTION_SCREEN_OFF`, default ON), jika `stopOnScreenOff`.
- **Volume Bawah kill-switch** pada `KEYCODE_VOLUME_DOWN + ACTION_DOWN` saat `Running`, jika `stopOnVolumeDown`.
- **Auto-stop saat panggilan telepon masuk** (`CALL_STATE_RINGING`, default ON), jika `stopOnIncomingCall`.
  - `TelephonyCallback` pada Android API 31+.
  - `PhoneStateListener` pada Android API 26–30.
  - `SecurityException` ditangani; permission telepon bersifat opsional untuk mematikan akses, tetapi fitur memerlukan izin `READ_PHONE_STATE`.
- **Auto-stop pada `ACTION_SHUTDOWN`.**
- Accessibility service terputus → engine dihentikan.
- `emergencyStop(reason)` membatalkan job korutin, memulihkan touchable overlay, dan menghasilkan `EngineState.Stopped(reason)`.

### Profil tersimpan

- **Unlimited profiles**; satu profil bisa berisi semua aksi dan pengaturan.
- **1 Save = semua data**: posisi, urutan, tipe, durasi, jeda, repeat, loop, countdown, auto-stop, safety, anti-detect, nama.
- Save atomik memakai Room `@Transaction`.
- **Simpan**, **muat langsung dari Floating Bar**, **duplikasi**, **ganti nama**, **hapus**, **reset default**.
- **JSON export/import** memakai Android Storage Access Framework:
  - `ActivityResultContracts.CreateDocument`
  - `ActivityResultContracts.OpenDocument`
- JSON `@Serializable`, termasuk profil beserta semua aksi dan pengaturan.
- Import membuat profil baru dengan ID baru; ID database sesi tidak perlu dibawa antar perangkat.

### UI

- Jetpack Compose **100%**, tidak ada XML layout untuk Activity/Fragment/Overlay.
- Overlay memakai `ComposeView` + custom `LifecycleOwner` + `SavedStateRegistryOwner` + `ViewModelStoreOwner`.
- Tema **Obsidian Signal** (gelap, default) & **Drafting Paper** (terang).
- Palet warna, border `1.dp`, sudut `8.dp`, layout **Tactile Precision Utility / Industrial Instrument**.
- Tidak memakai gradient, shadow tebal, radius 28dp+, Google Fonts runtime, emoji label, atau iklan.
- Tipografi `FontFamily.SansSerif`, `FontFamily.Monospace`, `fontFeatureSettings = "tnum"` untuk angka.

## Dashboard

1. **PENGATURAN GESTUR BAWAAN**
   - Jeda antar gestur
   - Durasi klik/tahan
   - Durasi swipe
2. **KONTROL SIKLUS & TIMER**
   - Jumlah siklus loop
   - Waktu mulai tertunda
   - Auto-stop timer
3. **ANTI-DETEKSI (HUMANIZER)**
   - Aktifkan
   - Waktu tunda acak
   - Durasi acak
   - Radius posisi acak
4. **KEAMANAN HARDWARE (FAIL-SAFE)**
   - Auto-Stop saat layar HP mati
   - Volume Bawah kill-switch
   - Auto-Stop saat telepon masuk

Tombol utama:

- **TAMPILKAN OVERLAY** `#FF5500`, tinggi `54.dp`, radius `8.dp`
- **SEMBUNYIKAN OVERLAY** `#E53935`
- Tombol ini hanya menampilkan/menyembunyikan Floating Bar; **tidak memulai auto clicker**
- Auto clicker dimulai/dipause melalui **Play/Pause** di Floating Bar; hentikan via **Volume Bawah**, fail-safe, atau sesi selesai
- Navigation bar HP di-hide saat aplikasi dibuka; swipe dapat menampilkan sementara

Top bar:

- `[ AKTIF ]` / `[ MATI ]`
- toggle Dark/Light
- Profil Tersimpan
- Import/Export JSON
- Reset Default
- Judul `CLICKER BOT ZREXX`

## Kebutuhan

- Android **API 26 (Android 8.0)** hingga **API 35+**.
- Minimum SDK `26`; target & compile SDK `35`.
- Android SDK Platform **35**.
- Build Tools **35.0.0**.
- **JDK 17**.
- **Kotlin `2.0.21`**.
- **Android Gradle Plugin `8.7.2`**.
- **KSP `2.0.21-1.0.27`**.
- **Gradle `8.9`** (wrapper tersedia).
- SDK Command-line Tools, jika ingin install SDK dari terminal.

Dependency versi pasti tersedia di `gradle/libs.versions.toml`.

## Build

Clone repository:

```bash
git clone https://github.com/Xzrii1/AutoClicker-Z.git
cd AutoClicker-Z
```

Set `JAVA_HOME` ke JDK 17 dan `ANDROID_HOME`, atau buat `local.properties` (file ini **tidak di-commit**):

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export ANDROID_HOME="$HOME/android-sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
```

Install komponen SDK jika belum tersedia:

```bash
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

Build debug APK:

```bash
./gradlew assembleDebug
```

Build bersih:

```bash
./gradlew clean assembleDebug --no-daemon
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Build release (tanpa konfigurasi signing tambahan, output release tetap perlu ditandatangani sebelum distribusi):

```bash
./gradlew assembleRelease
```

> Gradle membutuhkan akses jaringan untuk mengunduh dependency/wrapper bila cache belum tersedia. **Aplikasi hasil build berjalan offline**; aplikasi itu sendiri tidak meminta permission `INTERNET`.

## Instalasi & permission

1. Install `app-debug.apk`.
2. Android meminta **Display over other apps / Tampil di atas aplikasi lain** (`SYSTEM_ALERT_WINDOW`) → izinkan.
3. Buka **Aksesibilitas** → aktifkan **Clicker Bot Zrexx**.
4. Android 13+: izinkan **Notifikasi** (`POST_NOTIFICATIONS`) jika diminta.
5. Untuk auto-stop panggilan masuk, berikan **Phone / Status telepon** (`READ_PHONE_STATE`) secara manual bila perangkat mewajibkan izin runtime.
6. **Restricted Settings (Android 13–15+)**: jika tombol aktifkan aksesibilitas terkunci karena aplikasi di-sideload, buka:
   ```text
   Info Aplikasi → menu tambahan → Izinkan pengaturan terbatas
   ```
   Setelah itu aktifkan layanan aksesibilitas. Pada versi Android/OEM tertentu istilah menu dapat sedikit berbeda.

Service memakai `android:foregroundServiceType="specialUse"` dan property:

```xml
android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE
```

dengan penjelasan **Automated UI accessibility gesture execution and floating overlay controller**, kompatibel Android 15+.

Konfigurasi aksesibilitas:

```xml
android:canPerformGestures="true"
android:canRetrieveWindowContent="false"
android:accessibilityFlags="flagDefault|flagRetrieveInteractiveWindows|flagRequestFilterKeyEvents"
```

## Cara pakai

1. Buka **Clicker Bot Zrexx**.
2. Tekan **TAMPILKAN OVERLAY**.
3. Beri nama profil.
4. Tambahkan node **Klik** atau **Swipe** dari Floating Bar, atau dari dashboard.
5. Drag node ke posisi tujuan. Untuk swipe, atur `A` (awal) dan `B` (akhir).
6. Edit durasi, jeda, dan pengulangan per node.
7. Atur loop, countdown, auto-stop, anti-deteksi, dan fail-safe.
8. Tekan **Play** di Floating Bar untuk memulai auto clicker.
9. Tekan **Pause/Resume**; hentikan dengan **Volume Bawah**, trigger fail-safe, atau tunggu sesi selesai.
10. Simpan profil; muat ulang kapan saja dari **Save/Load Profil** atau **Profil Tersimpan**.
11. Export/Import JSON untuk backup atau perangkat lain.

Gunakan hanya pada aplikasi/perangkat yang memang Anda kontrol dan patuhi ketentuan layanan serta hukum yang berlaku. Pengguna bertanggung jawab atas sesi otomatisasi yang dijalankan.

## Struktur project

```text
.
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── local.properties                 # lokal, ignored
├── gradlew
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── values/strings.xml
        │   ├── values/themes.xml
        │   └── xml/accessibility_service_config.xml
        └── java/com/autoclicker/pro/
            ├── AutoClickerApp.kt
            ├── di/AppModule.kt
            ├── domain/DomainModels.kt
            ├── domain/HumanizerMath.kt
            ├── data/DatabaseEntities.kt
            ├── data/AppDatabase.kt
            ├── data/ScriptRepository.kt
            ├── engine/GestureExecutionEngine.kt
            ├── engine/HardwareSafetyObserver.kt
            ├── service/AutoClickAccessibilityService.kt
            ├── service/OverlayManager.kt
            ├── util/SystemHelpers.kt
            └── ui/
                ├── MainActivity.kt
                ├── MainViewModel.kt
                └── DashboardComponents.kt
```

**Namespace / ApplicationId:** `com.autoclicker.pro`

## Arsitektur

- `AutoClickerApp`: `@HiltAndroidApp`.
- `AppModule`: Room + repository DI.
- `AppDatabase` / `ScriptDao`: tabel `script_profiles`, `gesture_actions`, FK `profileId → id`, `CASCADE`, transaction.
- `ScriptRepository`: atomic full save, profile management, JSON DTO, clamping, SAF I/O.
- `GestureExecutionEngine`: `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)`, `suspendCancellableCoroutine`, `dispatchGesture`, retry-free sequencing; **tidak memakai `Thread.sleep`**.
- `HumanizerMath`: randomization, clamp, jitter, swipe path.
- `OverlayManager`: floating bar + node overlays + edit panel + saved profiles + connector rendering.
- `AutoClickAccessibilityService`: `@AndroidEntryPoint`, gestures, key event, lifecycle, foreground, profile bridge.
- `HardwareSafetyObserver`: broadcasts + telephony.
- `SystemHelpers`: overlay, accessibility, notification, app details, restricted-settings guidance.
- `MainViewModel` / `MainActivity` / `DashboardComponents`: state + dashboard + reusable UI.

## `.gitignore`

Artifact lokal tidak di-commit, kecuali `AutoClickerPro-app-debug.apk` di root yang sengaja disertakan:

```text
.gradle/
.kotlin/
build/
app/build/
local.properties
*.aab
*.keystore
*.jks
```

## Kontribusi

1. Fork repository.
2. Buat branch fitur.
3. Jalankan `./gradlew clean assembleDebug`.
4. Pastikan tidak ada secret, `local.properties`, build output di `build/`, placeholder, atau permission tambahan yang tidak diperlukan.
5. Commit & push, lalu buka Pull Request.

## Tentang

- **Aplikasi:** Clicker Bot Zrexx
- **Developer / Dev:** `Xzrii1`
- **GitHub:** https://github.com/Xzrii1
- **Repository:** https://github.com/Xzrii1/AutoClicker-Z
- **Copyright © 2026 Xzrii1**
