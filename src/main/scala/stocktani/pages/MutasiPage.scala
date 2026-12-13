package stocktani.pages

import com.raquo.laminar.api.L.*
import stocktani.api.ApiClient
import stocktani.state.AppState
import stocktani.model.{StockMutation, MutationType}
import stocktani.core.BusinessLogic
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import org.scalajs.dom

object MutasiPage:

  def apply(): Element =
    div(
      cls := "page-grid-2",

      // ── Form ──────────────────────────────────────────────────────────────
      div(
        cls := "card",
        div(cls := "card-header", h3(cls := "card-title", "📝 Catat Arus Barang")),
        div(
          cls := "card-body",
          form(
            onSubmit.preventDefault --> { _ =>
              val prodId = getSelect("mf-prod")
              val tipe   = if getSelect("mf-type") == "IN" then MutationType.In else MutationType.Out
              val qty    = getInput("mf-qty").toIntOption.getOrElse(1)
              val tgl    = getInput("mf-date")
              val ket    = getInput("mf-note")

              val newId = s"M-${AppState.mutations.now().length + 1}"
              val mutasi = StockMutation(newId, prodId, tipe, qty, tgl, ket)

              ApiClient.addMutation(mutasi).foreach { _ =>
                AppState.products.update { ps =>
                  ps.map { p =>
                    if p.id == prodId then BusinessLogic.applyMutation(p, mutasi) else p
                  }
                }
                AppState.mutations.update(ms => mutasi :: ms)
              }
            },

            div(cls := "field-group", label("Produk"),
              child <-- AppState.products.signal.map { ps =>
                select(idAttr := "mf-prod", cls := "field-select",
                  ps.map(p => option(value := p.id, s"${p.name} (Sisa: ${p.stock})"))
                )
              }
            ),
            div(cls := "field-group", label("Jenis Arus"),
              select(idAttr := "mf-type", cls := "field-select",
                option(value := "IN",  "📥 Barang Masuk (Kulakan)"),
                option(value := "OUT", "📤 Barang Keluar (Penjualan)")
              )
            ),
            div(cls := "field-row-2",
              div(cls := "field-group", label("Jumlah (sak)"),
                input(idAttr := "mf-qty", cls := "field-input", typ := "number", defaultValue := "5", minAttr := "1")
              ),
              div(cls := "field-group", label("Tanggal"),
                input(idAttr := "mf-date", cls := "field-input", typ := "date", defaultValue := getTodayStr())
              )
            ),
            div(cls := "field-group", label("Keterangan / Pembeli"),
              input(idAttr := "mf-note", cls := "field-input", typ := "text", placeholder := "Contoh: Pak Budi, Desa Sukamaju")
            ),
            button(cls := "btn-primary w-full mt-2", typ := "submit", "Simpan Mutasi")
          )
        )
      ),

      // ── History ───────────────────────────────────────────────────────────
      div(
        cls := "card",
        div(cls := "card-header", h3(cls := "card-title", "📜 Riwayat Mutasi")),
        div(
          cls := "table-wrapper",
          table(
            cls := "data-table",
            thead(tr(
              th("ID"), th("Tanggal"), th("Produk"), th("Jenis"), th("Jumlah"), th("Keterangan")
            )),
            tbody(
              children <-- AppState.mutations.signal
                .combineWith(AppState.products.signal)
                .map { case (ms, ps) =>
                  if ms.isEmpty then
                    List(tr(td(colSpan := 6, cls := "empty-row", "Belum ada mutasi.")))
                  else
                    ms.map { m =>
                      val nama = ps.find(_.id == m.productId).map(_.name).getOrElse(m.productId)
                      val (badgeCls, badgeText) =
                        if m.mutationType == MutationType.In then ("badge-in", "📥 Masuk")
                        else ("badge-out", "📤 Keluar")
                      tr(
                        td(span(cls := "id-badge small", m.id)),
                        td(m.date),
                        td(nama),
                        td(span(cls := s"mut-badge $badgeCls", badgeText)),
                        td(cls := "text-center fw-bold", s"${m.quantity} sak"),
                        td(cls := "text-muted small", m.note)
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

  private def getInput(id: String): String =
    dom.document.getElementById(id) match
      case el: dom.html.Input => el.value.trim
      case _                  => ""

  private def getSelect(id: String): String =
    dom.document.getElementById(id) match
      case el: dom.html.Select => el.value
      case _                   => ""
