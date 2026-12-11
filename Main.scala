package stocktani

import org.scalajs.dom
import org.scalajs.dom.document
import org.scalajs.dom.html
import scala.scalajs.js
import stocktani.model.*
import stocktani.core.BusinessLogic
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue

object Main:

  private var currentTab: String = "tab-produk"
  private var searchKeyword: String = ""
  private var activeFilterKey: String = "SEMUA"
  private var showNotificationPopup: Boolean = false
  private var currentUser: Option[UserAccount] = None
  private var usersList: List[UserAccount] = List.empty

  private def isOwner: Boolean = currentUser.exists(_.role == "Owner")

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

    val payload = s"""{"products":$pJson,"mutations":$mJson}"""
    val init = new dom.RequestInit:
      method = dom.HttpMethod.POST
      headers = js.Dictionary("Content-Type" -> "application/json")
      body = payload
    dom.fetch("http://127.0.0.1:5000/api/data", init)

  private def loadFromStorage(): Unit =
    dom.fetch("http://127.0.0.1:5000/api/data").toFuture.flatMap(_.text().toFuture).foreach { rawJson =>
      try
        val parsed = js.JSON.parse(rawJson).asInstanceOf[js.Dynamic]
        val arrProd = parsed.products.asInstanceOf[js.Array[js.Dynamic]]
        products = arrProd.toList.map { item =>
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

        val arrMut = parsed.mutations.asInstanceOf[js.Array[js.Dynamic]]
        mutations = arrMut.toList.map { item =>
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
        case _: Throwable =>
          products = defaultProducts
          mutations = defaultMutations

      showNotificationPopup = currentUser.isDefined && products.exists(p => p.stock <= p.minStock)
      renderApp()
    }

  private def resetToDefault(): Unit =
    products = defaultProducts
    mutations = defaultMutations
    saveToStorage()
    renderApp()

  private def restoreUserFromStorage(): Option[UserAccount] =
    val raw = dom.window.localStorage.getItem("stocktani_user_info")
    if raw != null && raw.trim.nonEmpty then
      try
        val obj = js.JSON.parse(raw).asInstanceOf[js.Dynamic]
        Some(UserAccount(obj.username.toString, "", obj.fullName.toString, obj.role.toString))
      catch
        case _: Throwable => None
    else None

  def main(args: Array[String]): Unit =
    dom.window.onload = _ =>
      currentUser = restoreUserFromStorage()
      loadFromStorage()
      if isOwner then loadUsersFromApi()
      showNotificationPopup = currentUser.isDefined && products.exists(p => p.stock <= p.minStock)
      renderApp()

  private def formatRp(amount: Double): String =
    "Rp " + f"$amount%,.0f".replace(',', '.')

  private def getTodayDateString(): String =
    val now = new js.Date()
    val y = now.getFullYear().toInt
    val m = now.getMonth().toInt + 1
    val d = now.getDate().toInt
    f"$y%04d-$m%02d-$d%02d"

  private def renderLoginPage(): String =
    """
      <div class="row justify-content-center align-items-center" style="min-height: 85vh;">
        <div class="col-md-5 col-lg-4">
          <div class="card shadow border-0 overflow-hidden">
            <div class="card-header bg-success text-white text-center py-4">
              <h3 class="fw-bold mb-1">🌾 StockTani</h3>
              <small class="text-white-50">Masuk ke Sistem Manajemen Stok Pupuk</small>
            </div>
            <div class="card-body p-4">
              <div id="login-alert"></div>
              <form id="form-login">
                <div class="mb-3">
                  <label class="form-label small fw-bold">Username</label>
                  <input id="login-user" type="text" class="form-control" placeholder="Masukkan username" required>
                </div>
                <div class="mb-3">
                  <label class="form-label small fw-bold">Password</label>
                  <input id="login-pass" type="password" class="form-control" placeholder="Masukkan password" required>
                </div>
                <button type="submit" class="btn btn-success w-100 fw-bold">Masuk</button>
              </form>
              <div class="alert alert-light border small mt-3 mb-0">
                <div><b>Owner:</b> <code>owner</code> / <code>stocktani123</code></div>
                <div><b>Kasir:</b> <code>kasir1</code> / <code>kasir123</code></div>
              </div>
            </div>
          </div>
        </div>
      </div>
    """

  private def renderApp(): Unit =
    val appDiv = document.getElementById("app")
    if appDiv == null then return

    currentUser match
      case None =>
        appDiv.innerHTML = renderLoginPage()
        attachLoginEvents()

      case Some(user) =>
        val depleted = products.filter(_.stock == 0)
        val lowStock = products.filter(p => p.stock > 0 && p.stock <= p.minStock)
        val totalAlerts = depleted.length + lowStock.length

        val roleBadgeClass = if isOwner then "bg-light text-success" else "bg-warning text-dark"

        appDiv.innerHTML = s"""
          <nav class="navbar navbar-dark bg-success shadow-sm rounded-bottom mb-4 px-3 py-2">
            <div>
              <span class="navbar-brand fw-bold">🌾 StockTani</span>
              <span class="badge $roleBadgeClass ms-1">${user.fullName} (${user.role})</span>
            </div>
            <div class="d-flex gap-2">
              ${if isOwner then """<button id="btn-reset-data" class="btn btn-outline-light btn-sm" title="Kembalikan data ke contoh awal">🔄 Reset Demo</button>""" else ""}
              <button id="btn-open-popup" class="btn btn-warning btn-sm fw-bold">
                🔔 Notifikasi Stok <span class="badge bg-danger">$totalAlerts</span>
              </button>
              <button id="btn-logout" class="btn btn-danger btn-sm fw-bold">
                🚪 Keluar
              </button>
            </div>
          </nav>

          <div class="btn-group w-100 mb-4 shadow-sm bg-white p-1 rounded">
            <button id="nav-produk" class="btn ${if currentTab == "tab-produk" then "btn-success" else "btn-light"}">📦 1. Data Produk</button>
            <button id="nav-mutasi" class="btn ${if currentTab == "tab-mutasi" then "btn-success" else "btn-light"}">🔄 2. Mutasi Stok</button>
            <button id="nav-diskon" class="btn ${if currentTab == "tab-diskon" then "btn-success" else "btn-light"}">🏷️ 3. Rekomendasi Diskon</button>
            ${if isOwner then s"""<button id="nav-laba" class="btn ${if currentTab == "tab-laba" then "btn-success" else "btn-light"}">📊 4. Estimasi Laba</button>""" else ""}
            ${if isOwner then s"""<button id="nav-akun" class="btn ${if currentTab == "tab-akun" then "btn-success" else "btn-light"}">👥 5. Kelola Akun</button>""" else ""}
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
      case "tab-laba" if isOwner => renderTabLaba()
      case "tab-akun" if isOwner => renderTabAkun()
      case _            => renderTabProduk()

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

        val actionCol =
          if isOwner then s"""<td class="text-center"><button class="btn btn-sm btn-outline-danger btn-hapus" data-id="${p.id}">Hapus</button></td>"""
          else """<td class="text-center text-muted small">-</td>"""

        s"""
          <tr>
            <td class="fw-bold">${p.id}</td>
            <td>${p.name} <br><small class="text-muted">${p.category} | Kadaluarsa: ${p.expiryDate}</small></td>
            <td class="text-center fw-bold fs-6">${p.stock}</td>
            <td>${formatRp(p.buyPrice)}</td>
            <td>${formatRp(p.sellPrice)}</td>
            <td class="text-center">${badge}</td>
            $actionCol
          </tr>
        """
      }.mkString

  private def renderTabProduk(): String =
    val autoNextId = BusinessLogic.generateNextProductId(products)
    val formCol =
      if isOwner then
        s"""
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
        """
      else ""
    val tableColClass = if isOwner then "col-md-8" else "col-md-12"
    val kasirBanner = if isOwner then "" else """<div class="alert alert-info py-2 small mb-3">Mode <b>Kasir</b>: Anda dapat memantau stok pupuk dan mencatat mutasi keluar/masuk di tab <b>Mutasi Stok</b>.</div>"""

    s"""
      <div class="row g-3">
        $formCol
        <div class="$tableColClass">
          <div class="card p-3 shadow-sm border-0">
            $kasirBanner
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

  private def renderTabMutasi(): String =
    val today = getTodayDateString()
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
              <div class="mb-2"><input id="m-date" type="date" class="form-control form-control-sm" value="$today" required></div>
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

  private def renderTabDiskon(): String =
    val today = getTodayDateString()
    val rows = products.map { p =>
      val daysLeft = BusinessLogic.calculateDaysUntilExpiry(today, p.expiryDate)
      val diskonExp = BusinessLogic.calculateExpiryDiscount(daysLeft)
      val diskonBulk = BusinessLogic.calculateBulkDiscount(p.stock, List((10, 0.05), (20, 0.10)))
      val diskonFinal = math.max(diskonExp, diskonBulk)
      val hargaDiskon = BusinessLogic.applyDiscount(p.sellPrice, diskonFinal)

      val calcProfit  = BusinessLogic.makeDiscountedProfitCalculator(diskonFinal, p.buyPrice)
      val labaPerUnit = calcProfit(p.sellPrice)

      val labaClass = if labaPerUnit < 0 then "text-danger fw-bold" else "text-success fw-bold"
      val labaText =
        if labaPerUnit < 0 then s"-${formatRp(math.abs(labaPerUnit))} (Rugi)"
        else formatRp(labaPerUnit)


      val badgeText =
        if daysLeft < 0 then s"Lewat ${math.abs(daysLeft)} hari"
        else if daysLeft == 0 then "Hari ini!"
        else s"$daysLeft hari"

      s"""<tr>
        <td><b>${p.name}</b></td>
        <td>${p.stock}</td>
        <td><span class="badge ${if daysLeft <= 14 then "bg-danger" else "bg-info"}">$badgeText</span></td>
        <td class="text-danger fw-bold">${(diskonFinal * 100).toInt}%</td>
        <td>${formatRp(hargaDiskon)}</td>
        <td class="$labaClass">$labaText</td>
      </tr>"""
    }.mkString

    s"""
      <div class="card p-3 shadow-sm border-0">
        <h6 class="fw-bold text-success mb-2">🏷️ Evaluasi Diskon Otomatis</h6>
        <p class="small text-muted">Diskon dihitung otomatis berdasarkan tanggal kadaluarsa (per $today) dan evaluasi kuantitas stok secara rekursif.</p>
        <table class="table table-hover small">
          <thead class="table-light"><tr><th>Pupuk</th><th>Sisa Stok</th><th>Kadaluarsa</th><th>Saran Diskon</th><th>Harga Diskon</th><th>Est. Laba / Unit</th></tr></thead>
          <tbody>$rows</tbody>
        </table>
        </table>
      </div>
    """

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

  private def renderTabAkun(): String =
    val rows =
      if usersList.isEmpty then
        "<tr><td colspan='4' class='text-center text-muted py-3'>Memuat daftar akun...</td></tr>"
      else
        usersList.map { u =>
          val roleBadge = if u.role == "Owner" then "<span class='badge bg-success'>Owner</span>" else "<span class='badge bg-secondary'>Kasir</span>"
          val delBtn =
            if u.username == "owner" then "<span class='text-muted small'>Utama</span>"
            else s"""<button class="btn btn-sm btn-outline-danger btn-hapus-user" data-username="${u.username}">Hapus</button>"""
          s"""
            <tr>
              <td class="fw-bold"><code>${u.username}</code></td>
              <td>${u.fullName}</td>
              <td>$roleBadge</td>
              <td class="text-center">$delBtn</td>
            </tr>
          """
        }.mkString

    s"""
      <div class="row g-3">
        <div class="col-md-4">
          <div class="card p-3 shadow-sm border-0">
            <h6 class="fw-bold text-success mb-3">👤 Tambah Akun Baru</h6>
            <div id="user-alert"></div>
            <form id="form-tambah-user">
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">Username:</label>
                <input id="u-username" type="text" class="form-control form-control-sm" placeholder="Contoh: kasir2" required>
              </div>
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">Nama Lengkap:</label>
                <input id="u-fullname" type="text" class="form-control form-control-sm" placeholder="Contoh: Budi Santoso" required>
              </div>
              <div class="mb-2">
                <label class="form-label small text-muted mb-1">Password:</label>
                <input id="u-password" type="password" class="form-control form-control-sm" placeholder="Minimal 4 karakter" required>
              </div>
              <div class="mb-3">
                <label class="form-label small text-muted mb-1">Role:</label>
                <select id="u-role" class="form-select form-select-sm">
                  <option value="Kasir">Kasir</option>
                  <option value="Owner">Owner</option>
                </select>
              </div>
              <button type="submit" class="btn btn-success w-100 btn-sm fw-bold">Buat Akun</button>
            </form>
          </div>
        </div>
        <div class="col-md-8">
          <div class="card p-3 shadow-sm border-0">
            <h6 class="fw-bold text-success mb-3">👥 Daftar Pengguna (SQLite)</h6>
            <div class="table-responsive">
              <table class="table table-hover align-middle small">
                <thead class="table-light">
                  <tr>
                    <th>Username</th>
                    <th>Nama Lengkap</th>
                    <th>Role</th>
                    <th class="text-center">Aksi</th>
                  </tr>
                </thead>
                <tbody>$rows</tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    """

  private def loadUsersFromApi(): Unit =
    dom.fetch("http://127.0.0.1:5000/api/users").toFuture.flatMap(_.text().toFuture).foreach { raw =>
      try
        val arr = js.JSON.parse(raw).asInstanceOf[js.Array[js.Dynamic]]
        usersList = arr.toList.map { u =>
          UserAccount(u.username.toString, "", u.fullName.toString, u.role.toString)
        }
        if currentTab == "tab-akun" then renderApp()
      catch
        case _: Throwable => ()
    }

  private def attachLoginEvents(): Unit =
    val formLogin = document.getElementById("form-login")
    if formLogin != null then
      formLogin.addEventListener("submit", e => {
        e.preventDefault()
        val username = document.getElementById("login-user").asInstanceOf[html.Input].value.trim
        val password = document.getElementById("login-pass").asInstanceOf[html.Input].value
        val payload = js.JSON.stringify(js.Dictionary("username" -> username, "password" -> password))
        val init = new dom.RequestInit:
          method = dom.HttpMethod.POST
          headers = js.Dictionary("Content-Type" -> "application/json")
          body = payload

        dom.fetch("http://127.0.0.1:5000/api/login", init).toFuture.flatMap(_.text().toFuture).foreach { raw =>
          try
            val res = js.JSON.parse(raw).asInstanceOf[js.Dynamic]
            if res.ok.asInstanceOf[Boolean] then
              val u = res.user
              val account = UserAccount(u.username.toString, "", u.fullName.toString, u.role.toString)
              currentUser = Some(account)
              currentTab = "tab-produk"
              dom.window.localStorage.setItem("stocktani_user_info", js.JSON.stringify(u))
              if isOwner then loadUsersFromApi()
              showNotificationPopup = products.exists(p => p.stock <= p.minStock)
              renderApp()
            else
              val alertDiv = document.getElementById("login-alert")
              if alertDiv != null then
                alertDiv.innerHTML = s"""<div class="alert alert-danger py-2 small">${res.message.toString}</div>"""
          catch
            case _: Throwable =>
              val alertDiv = document.getElementById("login-alert")
              if alertDiv != null then
                alertDiv.innerHTML = """<div class="alert alert-danger py-2 small">Gagal terhubung ke server backend.</div>"""
        }
      })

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
    List("nav-produk" -> "tab-produk", "nav-mutasi" -> "tab-mutasi", "nav-diskon" -> "tab-diskon", "nav-laba" -> "tab-laba", "nav-akun" -> "tab-akun").foreach {
      case (btnId, tab) =>
        val b = document.getElementById(btnId)
        if b != null then b.addEventListener("click", _ => {
          currentTab = tab
          if tab == "tab-akun" && isOwner then loadUsersFromApi()
          renderApp()
        })
    }

    val btnReset = document.getElementById("btn-reset-data")
    if btnReset != null then btnReset.addEventListener("click", _ => {
      if dom.window.confirm("Yakin ingin mengembalikan data ke contoh awal?") then
        resetToDefault()
    })

    val btnLogout = document.getElementById("btn-logout")
    if btnLogout != null then btnLogout.addEventListener("click", _ => {
      currentUser = None
      currentTab = "tab-produk"
      usersList = List.empty
      dom.window.localStorage.removeItem("stocktani_user_info")
      renderApp()
    })

    val btnOpen = document.getElementById("btn-open-popup")
    if btnOpen != null then btnOpen.addEventListener("click", _ => { showNotificationPopup = true; renderApp() })

    val btnClose = document.getElementById("btn-close-popup")
    if btnClose != null then btnClose.addEventListener("click", _ => { showNotificationPopup = false; renderApp() })
    val btnCloseX = document.getElementById("btn-close-popup-x")
    if btnCloseX != null then btnCloseX.addEventListener("click", _ => { showNotificationPopup = false; renderApp() })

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
            id = BusinessLogic.generateNextProductId(products),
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

    if currentTab == "tab-akun" && isOwner then
      val formUser = document.getElementById("form-tambah-user")
      if formUser != null then
        formUser.addEventListener("submit", e => {
          e.preventDefault()
          val uname = document.getElementById("u-username").asInstanceOf[html.Input].value.trim
          val fname = document.getElementById("u-fullname").asInstanceOf[html.Input].value.trim
          val pass = document.getElementById("u-password").asInstanceOf[html.Input].value
          val role = document.getElementById("u-role").asInstanceOf[html.Select].value

          val payload = js.JSON.stringify(js.Dictionary(
            "username" -> uname,
            "fullName" -> fname,
            "password" -> pass,
            "role" -> role
          ))
          val init = new dom.RequestInit:
            method = dom.HttpMethod.POST
            headers = js.Dictionary("Content-Type" -> "application/json")
            body = payload

          dom.fetch("http://127.0.0.1:5000/api/users", init).toFuture.flatMap(_.text().toFuture).foreach { raw =>
            try
              val res = js.JSON.parse(raw).asInstanceOf[js.Dynamic]
              if res.ok.asInstanceOf[Boolean] then
                loadUsersFromApi()
              else
                val al = document.getElementById("user-alert")
                if al != null then al.innerHTML = s"""<div class="alert alert-danger py-1 small">${res.message.toString}</div>"""
            catch
              case _: Throwable => ()
          }
        })

      val delUserBtns = document.querySelectorAll(".btn-hapus-user")
      for i <- 0 until delUserBtns.length do
        val b = delUserBtns(i).asInstanceOf[html.Button]
        b.addEventListener("click", _ => {
          val targetUser = b.getAttribute("data-username")
          if dom.window.confirm(s"Hapus akun '$targetUser'?") then
            val init = new dom.RequestInit:
              method = dom.HttpMethod.DELETE
            dom.fetch(s"http://127.0.0.1:5000/api/users/$targetUser", init).toFuture.foreach { _ =>
              loadUsersFromApi()
            }
        })

end Main