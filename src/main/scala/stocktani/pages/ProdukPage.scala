package stocktani.pages

import com.raquo.laminar.api.L.*
import scala.scalajs.js
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import stocktani.api.ApiClient
import stocktani.state.AppState
import stocktani.model.Product
import stocktani.core.BusinessLogic

object ProdukPage:

  private val formError: Var[String] = Var("")

  def apply(): Element =
    div(
      cls := "page-stack",

      // ── Add form (Owner only) ─────────────────────────────────────────────
      child <-- AppState.isOwner.map { owner =>
        if !owner then
          div(
            cls := "info-banner",
            div(
              b("Mode Kasir"), " — Anda dapat memantau stok dan mencatat mutasi. ",
              "Hubungi Owner untuk perubahan data produk."
            )
          )
        else addForm()
      },

      // ── Inventory table ───────────────────────────────────────────────────
      div(
        cls := "card",
        div(
          cls := "card-header",
          h3(cls := "card-title", "Inventaris Pupuk"),

          // Filter + Search
          div(
            cls := "table-controls",
            div(
              cls := "filter-tabs",
              List("SEMUA" -> "Semua", "MENIPIS" -> "Menipis", "HABIS" -> "Habis", "AMAN" -> "Aman").map { case (key, label) =>
                button(
                  cls := "filter-tab",
                  cls <-- AppState.productFilter.signal.map(f => if f == key then "active" else ""),
                  onClick --> { _ => AppState.productFilter.set(key) },
                  label
                )
              }
            ),
            input(
              cls := "search-input",
              typ := "text",
              placeholder := "🔍 Cari produk atau kategori...",
              onInput.mapToValue --> AppState.productSearch.writer
            )
          )
        ),

        div(
          cls := "table-wrapper",
          table(
            cls := "data-table",
            thead(tr(
              th("ID"), th("Nama Produk"), th("Kategori"), th("Stok"), th("Harga Beli"), th("Harga Jual"), th("Status"), th("Aksi")
            )),
            tbody(
              children <-- AppState.products.signal
                .combineWith(AppState.productFilter.signal, AppState.productSearch.signal)
                .map { case (ps, filter, search) =>
                  val predicate = BusinessLogic.stockFilters.getOrElse(filter, (_: Product) => true)
                  val filtered  = BusinessLogic.filterWithStrategy(ps, predicate)
                    .filter(p => p.name.toLowerCase.contains(search.toLowerCase) ||
                                 p.category.toLowerCase.contains(search.toLowerCase))

                  if filtered.isEmpty then
                    List(tr(td(colSpan := 8, cls := "empty-row", "Tidak ada produk yang cocok.")))
                  else
                    filtered.map(renderRow)
                }
            )
          )
        )
      )
    )

  private def renderRow(p: Product): Element =
    val daysLeft = BusinessLogic.calculateDaysUntilExpiry(getTodayStr(), p.expiryDate)
    val expBadge =
      if daysLeft < 0 then s"Lewat ${math.abs(daysLeft)}h"
      else if daysLeft <= 30 then s"${daysLeft}h lagi"
      else p.expiryDate

    tr(
      cls := (if p.stock == 0 then "row-danger" else if p.stock <= p.minStock then "row-warn" else ""),
      td(span(cls := "id-badge", p.id)),
      td(
        div(cls := "product-name-cell",
          span(cls := "product-name", p.name),
          span(cls := s"exp-tag ${if daysLeft <= 30 then "exp-soon" else ""}", expBadge)
        )
      ),
      td(span(cls := "category-pill", p.category)),
      td(
        cls := "text-center",
        span(cls := s"stock-num ${if p.stock == 0 then "zero" else if p.stock <= p.minStock then "low" else "ok"}", p.stock.toString)
      ),
      td(cls := "price-cell", formatRp(p.buyPrice)),
      td(cls := "price-cell", formatRp(p.sellPrice)),
      td(statusBadge(p)),
      td(
        cls := "text-center",
        child <-- AppState.isOwner.map { owner =>
          if owner then
            button(
              cls := "btn-delete",
              onClick --> { _ =>
                ApiClient.deleteProduct(p.id).foreach { _ =>
                  AppState.products.update(_.filterNot(_.id == p.id))
                }
              },
              "Hapus"
            )
          else span(cls := "text-muted", "—")
        }
      )
    )

  private def addForm(): Element =
    div(
      cls := "card",
      div(cls := "card-header", h3(cls := "card-title", "Tambah Pupuk Baru")),
      div(
        cls := "card-body",
        child <-- formError.signal.map { e =>
          if e.isEmpty then span() else div(cls := "alert-error small", e)
        },
        form(
          onSubmit.preventDefault --> { _ =>
            val name     = getInput("pf-name")
            val cat      = getSelect("pf-cat")
            val stock    = getInput("pf-stock").toIntOption.getOrElse(0)
            val minStock = getInput("pf-min").toIntOption.getOrElse(0)
            val buy      = getInput("pf-buy").toDoubleOption.getOrElse(0.0)
            val sell     = getInput("pf-sell").toDoubleOption.getOrElse(0.0)
            val exp      = getInput("pf-exp")
            val newId    = BusinessLogic.generateNextProductId(AppState.products.now())
            val p        = Product(newId, name, cat, stock, buy, sell, minStock, exp)

            BusinessLogic.validateProduct(p) match
              case Left(err) => formError.set(err)
              case Right(vp) =>
                formError.set("")
                ApiClient.addProduct(vp).foreach { res =>
                  if !js.isUndefined(res) then
                    AppState.products.update(ps => vp :: ps)
                }
          },

          // Baris 1: ID + Nama + Kategori
          div(cls := "form-row",
            div(cls := "field-group field-sm",
              label("ID (Auto)"),
              child <-- AppState.products.signal.map { ps =>
                input(cls := "field-input readonly", typ := "text", readOnly := true,
                  value := BusinessLogic.generateNextProductId(ps))
              }
            ),
            div(cls := "field-group field-lg",
              label("Nama Pupuk & Bobot"),
              input(idAttr := "pf-name", cls := "field-input", typ := "text", placeholder := "Contoh: Urea Petrokimia 50kg")
            ),
            div(cls := "field-group field-md",
              label("Kategori"),
              select(idAttr := "pf-cat", cls := "field-select",
                option(value := "Urea", "Urea"),
                option(value := "NPK", "NPK"),
                option(value := "Organik", "Organik"),
                option(value := "Hayati", "Hayati"),
                option(value := "Fosfat", "Fosfat")
              )
            )
          ),

          // Baris 2: Stok + Min + Harga Beli + Harga Jual + Kadaluarsa + Tombol
          div(cls := "form-row",
            div(cls := "field-group field-sm",
              label("Stok Awal"),
              input(idAttr := "pf-stock", cls := "field-input", typ := "number", defaultValue := "10")
            ),
            div(cls := "field-group field-sm",
              label("Batas Min"),
              input(idAttr := "pf-min", cls := "field-input", typ := "number", defaultValue := "5")
            ),
            div(cls := "field-group field-md",
              label("Harga Beli (Rp)"),
              input(idAttr := "pf-buy", cls := "field-input", typ := "number", defaultValue := "50000")
            ),
            div(cls := "field-group field-md",
              label("Harga Jual (Rp)"),
              input(idAttr := "pf-sell", cls := "field-input", typ := "number", defaultValue := "65000")
            ),
            div(cls := "field-group field-md",
              label("Tanggal Kadaluarsa"),
              input(idAttr := "pf-exp", cls := "field-input", typ := "date", defaultValue := "2027-01-01")
            ),
            div(cls := "field-group field-sm form-action",
              label(" "),
              button(cls := "btn-primary w-full", typ := "submit", "Simpan")
            )
          )
        )
      )
    )

  private def statusBadge(p: Product): Element =
    if p.stock == 0 then span(cls := "status-badge danger", "Habis")
    else if p.stock <= p.minStock then span(cls := "status-badge warn", "Menipis")
    else span(cls := "status-badge ok", "Aman")

  private def formatRp(v: Double): String =
    "Rp " + f"$v%,.0f".replace(',', '.')

  private def getTodayStr(): String =
    val now = new scala.scalajs.js.Date()
    f"${now.getFullYear().toInt}%04d-${(now.getMonth().toInt + 1)}%02d-${now.getDate().toInt}%02d"

  private def getInput(id: String): String =
    org.scalajs.dom.document.getElementById(id) match
      case el: org.scalajs.dom.html.Input => el.value.trim
      case _                               => ""

  private def getSelect(id: String): String =
    org.scalajs.dom.document.getElementById(id) match
      case el: org.scalajs.dom.html.Select => el.value
      case _                               => ""


