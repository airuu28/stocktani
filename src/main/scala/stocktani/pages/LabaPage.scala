package stocktani.pages

import com.raquo.laminar.api.L.*
import stocktani.state.AppState
import stocktani.core.BusinessLogic

object LabaPage:

  def apply(): Element =
    div(
      children <-- AppState.products.signal.map { ps =>
        val modal      = BusinessLogic.calculateWarehouseAsset(ps)
        val omset      = BusinessLogic.calculateProjectedRevenueChaining(ps, 0)
        val labaKotor  = omset - modal
        val labaBersih = BusinessLogic.calculateNetProfit(labaKotor, 500000.0)
        val margin     = if omset > 0 then (labaBersih / omset) * 100 else 0.0

        List(
          // ── KPI Cards ──────────────────────────────────────────────────────
          div(
            cls := "kpi-grid",
            kpiCard("💰 Modal Gudang",    formatRp(modal),      "Total nilai beli semua stok",         "kpi-blue"),
            kpiCard("📈 Proyeksi Omset",  formatRp(omset),      "Jika semua stok terjual harga penuh",  "kpi-purple"),
            kpiCard("📊 Laba Kotor",      formatRp(labaKotor),  "Omset dikurangi modal pembelian",      "kpi-orange"),
            kpiCard("✅ Laba Bersih Est.", formatRp(labaBersih), "Setelah ops. Rp 500rb & pajak 0,5%",  "kpi-green")
          ),

          // ── Margin + per-product breakdown ──────────────────────────────
          div(
            cls := "page-grid-2 mt-4",
            div(
              cls := "card",
              div(cls := "card-header", h3(cls := "card-title", "📐 Ringkasan Margin")),
              div(
                cls := "card-body",
                div(cls := "margin-display",
                  span(cls := "margin-pct", f"${margin}%.1f%%"),
                  span(cls := "margin-label", "Estimasi Net Margin")
                ),
                div(cls := "margin-breakdown",
                  marginRow("Modal Gudang",    formatRp(modal),      "blue"),
                  marginRow("Proyeksi Omset",  formatRp(omset),      "purple"),
                  marginRow("Laba Kotor",      formatRp(labaKotor),  "orange"),
                  marginRow("Ops & Pajak",     formatRp(500000 + math.max(0, labaKotor - 500000) * 0.005), "gray"),
                  marginRow("Laba Bersih Est.",formatRp(labaBersih), "green")
                ),
                div(cls := "disclaimer",
                  "* Perhitungan berdasarkan harga jual penuh. Diskon kadaluarsa belum diperhitungkan."
                )
              )
            ),

            div(
              cls := "card",
              div(cls := "card-header", h3(cls := "card-title", "🏷️ Laba Per Produk")),
              div(
                cls := "table-wrapper",
                table(
                  cls := "data-table small",
                  thead(tr(th("Produk"), th("Stok"), th("Modal"), th("Omset"), th("Laba"))),
                  tbody(
                    ps.map { p =>
                      val m  = p.stock * p.buyPrice
                      val o  = p.stock * p.sellPrice
                      val l  = o - m
                      tr(
                        td(p.name),
                        td(cls := "text-center", s"${p.stock} sak"),
                        td(cls := "price-cell", formatRp(m)),
                        td(cls := "price-cell", formatRp(o)),
                        td(cls := s"fw-bold ${if l >= 0 then "text-success" else "text-danger"}", formatRp(l))
                      )
                    }
                  )
                )
              )
            )
          )
        )
      }
    )

  private def kpiCard(title: String, value: String, sub: String, colorCls: String): Element =
    div(
      cls := s"kpi-card $colorCls",
      div(cls := "kpi-title", title),
      div(cls := "kpi-value", value),
      div(cls := "kpi-sub", sub)
    )

  private def marginRow(label: String, value: String, color: String): Element =
    div(
      cls := "margin-row",
      span(cls := s"margin-dot $color"),
      span(cls := "margin-row-label", label),
      span(cls := "margin-row-value", value)
    )

  private def formatRp(v: Double): String =
    "Rp " + f"$v%,.0f".replace(',', '.')
