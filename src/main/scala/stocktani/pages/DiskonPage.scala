package stocktani.pages

import com.raquo.laminar.api.L.*
import stocktani.state.AppState
import stocktani.core.BusinessLogic

object DiskonPage:

  def apply(): Element =
    div(
      div(
        cls := "page-intro",
        p("Diskon dihitung otomatis: kadaluarsa dekat mendapat diskon hingga 50%, stok ≥20 sak mendapat diskon kuantitas 10%."),
        span(cls := "intro-date",
          child.text <-- EventStream.fromValue(()).toSignal(()).map(_ => s"Per tanggal: ${getTodayStr()}")
        )
      ),

      div(
        cls := "card",
        div(cls := "card-header", h3(cls := "card-title", "🏷️ Tabel Evaluasi Diskon")),
        div(
          cls := "table-wrapper",
          table(
            cls := "data-table",
            thead(tr(
              th("Produk"), th("Sisa Stok"), th("Kadaluarsa"), th("Diskon"), th("Harga Diskon"), th("Laba/Unit"), th("Keterangan")
            )),
            tbody(
              children <-- AppState.products.signal.map { ps =>
                val today = getTodayStr()
                if ps.isEmpty then
                  List(tr(td(colSpan := 7, cls := "empty-row", "Belum ada produk.")))
                else
                  ps.map { p =>
                    val daysLeft  = BusinessLogic.calculateDaysUntilExpiry(today, p.expiryDate)
                    val dExp      = BusinessLogic.calculateExpiryDiscount(daysLeft)
                    val dBulk     = BusinessLogic.calculateBulkDiscount(p.stock, List((10, 0.05), (20, 0.10)))
                    val dFinal    = math.max(dExp, dBulk)
                    val hargaDiskon = BusinessLogic.applyDiscount(p.sellPrice, dFinal)
                    val calc      = BusinessLogic.makeDiscountedProfitCalculator(dFinal, p.buyPrice)
                    val labaUnit  = calc(p.sellPrice)

                    val expText =
                      if daysLeft < 0 then s"Lewat ${math.abs(daysLeft)} hari"
                      else if daysLeft == 0 then "Hari ini!"
                      else s"$daysLeft hari lagi"

                    val keterangan =
                      if daysLeft <= 0 then "Prioritas habiskan"
                      else if daysLeft <= 14 then "Segera diskon besar"
                      else if daysLeft <= 30 then "Diskon kadaluarsa aktif"
                      else if dBulk > 0 then "Diskon kuantitas"
                      else "Normal"

                    tr(
                      td(div(
                        span(cls := "product-name", p.name),
                        span(cls := "category-pill small", p.category)
                      )),
                      td(cls := "text-center", span(
                        cls := s"stock-num ${if p.stock == 0 then "zero" else if p.stock <= p.minStock then "low" else "ok"}",
                        s"${p.stock} sak"
                      )),
                      td(span(
                        cls := s"exp-tag ${if daysLeft <= 14 then "exp-soon" else ""}",
                        expText
                      )),
                      td(
                        if dFinal > 0 then span(cls := "discount-badge", s"${(dFinal * 100).toInt}%")
                        else span(cls := "text-muted small", "—")
                      ),
                      td(cls := "price-cell", formatRp(hargaDiskon)),
                      td(
                        cls := s"fw-bold ${if labaUnit < 0 then "text-danger" else "text-success"}",
                        if labaUnit < 0 then s"-${formatRp(math.abs(labaUnit))} ⚠" else formatRp(labaUnit)
                      ),
                      td(cls := "text-muted small", keterangan)
                    )
                  }
              }
            )
          )
        )
      )
    )

  private def getTodayStr(): String =
    val now = new scala.scalajs.js.Date()
    f"${now.getFullYear().toInt}%04d-${(now.getMonth().toInt + 1)}%02d-${now.getDate().toInt}%02d"

  private def formatRp(v: Double): String =
    "Rp " + f"$v%,.0f".replace(',', '.')
