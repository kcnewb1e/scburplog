# SCBurpLogs v.1

> **Free alternative to Burp Suite Pro's Save Project feature** — built for Burp Suite Community users who need persistent HTTP session logging.

---

## The Problem

Burp Suite **Community Edition** does not support saving projects. Every time you close Burp, your entire HTTP history — all requests, responses, headers, and bodies — is gone permanently.

Burp Suite **Pro** solves this with project files, but it costs **$449/year**.

**SCBurpLogs** bridges this gap with a free, open-source Burp extension.

---

## Screenshot

![SCBurpLogs in action](hasil.png)

---

## What It Does

SCBurpLogs captures every HTTP request and response passing through Burp (Proxy, Repeater, etc.), lets you save them to a portable JSON file, and reload them in any future Burp session — all from a dedicated tab inside Burp itself.

```
Sesi hari ini                          Sesi besok
─────────────────                      ─────────────────
Buka Burp Community                    Buka Burp Community
       │                                      │
Browse & test target          Load session dari file .json
       │                                      │
Request otomatis ter-log       History muncul kembali di tab
       │                                      │
Save Session → .json file      Review, filter, Send to Repeater
       │
Tutup Burp (history hilang
dari Burp, tapi aman di file)
```

---

## Features

| Feature | Keterangan |
|---|---|
| **Auto-capture** | Semua request+response (Proxy & Repeater) ter-log otomatis |
| **Full request log** | Headers + body lengkap, tidak ada yang terpotong |
| **Save Session** | Export ke file `.json` dengan nama bertimestamp |
| **Load Session** | Import file `.json` → history muncul kembali di tab |
| **Auto Save** | Simpan otomatis setiap 30 menit ke folder yang sama (toggle on/off) |
| **Send to Repeater** | Right-click entry → langsung kirim ke Repeater tab |
| **Copy URL** | Right-click entry → copy URL ke clipboard |
| **Source column** | Tabel menampilkan sumber request: Proxy / Repeater / dll |
| **Professional Mode** | Cosmetic spoof: ganti tampilan Burp jadi Pro edition (opsional) |

---

## Comparison

| | Burp Community | Burp Pro | **SCBurpLogs** |
|---|:---:|:---:|:---:|
| Save HTTP history | ❌ | ✅ | ✅ |
| Load past sessions | ❌ | ✅ | ✅ |
| Full request + response | ✅ | ✅ | ✅ |
| Auto-save | ❌ | ✅ | ✅ |
| Send to Repeater from history | ✅ | ✅ | ✅ |
| Portable session file | ❌ | ❌ (proprietary) | ✅ (JSON) |
| Cost | Free | $449/year | **Free** |

---

## Installation

### Requirements

- Burp Suite Community Edition (2023.x or newer)
- Java 17+ (JDK for building, JRE for running Burp)

### Build from Source

```bash
# Clone
git clone https://github.com/youruser/scburplog.git
cd scburplog

# Install JDK if needed
sudo apt install default-jdk

# Build (downloads dependencies automatically)
bash build.sh

# Output: build/libs/scburplog.jar
```

### Load in Burp

1. Buka **Burp Suite Community**
2. Pergi ke **Extender** → **Extensions** → **Add**
3. Extension type: **Java**
4. Pilih file `build/libs/scburplog.jar`
5. Klik **Next** → tab **SCBurpLogs** muncul di toolbar Burp

---

## Usage

### Capture & Save

1. Load extension → tab **SCBurpLogs** muncul
2. Mulai browsing / testing target seperti biasa
3. Semua request otomatis muncul di tabel SCBurpLogs
4. Klik **Save Session** → pilih folder → file tersimpan sebagai `scburplogs_20260308_142530.json`
5. Tutup Burp — file sudah aman

### Load Session

1. Buka Burp lagi (session berikutnya)
2. Load extension
3. Klik **Load Session** → pilih file `.json`
4. History dari sesi sebelumnya muncul kembali
5. Klik entry → lihat full request + response
6. Right-click → **Send to Repeater** untuk replay

### Auto Save

- Checkbox **Auto Save (30 min)** di toolbar — default **ON**
- Setiap 30 menit, extension otomatis save ke folder yang sama dengan save manual terakhir
- File diberi nama `scburplogs_autosave_20260308_143000.json`
- Jika belum pernah save manual, auto-save ke home directory (`~/`)

### Professional Mode (Cosmetic)

Fitur opsional yang mengubah tampilan Burp Suite Community menjadi terlihat seperti versi Professional.

1. Klik tombol **⚙ Settings** di toolbar
2. Centang **"Make Burp look like Professional edition"**
3. Isi nama di field **"Licensed to:"**
4. Lihat preview title sebelum apply:
   ```
   Burp Suite Professional v2024.9.5 - licensed to YourName
   ```
5. Klik **Apply**

**Yang berubah saat aktif:**
- Window title Burp → `Burp Suite Professional vX.X.X - licensed to [nama]`
- Window icon → logo Pro (biru)

**Untuk menonaktifkan:** buka Settings kembali → uncheck → Apply. Title dan icon kembali ke original.

> **Note:** Fitur ini murni kosmetik di local machine. Tidak ada fitur Pro yang di-unlock. Versi Burp yang tampil diambil otomatis dari title window asli.

---

## Session File Format

File disimpan sebagai JSON standar — bisa dibuka dengan text editor, diparse dengan script, atau diproses dengan tool lain.

```json
{
  "version": "1.0",
  "created": "2026-03-08T14:25:30",
  "entries": [
    {
      "id": 1,
      "timestamp": "2026-03-08T14:10:05",
      "method": "POST",
      "url": "https://target.com/api/login",
      "host": "target.com",
      "scheme": "https",
      "port": 443,
      "statusCode": 200,
      "source": "Proxy",
      "rawRequest": "<base64>",
      "rawResponse": "<base64>"
    }
  ]
}
```

> `rawRequest` dan `rawResponse` disimpan sebagai **Base64** dari raw bytes asli — menjaga integritas data termasuk HTTP/2 requests dan binary content.

---

## Project Structure

```
scburplog/
├── build.sh                          # Build script (no Gradle/Maven needed)
├── build.gradle                      # Optional: Gradle build
├── hasil.png                         # Screenshot
├── logo_pro.png                      # Pro mode icon (bundled in JAR)
└── src/main/java/com/scburplog/
    ├── BurpLogExtension.java         # Entry point (implements BurpExtension)
    ├── LogEntry.java                 # Data model per request
    ├── SessionFile.java              # JSON wrapper (version + entries)
    ├── SessionManager.java           # Save/load JSON via Gson
    ├── HttpLogger.java               # Montoya API HTTP handler
    ├── LoggerTab.java                # UI tab + auto-save scheduler
    └── ProAppearanceManager.java     # Professional mode (cosmetic)
```

---

## Tech Stack

- **Language**: Java 17
- **API**: [Burp Montoya API](https://portswigger.net/burp/extender/api/index.html) 2023.12.1
- **JSON**: Gson 2.10.1
- **Storage**: JSON flat file (Base64-encoded raw bytes)

---

## License

MIT License — free to use, modify, and distribute.
