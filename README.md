# StockTani - Sistem Manajemen Stok Pupuk

Aplikasi manajemen stok pupuk dengan frontend **Scala.js** dan backend **Python (Flask + SQLite)**.

---

## Prasyarat
- **Python 3.10+**
- **Java (JDK) & sbt** *(opsional, hanya dibutuhkan jika kamu mengedit kode `.scala`)*

---

## Cara Menjalankan (Pertama Kali Clone / Pull)

### 1. Jalankan Backend (Python + SQLite)
Buka terminal di folder utama `stocktani`, lalu jalankan perintah berikut:

```powershell
cd backend
python -m venv venv
.\venv\Scripts\python.exe -m pip install -r requirements.txt
.\venv\Scripts\python.exe app.py
```

Jika berhasil, akan muncul pesan:
`Running on http://127.0.0.1:5000`

Database `backend/stocktani.db` akan otomatis dibuat saat server pertama kali dijalankan. **Biarkan terminal ini tetap menyala** selama menggunakan aplikasi.

---

### 2. Buka Frontend (Web)
1. Buka file `Index.html` di browser (bisa klik dua kali `Index.html` atau buka lewat ekstensi *Live Server* di VS Code).
2. Login menggunakan akun default:
   - **Username:** `owner`
   - **Password:** `stocktani123`
3. Jika saat pertama kali dibuka daftar produk masih kosong, klik tombol **Reset Data** di pojok kanan atas untuk mengisi data contoh awal ke database SQLite.

---

## Jika Mengubah Kode Scala (`Main.scala` / `src/`)
Setiap kali selesai mengedit file `.scala`, compile ulang agar `main.js` ter-update:

```powershell
sbt fastLinkJS
```
Lalu refresh `Index.html` di browser.
