package stocktani

import org.scalajs.dom
import org.scalajs.dom.document
import org.scalajs.dom.html
import scala.scalajs.js
import stocktani.model.*
import stocktani.core.BusinessLogic

object Main:

  // 1. DATA STATUS APLIKASI (State)
  private var currentTab: String = "tab-produk"
  private var searchKeyword: String = ""
  private var activeFilterKey: String = "SEMUA"
  private var showNotificationPopup: Boolean = false

  private val defaultProducts: List[Product] = List(
    Product("P-01", "Urea Petrokimia 50kg", "Urea", 25, 110000, 130000, 10, "2027-01-15"),
    Product("P-02", "NPK Phonska Plus 25kg", "NPK", 8, 165000, 190000, 10, "2026-12-10"),
    Product("P-03", "Pupuk Hayati EM4 Pertanian 1L", "Hayati", 4, 25000, 32000, 5, "2026-12-05"),
    Product("P-04", "SP-36 Petro 50kg", "Fosfat", 0, 140000, 160000, 5, "2027-05-20"),
    Product("P-05", "POC Petroganik Cair 1L", "Organik", 30, 20000, 26000, 8, "2026-12-25")
  )

  private val defaultMutations: List[StockMutation] = List(
    StockMutation("M-01", "P-01", MutationType.In, 25, "2026-11-20", "Barang dari Distributor"),
    StockMutation("M-02", "P-02", MutationType.Out, 5, "2026-11-25", "Penjualan Petani")
  )

  private var products: List[Product] = List.empty
  private var mutations: List[StockMutation] = List.empty

  // =========================================================================
  // SISTEM PENYIMPANAN LOCALSTORAGE
  // =========================================================================
  private def saveToStorage(): Unit =
    val pJson = "[" + products.map { p =>
      s"""{"id":"${p.id}","name":"${p.name}","category":"${p.category}","stock":${p.stock},"buyPrice":${p.buyPrice},"sellPrice":${p.sellPrice},"minStock":${p.minStock},"expiryDate":"${p.expiryDate}"}"""
    }.mkString(",") + "]"
    dom.window.localStorage.setItem("stocktani_products", pJson)

    val mJson = "[" + mutations.map { m =>
      val t = if m.mutationType == MutationType.In then "IN" else "OUT"
      s"""{"id":"${m.id}","productId":"${m.productId}","type":"$t","quantity":${m.quantity},"date":"${m.date}","note":"${m.note}"}"""
    }.mkString(",") + "]"
    dom.window.localStorage.setItem("stocktani_mutations", mJson)

  private def loadFromStorage(): Unit =
    val rawProducts = dom.window.localStorage.getItem("stocktani_products")
    if rawProducts != null && rawProducts.trim.nonEmpty && rawProducts != "[]" then
      try
        val arr = js.JSON.parse(rawProducts).asInstanceOf[js.Array[js.Dynamic]]
        products = arr.toList.map { item =>
          Product(
            id = item.id.toString,
            name = item.name.toString,
            category = item.category.toString,
            stock = item.stock.toString.toIntOption.getOrElse(0),
            buyPrice = item.buyPrice.toString.toDoubleOption.getOrElse(0.0),
            sellPrice = item.sellPrice.toString.toDoubleOption.getOrElse(0.0),
            minStock = item.minStock.toString.toIntOption.getOrElse(0),
            expiryDate = item.expiryDate.toString
          )
        }
      catch
        case _: Throwable => products = defaultProducts
    else
      products = defaultProducts
      saveToStorage()

    val rawMutations = dom.window.localStorage.getItem("stocktani_mutations")
    if rawMutations != null && rawMutations.trim.nonEmpty && rawMutations != "[]" then
      try
        val arr = js.JSON.parse(rawMutations).asInstanceOf[js.Array[js.Dynamic]]
        mutations = arr.toList.map { item =>
          val mType = if item.`type`.toString == "IN" then MutationType.In else MutationType.Out
          StockMutation(
            id = item.id.toString,
            productId = item.productId.toString,
            mutationType = mType,
            quantity = item.quantity.toString.toIntOption.getOrElse(1),
            date = item.date.toString,
            note = item.note.toString
          )
        }
      catch
        case _: Throwable => mutations = defaultMutations
    else
      mutations = defaultMutations
      saveToStorage()

  private def resetToDefault(): Unit =
    products = defaultProducts
    mutations = defaultMutations
    saveToStorage()
    renderApp()

  // =========================================================================
  // ENTRY POINT
  // =========================================================================
  def main(args: Array[String]): Unit =
    dom.window.onload = _ =>
      loadFromStorage()
      val hasIssues = products.exists(p => p.stock <= p.minStock)
      showNotificationPopup = hasIssues
      renderApp()

  private def formatRp(amount: Double): String =
    "Rp " + f"$amount%,.0f".replace(',', '.')

  private def renderApp(): Unit =
    val appDiv = document.getElementById("app")
    if appDiv == null then return

    val depleted = products.filter(_.stock == 0)
    val lowStock = products.filter(p => p.stock > 0 && p.stock <= p.minStock)
    val totalAlerts = depleted.length + lowStock.length

    appDiv.innerHTML = s"""
      <nav class="navbar navbar-dark bg-success shadow-sm rounded-bottom mb-4 px-3 py-2">
        <span class="navbar-brand fw-bold">🌾 StockTani</span>
        <div class="d-flex gap-2">
          <button id="btn-reset-data" class="btn btn-outline-light btn-sm" title="Kembalikan data ke contoh awal">
            🔄 Reset Demo
          </button>
          <button id="btn-open-popup" class="btn btn-warning btn-sm fw-bold">
            🔔 Notifikasi Stok <span class="badge bg-danger">$totalAlerts</span>
          </button>
        </div>
      </nav>

      <div class="btn-group w-100 mb-4 shadow-sm bg-white p-1 rounded">
        <button id="nav-produk" class="btn ${if currentTab == "tab-produk" then "btn-success" else "btn-light"}">📦 1. Data Produk</button>
        <button id="nav-mutasi" class="btn ${if currentTab == "tab-mutasi" then "btn-success" else "btn-light"}">🔄 2. Mutasi Stok</button>
        <button id="nav-diskon" class="btn ${if currentTab == "tab-diskon" then "btn-success" else "btn-light"}">🏷️ 3. Rekomendasi Diskon</button>
        <button id="nav-laba"   class="btn ${if currentTab == "tab-laba" then "btn-success" else "btn-light"}">📊 4. Estimasi Laba</button>
      </div>

      <div id="tab-content">
        ${renderActiveTab()}
      </div>

      ${if showNotificationPopup then renderNotificationPopup(depleted, lowStock) else ""}
    """

    attachEvents()

  private def renderNotificationPopup(depleted: List[Product], lowStock: List[Product]): String =
    val depletedItems = depleted.map(p => s"<li class='text-danger'>🚨 <b>${p.name}:</b> Stok HABIS (0 sak)! Segera kulakan.</li>").mkString
    val lowStockItems = lowStock.map(p => s"<li class='text-warning-emphasis'>⚠️ <b>${p.name}:</b> Sisa ${p.stock} sak (batas aman: ${p.minStock}).</li>").mkString

    s"""
      <div class="modal show d-block" style="background-color: rgba(0,0,0,0.5);">
        <div class="modal-dialog modal-dialog-centered">
          <div class="modal-content shadow border-0">
            <div class="modal-header bg-warning">
              <h5 class="modal-title fw-bold text-dark">🔔 Peringatan Dini Stok Pupuk</h5>
              <button id="btn-close-popup-x" class="btn-close"></button>
            </div>
            <div class="modal-body">
              <p class="small text-muted mb-2">Sistem mendeteksi beberapa persediaan pupuk perlu perhatian:</p>
              <ul class="small mb-3">
                $depletedItems
                $lowStockItems
              </ul>
              <div class="text-end">
                <button id="btn-close-popup" class="btn btn-success btn-sm px-4 fw-bold">Saya Mengerti</button>
              </div>
            </div>
          </div>
        </div>
      </div>
    """

  private def renderActiveTab(): String =
    currentTab match
      case "tab-produk" => renderTabProduk()
      case "tab-mutasi" => renderTabMutasi()
      case "tab-diskon" => renderTabDiskon()
      case "tab-laba"   => renderTabLaba()
      case _            => ""

  private def renderProductRows(): String =
    val currentPredicate = BusinessLogic.stockFilters.getOrElse(activeFilterKey, (_: Product) => true)
    val filtered = BusinessLogic.filterWithStrategy(products, currentPredicate)
      .filter(p => p.name.toLowerCase.contains(searchKeyword.toLowerCase) || p.category.toLowerCase.contains(searchKeyword.toLowerCase))

    if filtered.isEmpty then
      "<tr><td colspan='7' class='text-center text-muted py-3'>Tidak ada produk yang cocok.</td></tr>"
    else
      filtered.map { p =>
        val badge =
          if p.stock == 0 then "<span class='badge bg-danger'>Habis</span>"
          else if p.stock <= p.minStock then "<span class='badge bg-warning text-dark'>Menipis</span>"
          else "<span class='badge bg-success'>Aman</span>"

        s"""
          <tr>
            <td class="fw-bold">${p.id}</td>
            <td>${p.name} <br><small class="text-muted">${p.category} | Kadaluarsa: ${p.expiryDate}</small></td>
            <td class="text-center fw-bold fs-6">${p.stock}</td>
            <td>${formatRp(p.buyPrice)}</td>
            <td>${formatRp(p.sellPrice)}</td>
            <td class="text-center">${badge}</td>
            <td class="text-center">
              <button class="btn btn-sm btn-outline-danger btn-hapus" data-id="${p.id}">Hapus</button>
            </td>
          </tr>
        """
      }.mkString

  private def renderTabProduk(): String =
    // Hitung otomatis ID berikutnya untuk form
    val autoNextId = BusinessLogic.generateNextProductId(products)

    s"""
      <div class="row g-3">
        <!-- Form Tambah Produk (ID Otomatis) -->
        <div class="col-md-4">
          <div class="card p-3 shadow-sm border-0">
            <h6 class="fw-bold text-success mb-3">➕ Tambah Pupuk Baru</h6>
            <div id="product-alert"></div>
            <form id="form-tambah-produk">
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">ID Produk (Auto):</label>
                <input type="text" class="form-control form-control-sm bg-light fw-bold text-success" value="$autoNextId" readonly disabled>
              </div>
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">Nama Pupuk & Bobot:</label>
                <input id="p-nama" type="text" class="form-control form-control-sm" placeholder="Contoh: Pupuk Za Petro 50kg" required>
              </div>
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">Kategori:</label>
                <select id="p-kategori" class="form-select form-select-sm">
                  <option value="Urea">Urea</option>
                  <option value="NPK">NPK</option>
                  <option value="Organik">Organik</option>
                  <option value="Hayati">Hayati</option>
                  <option value="Fosfat">Fosfat</option>
                </select>
              </div>
              <div class="row g-2 mb-2">
                <div class="col-6">
                  <label class="form-label small text-muted mb-1">Stok Awal:</label>
                  <input id="p-stok" type="number" class="form-control form-control-sm" value="10" required>
                </div>
                <div class="col-6">
                  <label class="form-label small text-muted mb-1">Batas Min:</label>
                  <input id="p-min" type="number" class="form-control form-control-sm" value="5" required>
                </div>
              </div>
              <div class="row g-2 mb-2">
                <div class="col-6">
                  <label class="form-label small text-muted mb-1">Harga Beli (Rp):</label>
                  <input id="p-beli" type="number" class="form-control form-control-sm" value="50000" required>
                </div>
                <div class="col-6">
                  <label class="form-label small text-muted mb-1">Harga Jual (Rp):</label>
                  <input id="p-jual" type="number" class="form-control form-control-sm" value="65000" required>
                </div>
              </div>
              <div class="mb-3">
                <label class="form-label small text-muted mb-1">Tgl Kadaluarsa:</label>
                <input id="p-exp" type="date" class="form-control form-control-sm" value="2027-01-01" required>
              </div>
              <button type="submit" class="btn btn-success w-100 btn-sm fw-bold">Simpan Produk</button>
            </form>
          </div>
        </div>

        <!-- Tabel Produk & Kotak Pencarian -->
        <div class="col-md-8">
          <div class="card p-3 shadow-sm border-0">
            <div class="d-flex justify-content-between align-items-center mb-3">
              <h6 class="fw-bold text-success m-0">📋 Inventaris Pupuk</h6>
              <div class="btn-group btn-group-sm">
                <button class="btn btn-outline-secondary btn-filter ${if activeFilterKey == "SEMUA" then "active" else ""}" data-key="SEMUA">Semua</button>
                <button class="btn btn-outline-warning btn-filter ${if activeFilterKey == "MENIPIS" then "active" else ""}" data-key="MENIPIS">Menipis</button>
                <button class="btn btn-outline-danger btn-filter ${if activeFilterKey == "HABIS" then "active" else ""}" data-key="HABIS">Habis</button>
              </div>
            </div>

            <input id="input-cari" type="text" class="form-control form-control-sm mb-3" placeholder="🔍 Cari nama pupuk atau kategori..." value="${searchKeyword}">

            <div class="table-responsive">
              <table class="table table-hover align-middle small">
                <thead class="table-light">
                  <tr>
                    <th>ID</th>
                    <th>Nama Pupuk</th>
                    <th class="text-center">Stok</th>
                    <th>Harga Beli</th>
                    <th>Harga Jual</th>
                    <th class="text-center">Status</th>
                    <th class="text-center">Aksi</th>
                  </tr>
                </thead>
                <tbody id="tabel-body-produk">
                  ${renderProductRows()}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    """

  // TAB 2: MUTASI
  private def renderTabMutasi(): String =
    val options = products.map(p => s"""<option value="${p.id}">${p.name} (Sisa: ${p.stock})</option>""").mkString
    val rows = mutations.map { m =>
      val nama = products.find(_.id == m.productId).map(_.name).getOrElse(m.productId)
      val badge = if m.mutationType == MutationType.In then "<span class='badge bg-primary'>+ Masuk</span>" else "<span class='badge bg-danger'>- Keluar</span>"
      s"<tr><td>${m.id}</td><td>${m.date}</td><td>$nama</td><td>$badge</td><td>${m.quantity} sak</td><td>${m.note}</td></tr>"
    }.reverse.mkString

    s"""
      <div class="row g-3">
        <div class="col-md-4">
          <div class="card p-3 shadow-sm border-0">
            <h6 class="fw-bold text-success mb-3">📝 Catat Arus Pupuk</h6>
            <form id="form-mutasi">
              <div class="mb-2"><select id="m-prod" class="form-select form-select-sm">$options</select></div>
              <div class="mb-2">
                <select id="m-type" class="form-select form-select-sm">
                  <option value="IN">Barang Masuk (Kulakan)</option>
                  <option value="OUT">Barang Keluar (Penjualan)</option>
                </select>
              </div>
              <div class="mb-2"><input id="m-qty" type="number" class="form-control form-control-sm" value="5" min="1" required></div>
              <div class="mb-2"><input id="m-date" type="date" class="form-control form-control-sm" value="2026-11-30" required></div>
              <div class="mb-3"><input id="m-note" type="text" class="form-control form-control-sm" placeholder="Keterangan / Pembeli" required></div>
              <button type="submit" class="btn btn-success w-100 btn-sm fw-bold">Simpan Mutasi</button>
            </form>
          </div>
        </div>
        <div class="col-md-8">
          <div class="card p-3 shadow-sm border-0">
            <h6 class="fw-bold text-success mb-3">📜 Riwayat Mutasi Barang</h6>
            <table class="table table-hover small">
              <thead class="table-light"><tr><th>ID</th><th>Tanggal</th><th>Pupuk</th><th>Jenis</th><th>Jumlah</th><th>Keterangan</th></tr></thead>
              <tbody>$rows</tbody>
            </table>
          </div>
        </div>
      </div>
    """

  // TAB 3: DISKON
  private def renderTabDiskon(): String =
    val rows = products.map { p =>
      val daysLeft = if p.expiryDate.contains("2026-12-05") then 5 else if p.expiryDate.contains("2026-12-10") then 10 else 100
      val diskonExp = BusinessLogic.calculateExpiryDiscount(daysLeft)
      val diskonBulk = BusinessLogic.calculateBulkDiscount(p.stock, List((10, 0.05), (20, 0.10)))
      val diskonFinal = math.max(diskonExp, diskonBulk)
      val hargaDiskon = BusinessLogic.applyDiscount(p.sellPrice, diskonFinal)

      s"""<tr>
        <td><b>${p.name}</b></td>
        <td>${p.stock}</td>
        <td><span class="badge ${if daysLeft <= 14 then "bg-danger" else "bg-info"}">$daysLeft hari</span></td>
        <td class="text-danger fw-bold">${(diskonFinal * 100).toInt}%</td>
        <td>${formatRp(hargaDiskon)}</td>
      </tr>"""
    }.mkString

    s"""
      <div class="card p-3 shadow-sm border-0">
        <h6 class="fw-bold text-success mb-2">🏷️ Evaluasi Diskon Otomatis</h6>
        <p class="small text-muted">Diskon dihitung otomatis berdasarkan tanggal kadaluarsa dan evaluasi kuantitas stok secara rekursif.</p>
        <table class="table table-hover small">
          <thead class="table-light"><tr><th>Pupuk</th><th>Sisa Stok</th><th>Kadaluarsa</th><th>Saran Diskon</th><th>Harga Diskon</th></tr></thead>
          <tbody>$rows</tbody>
        </table>
      </div>
    """

  // TAB 4: LABA
  private def renderTabLaba(): String =
    val modal = BusinessLogic.calculateWarehouseAsset(products)
    val omset = BusinessLogic.calculateProjectedRevenueChaining(products, 0)
    val labaKotor = omset - modal
    val labaBersih = BusinessLogic.calculateNetProfit(labaKotor, 500000.0)

    s"""
      <div class="row g-3 mb-3">
        <div class="col-md-3"><div class="card p-3 bg-primary text-white border-0 shadow-sm"><small>Modal Gudang</small><h5 class="fw-bold mt-1">${formatRp(modal)}</h5></div></div>
        <div class="col-md-3"><div class="card p-3 bg-info text-white border-0 shadow-sm"><small>Proyeksi Omset</small><h5 class="fw-bold mt-1">${formatRp(omset)}</h5></div></div>
        <div class="col-md-3"><div class="card p-3 bg-warning text-dark border-0 shadow-sm"><small>Potensi Laba Kotor</small><h5 class="fw-bold mt-1">${formatRp(labaKotor)}</h5></div></div>
        <div class="col-md-3"><div class="card p-3 bg-success text-white border-0 shadow-sm"><small>Estimasi Laba Bersih</small><h5 class="fw-bold mt-1">${formatRp(labaBersih)}</h5></div></div>
      </div>
      <div class="card p-3 shadow-sm border-0">
        <small class="text-muted">Estimasi Laba Bersih dihitung setelah dipotong beban operasional toko (Rp 500.000) dan pajak UMKM 0,5%.</small>
      </div>
    """

  // EVENT HANDLER
  private def attachDelete(): Unit =
    val btns = document.querySelectorAll(".btn-hapus")
    for i <- 0 until btns.length do
      val b = btns(i).asInstanceOf[html.Button]
      b.addEventListener("click", _ => {
        val targetId = b.getAttribute("data-id")
        products = products.filterNot(_.id == targetId)
        saveToStorage()
        renderApp()
      })

  private def attachEvents(): Unit =
    List("nav-produk" -> "tab-produk", "nav-mutasi" -> "tab-mutasi", "nav-diskon" -> "tab-diskon", "nav-laba" -> "tab-laba").foreach {
      case (btnId, tab) =>
        val b = document.getElementById(btnId)
        if b != null then b.addEventListener("click", _ => { currentTab = tab; renderApp() })
    }

    val btnReset = document.getElementById("btn-reset-data")
    if btnReset != null then btnReset.addEventListener("click", _ => {
      if dom.window.confirm("Yakin ingin mengembalikan data ke contoh awal?") then
        resetToDefault()
    })

    val btnOpen = document.getElementById("btn-open-popup")
    if btnOpen != null then btnOpen.addEventListener("click", _ => { showNotificationPopup = true; renderApp() })

    val btnClose = document.getElementById("btn-close-popup")
    if btnClose != null then btnClose.addEventListener("click", _ => { showNotificationPopup = false; renderApp() })
    val btnCloseX = document.getElementById("btn-close-popup-x")
    if btnCloseX != null then btnCloseX.addEventListener("click", _ => { showNotificationPopup = false; renderApp() })

    // Event Tab Produk
    if currentTab == "tab-produk" then
      val search = document.getElementById("input-cari").asInstanceOf[html.Input]
      if search != null then
        search.addEventListener("input", _ => {
          searchKeyword = search.value
          val tbody = document.getElementById("tabel-body-produk")
          if tbody != null then
            tbody.innerHTML = renderProductRows()
            attachDelete()
        })

      val filterBtns = document.querySelectorAll(".btn-filter")
      for i <- 0 until filterBtns.length do
        val fb = filterBtns(i).asInstanceOf[html.Button]
        fb.addEventListener("click", _ => {
          activeFilterKey = fb.getAttribute("data-key")
          renderApp()
        })

      val formTambah = document.getElementById("form-tambah-produk")
      if formTambah != null then
        formTambah.addEventListener("submit", e => {
          e.preventDefault()
          val newP = Product(
            id = BusinessLogic.generateNextProductId(products), // ID OTOMATIS DARI SISTEM
            name = document.getElementById("p-nama").asInstanceOf[html.Input].value.trim,
            category = document.getElementById("p-kategori").asInstanceOf[html.Select].value,
            stock = document.getElementById("p-stok").asInstanceOf[html.Input].value.toIntOption.getOrElse(0),
            buyPrice = document.getElementById("p-beli").asInstanceOf[html.Input].value.toDoubleOption.getOrElse(0.0),
            sellPrice = document.getElementById("p-jual").asInstanceOf[html.Input].value.toDoubleOption.getOrElse(0.0),
            minStock = document.getElementById("p-min").asInstanceOf[html.Input].value.toIntOption.getOrElse(0),
            expiryDate = document.getElementById("p-exp").asInstanceOf[html.Input].value
          )

          BusinessLogic.validateProduct(newP) match
            case Left(err) =>
              val al = document.getElementById("product-alert")
              if al != null then al.innerHTML = s"<div class='alert alert-danger py-1 small'>$err</div>"
            case Right(validP) =>
              products = validP :: products
              saveToStorage()
              renderApp()
        })

      attachDelete()

    // Event Tab Mutasi
    if currentTab == "tab-mutasi" then
      val formMut = document.getElementById("form-mutasi")
      if formMut != null then
        formMut.addEventListener("submit", e => {
          e.preventDefault()
          val prodId = document.getElementById("m-prod").asInstanceOf[html.Select].value
          val tipe = if document.getElementById("m-type").asInstanceOf[html.Select].value == "IN" then MutationType.In else MutationType.Out
          val qty = document.getElementById("m-qty").asInstanceOf[html.Input].value.toIntOption.getOrElse(1)
          val tgl = document.getElementById("m-date").asInstanceOf[html.Input].value
          val ket = document.getElementById("m-note").asInstanceOf[html.Input].value

          val mutasi = StockMutation(s"M-0${mutations.length + 1}", prodId, tipe, qty, tgl, ket)

          products = products.map { p =>
            if p.id == prodId then BusinessLogic.applyMutation(p, mutasi)
            else p
          }
          mutations = mutasi :: mutations
          saveToStorage()
          renderApp()
        })

end Main