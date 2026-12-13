package stocktani.components

import com.raquo.laminar.api.L.*
import org.scalajs.dom
import stocktani.state.AppState
import stocktani.router.{router as appRouter, LoginPage, ProdukPage, MutasiPage, DiskonPage, LabaPage, AkunPage, Page}

object NavBar:

  private case class NavItem(label: String, icon: String, page: Page, ownerOnly: Boolean = false)

  private val navItems = List(
    NavItem("Produk",  "📦", ProdukPage),
    NavItem("Mutasi",  "🔄", MutasiPage),
    NavItem("Diskon",  "🏷️", DiskonPage),
    NavItem("Laba",    "📊", LabaPage, ownerOnly = true),
    NavItem("Akun",    "👥", AkunPage, ownerOnly = true),
  )

  def apply(): Element =
    div(
      cls := "app-shell",

      // ── Sidebar ───────────────────────────────────────────────────────────
      sidebarEl(),

      // ── Main area ─────────────────────────────────────────────────────────
      div(
        cls := "main-area",

        // Top bar
        topBarEl(),

        // Page content
        div(
          cls := "page-content",
          child <-- appRouter.currentPageSignal.map {
            case stocktani.router.ProdukPage => stocktani.pages.ProdukPage()
            case stocktani.router.MutasiPage => stocktani.pages.MutasiPage()
            case stocktani.router.DiskonPage => stocktani.pages.DiskonPage()
            case stocktani.router.LabaPage   => stocktani.pages.LabaPage()
            case stocktani.router.AkunPage   => stocktani.pages.AkunPage()
            case _                           => stocktani.pages.ProdukPage()
          }
        )
      ),

      // ── Notification modal ────────────────────────────────────────────────
      child <-- AppState.showNotifModal.signal.map { show =>
        if !show then emptyNode else NotifModal()
      }
    )

  private def sidebarEl(): Element =
    div(
      cls := "sidebar",
      div(
        cls := "sidebar-brand",
        span(cls := "brand-icon", "🌾"),
        div(
          span(cls := "brand-name", "StockTani"),
          span(cls := "brand-sub", "Manajemen Pupuk")
        )
      ),

      div(
        cls := "sidebar-nav",
        navItems.map { item =>
          child <-- AppState.isOwner.map { owner =>
            if item.ownerOnly && !owner then emptyNode
            else
              a(
                cls := "nav-item",
                cls <-- appRouter.currentPageSignal.map {
                  case p if p == item.page => "active"
                  case _                   => ""
                },
                onClick.preventDefault --> { _ => appRouter.pushState(item.page) },
                href := "#",
                span(cls := "nav-icon", item.icon),
                span(cls := "nav-label", item.label)
              )
          }
        }
      ),

      // User card + logout
      div(
        cls := "sidebar-footer",
        child <-- AppState.currentUser.signal.map {
          case None => emptyNode
          case Some(u) =>
            div(
              cls := "user-card",
              div(cls := "user-avatar", u.fullName.headOption.map(_.toUpper.toString).getOrElse("?")),
              div(
                div(cls := "user-name", u.fullName),
                span(cls := s"role-tag ${if u.role == "Owner" then "role-owner" else "role-kasir"}", u.role)
              )
            )
        },
        button(
          cls := "btn-logout",
          onClick --> { _ =>
            AppState.currentUser.set(None)
            AppState.products.set(List.empty)
            AppState.mutations.set(List.empty)
            AppState.usersList.set(List.empty)
            dom.window.localStorage.removeItem("stocktani_user_info")
            appRouter.pushState(LoginPage)
          },
          "🚪 Keluar"
        )
      )
    )

  private def topBarEl(): Element =
    div(
      cls := "topbar",
      child <-- appRouter.currentPageSignal.map { page =>
        val (title, sub) = page match
          case ProdukPage => ("Inventaris Pupuk",        "Kelola & pantau stok pupuk toko")
          case MutasiPage => ("Mutasi Stok",             "Catat arus masuk & keluar barang")
          case DiskonPage => ("Rekomendasi Diskon",      "Evaluasi harga berdasarkan kadaluarsa & kuantitas")
          case LabaPage   => ("Estimasi Laba",           "Kalkulasi keuangan gudang")
          case AkunPage   => ("Kelola Akun",             "Manajemen pengguna sistem")
          case _          => ("",                        "")
        div(
          h2(cls := "topbar-title", title),
          p(cls := "topbar-sub", sub)
        )
      },
      div(
        cls := "topbar-right",
        button(
          cls := "notif-btn",
          onClick --> { _ => AppState.showNotifModal.set(true) },
          span(cls := "notif-icon", "🔔"),
          child <-- AppState.alertCount.map { n =>
            if n > 0 then span(cls := "notif-badge", n.toString) else emptyNode
          }
        )
      )
    )
