# StockTani — Manajemen Stok Pupuk

Aplikasi web manajemen stok pupuk berbasis Scala.js (Laminar) + Flask/SQLite.

---

## Prasyarat

Pastikan sudah terinstall:

- **Java** (JDK 11+) — untuk menjalankan sbt
- **sbt** — build tool Scala
- **Python 3** — untuk backend Flask
- **VS Code** + ekstensi **Live Server** (ritwickdey.LiveServer)

---

## Cara Menjalankan

### 1. Install dependency Python (sekali saja)

Buka terminal di folder `stocktani/backend/`:

```bash
cd backend
pip install -r requirement.txt
```

---

### 2. Jalankan Backend (Flask)

Buka terminal baru, jalankan dari folder `stocktani/`:

```bash
cd backend
python app.py
```

Backend berjalan di `http://127.0.0.1:5000`. Biarkan terminal ini tetap terbuka.

---

### 3. Build Frontend (Scala.js)

Buka terminal baru di folder `stocktani/`, jalankan:

```bash
sbt fastLinkJS
```

Tunggu hingga muncul `[success]`. Proses ini otomatis meng-copy hasil build ke `js/main.js`.

> Setiap kali ada perubahan kode Scala, ulangi langkah ini.

---

### 4. Jalankan Frontend (Live Server)

Di VS Code:

1. Klik kanan file `Index.html` di Explorer
2. Pilih **"Open with Live Server"**
3. Browser otomatis membuka `http://127.0.0.1:5500/Index.html`

---

## Login

| Role  | Username | Password     |
|-------|----------|--------------|
| Owner | `owner`  | `stocktani123` |
| Kasir | `kasir1` | `kasir123`   |

---

## Fitur

| Halaman | Deskripsi | Akses |
|---------|-----------|-------|
| Produk  | Inventaris pupuk, tambah/hapus produk, filter & cari | Semua |
| Mutasi  | Catat stok masuk & keluar | Semua |
| Diskon  | Rekomendasi diskon berdasarkan kadaluarsa & kuantitas | Semua |
| Laba    | Estimasi laba & nilai aset gudang | Owner |
| Akun    | Kelola akun pengguna | Owner |

---

## Struktur Project

```
stocktani/
├── Index.html                        ← entry point frontend
├── js/main.js                        ← hasil build Scala.js (auto-generated)
├── Main.scala                        ← entry point Scala
├── build.sbt                         ← konfigurasi build
├── backend/
│   ├── app.py                        ← Flask API server
│   └── requirement.txt
└── src/main/scala/stocktani/
    ├── model/Models.scala
    ├── state/AppState.scala
    ├── api/ApiClient.scala
    ├── router/Router.scala
    ├── core/BusinessLogic.scala
    ├── components/
    │   ├── NavBar.scala
    │   └── NotifModal.scala
    └── pages/
        ├── LoginPage.scala
        ├── ProdukPage.scala
        ├── MutasiPage.scala
        ├── DiskonPage.scala
        ├── LabaPage.scala
        └── AkunPage.scala
```

---

## Troubleshooting

**Halaman hanya menampilkan "Memuat StockTani..."**
→ Pastikan sudah menjalankan `sbt fastLinkJS` dan file `js/main.js` ada.
→ Ketik ulang URL di address bar (jangan hanya refresh) untuk hindari cache browser.

**Login gagal / tombol tidak bereaksi**
→ Pastikan backend (`python app.py`) sudah berjalan di port 5000.

**`sbt fastLinkJS` error**
→ Pastikan Java dan sbt sudah terinstall. Cek dengan `java -version` dan `sbt --version`.
