# Android SMB Server App — Project Specification

## Összefoglalás

Egy Android alkalmazás, amely a telefon egy kiválasztott mappáját SMB (Server Message Block) protokollon keresztül osztja meg a helyi hálózaton. A PC-ről a mappa hálózati meghajtóként csatlakoztatható (`\\<telefon-IP>\share`), és natív fájlkezelővel kezelhető (másolás, mozgatás, törlés).

---

## Technikai követelmények

- **Nyelv:** Kotlin
- **UI:** Jetpack Compose
- **Minimum SDK:** API 26 (Android 8.0)
- **Target SDK:** API 34+
- **Build system:** Gradle (Kotlin DSL)
- **Fájlhozzáférés:** Storage Access Framework (SAF) — Play Store kompatibilis
- **Protokoll:** SMB (Server Message Block)

---

## Függőségek (dependencies)

### `app/build.gradle.kts`

```kotlin
dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // SMB szerver
    implementation("eu.agno3.jlan:jlan-smb:0.9.9")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
```

> **Megjegyzés:** Ha a Jlan library nem érhető el Maven-en, alternatívaként használd a **`minidav`** WebDAV könyvtárat, vagy implementáld az SMB szervert a **`java.net.ServerSocket`** alapú saját megoldással (lásd lent).

---

## Projektstruktúra

```
app/src/main/
├── AndroidManifest.xml
└── kotlin/com/example/smbserver/
    ├── MainActivity.kt
    ├── ui/
    │   └── MainScreen.kt
    ├── service/
    │   └── SmbServerService.kt
    ├── smb/
    │   └── SmbServerEngine.kt
    └── util/
        └── FileAccessHelper.kt
```

---

## AndroidManifest.xml

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE" />

    <application
        android:allowBackup="true"
        android:label="SMB Server"
        android:theme="@style/Theme.SmbServer">

        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".service.SmbServerService"
            android:foregroundServiceType="dataSync"
            android:exported="false" />

    </application>
</manifest>
```

---

## Komponensek részletesen

### 1. `FileAccessHelper.kt`

**Feladata:** SAF (Storage Access Framework) segítségével kezeli a fájlrendszer hozzáférést.

**Implementálandó funkciók:**
- `openDirectoryPicker(launcher: ActivityResultLauncher<Uri?>)` — megnyitja a rendszer mappaválasztó dialógusát
- `getUriPermission(context: Context, uri: Uri)` — tartós hozzáférési jogot kér (`takePersistableUriPermission`)
- `listFiles(context: Context, uri: Uri): List<DocumentFile>` — listázza a mappa tartalmát
- `readFile(context: Context, uri: Uri): InputStream` — fájl olvasása
- `writeFile(context: Context, parentUri: Uri, name: String, data: InputStream)` — fájl írása
- `deleteFile(context: Context, uri: Uri): Boolean` — fájl törlése
- `createDirectory(context: Context, parentUri: Uri, name: String): Uri?` — könyvtár létrehozása

**Fontos:** A `DocumentFile.fromTreeUri()` használata kötelező SAF-os URI-khoz.

---

### 2. `SmbServerEngine.kt`

**Feladata:** Az SMB szerver logikája. A kiválasztott SAF URI-t SMB share-ként tálalj a hálózaton.

**Megközelítés — ha Jlan nem elérhető:**

Implementálj egy egyszerűsített SMB2 szervert `ServerSocket`-tel, vagy használj **WebDAV**-ot fallback-ként (`NanoHTTPD` alapon), amelyet Windows szintén képes hálózati meghajtóként csatlakoztatni.

**Implementálandó:**
```kotlin
class SmbServerEngine(
    private val context: Context,
    private val sharedUri: Uri,
    private val port: Int = 445
) {
    fun start()
    fun stop()
    fun isRunning(): Boolean
}
```

**SMB share neve:** `"PhoneShare"` (fix, a felhasználónak nem kell konfigurálni)

**Hitelesítés:** Nincs — vendég/anonymous hozzáférés

---

### 3. `SmbServerService.kt`

**Feladata:** Foreground Service, amely a háttérben futtatja az SMB szervert.

```kotlin
class SmbServerService : Service() {

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_URI = "EXTRA_URI"
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "smb_server_channel"
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int
    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification()  // notification kötelező
    private fun stopSelf()
}
```

**Értesítés tartalma:**
- Ikon: hálózat ikon
- Cím: "SMB Server fut"
- Szöveg: "Csatlakozz: \\\\<IP>\\PhoneShare"
- Akció gomb: "Leállítás"

---

### 4. `MainScreen.kt` (Compose UI)

**Képernyő elemei:**

```
┌─────────────────────────────────┐
│         SMB File Server         │
│                                 │
│  [Mappa kiválasztása]           │
│  Kiválasztott: /storage/...     │
│                                 │
│  ┌─────────────────────────┐    │
│  │  Szerver: LEÁLLÍTVA     │    │
│  │  IP: 192.168.1.42       │    │
│  │  Port: 445              │    │
│  │  Share: \\IP\PhoneShare │    │
│  └─────────────────────────┘    │
│                                 │
│  [SZERVER INDÍTÁSA]             │
│                                 │
│  PC-n: Map network drive →      │
│  \\192.168.1.42\PhoneShare      │
└─────────────────────────────────┘
```

**State kezelés:**
```kotlin
data class ServerUiState(
    val isRunning: Boolean = false,
    val selectedUri: Uri? = null,
    val selectedPath: String = "Nincs kiválasztva",
    val ipAddress: String = "",
    val port: Int = 445
)
```

---

### 5. `MainActivity.kt`

**Feladata:**
- Compose host
- SAF launcher regisztrálása (`rememberLauncherForActivityResult`)
- Service indítása/leállítása
- IP cím lekérése WiFi-ről (`WifiManager`)

**IP lekérése:**
```kotlin
fun getLocalIpAddress(context: Context): String {
    val wifiManager = context.applicationContext
        .getSystemService(Context.WIFI_SERVICE) as WifiManager
    val ip = wifiManager.connectionInfo.ipAddress
    return String.format(
        "%d.%d.%d.%d",
        ip and 0xff,
        ip shr 8 and 0xff,
        ip shr 16 and 0xff,
        ip shr 24 and 0xff
    )
}
```

---

## SMB Library alternatívák (prioritás sorrendben)

| Library | Maven | Nehézség | Megjegyzés |
|---------|-------|----------|------------|
| **Jlan** | `eu.agno3.jlan:jlan-smb` | Közepes | Legjobb opció, ha elérhető |
| **smbj** (kliens+szerver) | `com.hierynomus:smbj` | Nehéz | Főleg kliens, szerver mód limitált |
| **NanoHTTPD + WebDAV** | `org.nanohttpd:nanohttpd` | Könnyű | Fallback: WebDAV, Windows map-elhető |

> **Ha Jlan nem elérhető Maven-en:** Használd a NanoHTTPD + WebDAV megközelítést. Windows 10/11-en a WebDAV szintén map-elhető hálózati meghajtóként (`Map network drive` → `http://192.168.x.x:8080/`).

---

## Fejlesztési sorrend

1. `build.gradle.kts` — dependencies hozzáadása, Gradle sync
2. `AndroidManifest.xml` — permissions és service deklaráció
3. `FileAccessHelper.kt` — SAF wrapper
4. `SmbServerEngine.kt` — szerver logika (Jlan vagy WebDAV)
5. `SmbServerService.kt` — foreground service
6. `MainScreen.kt` — Compose UI
7. `MainActivity.kt` — összekötés

---

## Tesztelés

**Android oldalon:**
- Futtatás fizikai eszközön (emulátor nem látja a helyi hálózatot)
- Mappa kiválasztása SAF dialógusból
- Szerver indítása → értesítés megjelenik

**PC oldalon (Windows):**
```
Win + R → \\<telefon-IP>\PhoneShare
```
vagy:
```
Fájlkezelő → Jobb klikk "This PC" → Map network drive
→ Folder: \\<telefon-IP>\PhoneShare
```

---

## Ismert korlátok

- Android 10+ esetén a `Download` mappa SAF-on keresztül elérhető, de egyes rendszermappák nem
- Az SMB 445-ös port Androidon root nélkül nem mindig köthető — alternatív port (pl. 8445) használata esetén a PC-n: `\\IP@8445\PhoneShare`
- Háttérben futás: Doze mode korlátozhatja, `PARTIAL_WAKE_LOCK` szükséges lehet hosszú futáshoz

---

## Megjegyzések Claude Code-nak

- Minden komponenst lépésről lépésre implementálj, ne egyszerre
- Ha a Jlan library Maven-ről nem tölthető le, automatikusan válts WebDAV (NanoHTTPD) megközelítésre és jelezd
- A SAF URI-t mindig `DocumentFile.fromTreeUri()` segítségével kezeld, soha ne konvertáld fájlrendszer path-ra
- Teszteld a Gradle szinkront minden dependency hozzáadása után mielőtt továbblépnél
