package stocktani.pages

import com.raquo.laminar.api.L.*
import org.scalajs.dom
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import stocktani.api.ApiClient
import stocktani.state.AppState

object AkunPage:

  private val formError: Var[String]   = Var("")
  private val formSuccess: Var[String] = Var("")

  def apply(): Element =
    div(
      cls := "page-grid-2",

      // ── Add user form ─────────────────────────────────────────────────────
      div(
        cls := "card",
        div(cls := "card-header", h3(cls := "card-title", "👤 Tambah Akun Baru")),
        div(
          cls := "card-body",
          child <-- formError.signal.map(e => if e.isEmpty then span() else div(cls := "alert-error small", e)),
          child <-- formSuccess.signal.map(s => if s.isEmpty then span() else div(cls := "alert-success small", s)),
          form(
            onSubmit.preventDefault --> { _ =>
              val uname = getInput("af-username")
              val fname = getInput("af-fullname")
              val pass  = getInput("af-password")
              val role  = getSelect("af-role")

              formError.set("")
              formSuccess.set("")

              ApiClient.createUser(uname, fname, pass, role).foreach { res =>
                if res.ok.asInstanceOf[Boolean] then
                  formSuccess.set(s"Akun '$uname' berhasil dibuat.")
                  ApiClient.fetchUsers().foreach(users => AppState.usersList.set(users))
                else
                  formError.set(res.message.toString)
              }
            },

            div(cls := "field-group", label("Username"),
              input(idAttr := "af-username", cls := "field-input", typ := "text", placeholder := "Contoh: kasir2")
            ),
            div(cls := "field-group", label("Nama Lengkap"),
              input(idAttr := "af-fullname", cls := "field-input", typ := "text", placeholder := "Contoh: Siti Rahayu")
            ),
            div(cls := "field-group", label("Password"),
              input(idAttr := "af-password", cls := "field-input", typ := "password", placeholder := "Minimal 4 karakter")
            ),
            div(cls := "field-group", label("Role"),
              select(idAttr := "af-role", cls := "field-select",
                option(value := "Kasir", "Kasir"),
                option(value := "Owner", "Owner")
              )
            ),
            button(cls := "btn-primary w-full mt-2", typ := "submit", "Buat Akun")
          )
        )
      ),

      // ── Users table ───────────────────────────────────────────────────────
      div(
        cls := "card",
        div(cls := "card-header", h3(cls := "card-title", "👥 Daftar Pengguna")),
        div(
          cls := "table-wrapper",
          table(
            cls := "data-table",
            thead(tr(th("Username"), th("Nama Lengkap"), th("Role"), th("Aksi"))),
            tbody(
              children <-- AppState.usersList.signal.map { us =>
                if us.isEmpty then
                  List(tr(td(colSpan := 4, cls := "empty-row", "Memuat daftar akun...")))
                else
                  us.map { u =>
                    val roleCls = if u.role == "Owner" then "role-owner" else "role-kasir"
                    tr(
                      td(code(cls := "username-code", u.username)),
                      td(u.fullName),
                      td(span(cls := s"role-tag $roleCls", u.role)),
                      td(cls := "text-center",
                        if u.username == "owner" then span(cls := "text-muted small", "Utama")
                        else button(
                          cls := "btn-delete",
                          onClick --> { _ =>
                            if dom.window.confirm(s"Hapus akun '${u.username}'?") then
                              ApiClient.deleteUser(u.username).foreach { _ =>
                                ApiClient.fetchUsers().foreach(users => AppState.usersList.set(users))
                              }
                          },
                          "Hapus"
                        )
                      )
                    )
                  }
              }
            )
          )
        )
      )
    )

  private def getInput(id: String): String =
    dom.document.getElementById(id) match
      case el: dom.html.Input => el.value.trim
      case _                  => ""

  private def getSelect(id: String): String =
    dom.document.getElementById(id) match
      case el: dom.html.Select => el.value
      case _                   => ""
