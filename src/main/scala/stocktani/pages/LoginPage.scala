package stocktani.pages

import com.raquo.laminar.api.L.*
import org.scalajs.dom
import scala.scalajs.js
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import stocktani.api.ApiClient
import stocktani.state.AppState
import stocktani.model.UserAccount
import stocktani.router.{router as appRouter, ProdukPage}

object LoginPage:

  private val errorMsg: Var[String]   = Var("")
  private val isLoading: Var[Boolean] = Var(false)

  def apply(): Element =
    div(
      cls := "login-root",
      div(
        cls := "login-card",
        div(
          cls := "login-header",
          div(cls := "login-logo-text", "ST"),
          h1("StockTani"),
          p("Sistem Manajemen Stok Pupuk")
        ),
        div(
          cls := "login-body",

          // Error banner
          child <-- errorMsg.signal.map { msg =>
            if msg.isEmpty then span()
            else div(cls := "alert-error", span(cls := "alert-icon", "⚠"), msg)
          },

          form(
            onSubmit.preventDefault --> { _ =>
              val usernameEl = dom.document.getElementById("inp-user").asInstanceOf[dom.html.Input]
              val passwordEl = dom.document.getElementById("inp-pass").asInstanceOf[dom.html.Input]
              val username   = usernameEl.value.trim
              val password   = passwordEl.value

              if username.isEmpty || password.isEmpty then
                errorMsg.set("Username dan password wajib diisi.")
              else
                isLoading.set(true)
                errorMsg.set("")
                ApiClient.login(username, password).foreach { res =>
                  isLoading.set(false)
                  if res.ok.asInstanceOf[Boolean] then
                    val u = res.user
                    val account = UserAccount(u.username.toString, "", u.fullName.toString, u.role.toString)
                    dom.window.localStorage.setItem("stocktani_user_info", js.JSON.stringify(u))
                    AppState.currentUser.set(Some(account))
                    if account.role == "Owner" then
                      ApiClient.fetchUsers().foreach(users => AppState.usersList.set(users))
                    appRouter.pushState(ProdukPage)
                  else
                    errorMsg.set(res.message.toString)
                }
            },

            div(cls := "field-group",
              label(forId := "inp-user", "Username"),
              input(idAttr := "inp-user", cls := "field-input", typ := "text", placeholder := "Masukkan username")
            ),
            div(cls := "field-group",
              label(forId := "inp-pass", "Password"),
              input(idAttr := "inp-pass", cls := "field-input", typ := "password", placeholder := "Masukkan password")
            ),

            button(
              cls := "btn-primary w-full",
              typ := "submit",
              disabled <-- isLoading.signal,
              child.text <-- isLoading.signal.map(l => if l then "Memverifikasi..." else "Masuk →")
            )
          ),

          div(
            cls := "login-hint",
            div(span(cls := "hint-role owner-tag", "Owner"), code("owner"), " / ", code("stocktani123")),
            div(span(cls := "hint-role kasir-tag", "Kasir"), code("kasir1"), " / ", code("kasir123"))
          )
        )
      )
    )
