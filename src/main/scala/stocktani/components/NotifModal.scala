package stocktani.components

import com.raquo.laminar.api.L.*
import stocktani.state.AppState

object NotifModal:

  def apply(): Element =
    div(
      cls := "modal-overlay",
      onClick --> { _ => AppState.showNotifModal.set(false) },

      div(
        cls := "modal-box",
        onClick.stopPropagation --> { _ => () },

        div(
          cls := "modal-header",
          div(
            span(cls := "modal-icon", "🔔"),
            div(
              h3("Peringatan Stok"),
              p(cls := "modal-sub", "Produk yang perlu segera ditangani")
            )
          ),
          button(cls := "modal-close", onClick --> { _ => AppState.showNotifModal.set(false) }, "✕")
        ),

        div(
          cls := "modal-body",

          child <-- AppState.depleted.map { list =>
            if list.isEmpty then span()
            else div(
              cls := "notif-section",
              div(cls := "notif-section-title danger", "🚨 Stok Habis"),
              list.map { p =>
                div(cls := "notif-item danger",
                  div(cls := "notif-item-name", p.name),
                  span(cls := "notif-item-badge danger", "0 sak — HABIS")
                )
              }
            )
          },

          child <-- AppState.lowStock.map { list =>
            if list.isEmpty then span()
            else div(
              cls := "notif-section",
              div(cls := "notif-section-title warn", "⚠️ Stok Menipis"),
              list.map { p =>
                div(cls := "notif-item warn",
                  div(cls := "notif-item-name", p.name),
                  span(cls := "notif-item-badge warn", s"${p.stock} sak (min: ${p.minStock})")
                )
              }
            )
          },

          child <-- AppState.alertCount.map { n =>
            if n == 0 then
              div(cls := "notif-empty",
                span("✅"),
                p("Semua stok dalam kondisi aman.")
              )
            else span()
          }
        ),

        div(
          cls := "modal-footer",
          button(
            cls := "btn-primary",
            onClick --> { _ => AppState.showNotifModal.set(false) },
            "Saya Mengerti"
          )
        )
      )
    )
