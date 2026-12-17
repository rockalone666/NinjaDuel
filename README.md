# Ninja Duel (Android)

Game Android sederhana (Kotlin + ViewBinding) tentang pertarungan ninja 1v1.

## Fitur
- **1v1 turn-based** (pemain vs musuh).
- Pemain mulai dengan **Tangan Kosong**.
- **Animasi serangan** sederhana (gerak/pulse/shake + teks efek).
- **Efek suara (SFX)** sederhana menggunakan `ToneGenerator` (tanpa file audio eksternal), bisa dimatikan lewat toggle.
- **Sistem koleksi**:
  - Menang melawan musuh = dapat hadiah sesuai level.
  - Hadiah bisa dipakai di pertarungan berikutnya.
- Progress otomatis tersimpan (`SharedPreferences`): level, menang/kalah, koleksi, item yang dipakai.

## Mode Level
### Level 1–10: Alat Ninja
- Lawan ninja yang membawa alat ninja.
- Hadiah kemenangan: **senjata** (masuk koleksi).
- Contoh: Kunai, Shuriken, Senbon, Tantō, Makibishi, Nunchaku, Tekko-Kagi, Kusarigama, Kyoketsu Shoge, Katana.

### Level 11–20: Jurus Ninja
- Lawan ninja master yang bisa memakai jurus.
- Hadiah kemenangan: **jurus ninja** (masuk koleksi).
- Pemain bisa memakai jurus saat punya cukup chakra.

### Level 21–29: Monster Berekor (Ekor 1–9)
- Lawan monster berekor (Jūbi/tailed beast theme).
- Level 21 = ekor 1, ..., Level 29 = ekor 9.
- Hadiah kemenangan: **menjinakkan monster**.
- Monster jinak bisa dipilih dan **dipanggil 1x per pertarungan** untuk serangan besar.

## Aksi Pemain
- **Serang**: serangan senjata.
- **Jurus**: serangan jurus (butuh chakra).
- **Panggil Monster**: summon monster jinak (1x per battle, butuh chakra).
- **Fokus (+HP)**: pulihkan HP + tambah chakra (musuh tetap menyerang).

## Struktur Kode
- `app/src/main/java/com/example/ninjaduel/Models.kt` — data senjata, jurus, monster, level
- `app/src/main/java/com/example/ninjaduel/GameManager.kt` — logika game, reward, progress
- `app/src/main/java/com/example/ninjaduel/SoundManager.kt` — efek suara sederhana
- `app/src/main/java/com/example/ninjaduel/MainActivity.kt` — UI + animasi
- `app/src/main/res/layout/activity_main.xml` — layout

## Cara Build & Jalankan
1. Buka folder `NinjaDuel` di **Android Studio**.
2. Tunggu Gradle sync selesai.
3. Jalankan di emulator/device Android (minSdk 24).

## Catatan Pengembangan
- SFX saat ini pakai `ToneGenerator` agar langsung jalan tanpa aset audio. Jika ingin suara lebih keren, tambahkan file `.wav/.mp3` ke `res/raw/` lalu mainkan via `SoundPool`.
- Mode level saat ini tamat di level 29 lalu bisa lanjut siklus dari level 1 (koleksi tetap).
