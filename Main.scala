package stocktani

import com.raquo.laminar.api.L.*
import org.scalajs.dom
import scala.scalajs.js
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import stocktani.api.ApiClient
import stocktani.state.AppState
import stocktani.model.{UserAccount, Product, StockMutation, MutationType}
import stocktani.router.{router, LoginPage, ProdukPage}
import stocktani.components.NavBar
import stocktani.pages.{LoginPage => LoginPageComp}

object Main:

  private lazy val defaultProducts = List(
    Product("P-01", "Urea Petrokimia 50kg",        "Urea",   25, 110000, 130000, 10, "2027-01-15"),
    Product("P-02", "NPK Phonska Plus 25kg",        "NPK",     8, 165000, 190000, 10, "2026-12-10"),
    Product("P-03", "Pupuk Hayati EM4 Pertanian",   "Hayati",  4,  25000,  32000,  5, "2026-12-05"),
    Product("P-04", "SP-36 Petro 50kg",             "Fosfat",  0, 140000, 160000,  5, "2027-05-20"),
    Product("P-05", "POC Petroganik Cair 1L",       "Organik",30,  20000,  26000,  8, "2026-12-25")
  )

  private lazy val defaultMutations = List(
    StockMutation("M-01", "P-01", MutationType.In,  25, "2026-11-20", "Barang dari Distributor"),
    StockMutation("M-02", "P-02", MutationType.Out,  5, "2026-11-25", "Penjualan Petani")
  )

  private def restoreUser(): Option[UserAccount] =
    val raw = dom.window.localStorage.getItem("stocktani_user_info")
    if raw != null && raw.trim.nonEmpty then
      try
        val obj = js.JSON.parse(raw).asInstanceOf[js.Dynamic]
        Some(UserAccount(obj.username.toString, "", obj.fullName.toString, obj.role.toString))
      catch case _: Throwable => None
    else None

  def main(args: Array[String]): Unit =
    val el = dom.document.getElementById("app")
    if el == null then return
    try
      run()
    catch
      case e: Throwable =>
        val msg = Option(e.getMessage).getOrElse("null") + "\n" + e.getStackTrace.take(5).mkString("\n")
        el.innerHTML = s"""<div style="padding:2rem;font-family:monospace;background:#fee2e2;color:#991b1b;border-radius:8px;margin:2rem;white-space:pre-wrap;font-size:12px"><b>RUNTIME ERROR:</b>\n\n$msg</div>"""

  private def run(): Unit =

    // 1. Init hash router
    router.init()

    // 2. Restore session
    restoreUser() match
      case Some(user) =>
        AppState.currentUser.set(Some(user))
        ApiClient.fetchProducts().foreach { ps =>
          AppState.products.set(if ps.isEmpty then defaultProducts else ps)
        }
        ApiClient.fetchMutations().foreach { ms =>
          AppState.mutations.set(if ms.isEmpty then defaultMutations else ms)
        }
        if user.role == "Owner" then
          ApiClient.fetchUsers().foreach(users => AppState.usersList.set(users))
      case None =>
        AppState.products.set(defaultProducts)
        AppState.mutations.set(defaultMutations)

    // 3. Set halaman SEBELUM render supaya signal sudah benar saat mount
    AppState.currentUser.now() match
      case Some(_) =>
        val h = dom.window.location.hash
        if h.isEmpty || h == "#/" || h == "#/login" then
          router.pushState(ProdukPage)
      case None =>
        router.pushState(LoginPage)

    // 4. Render ke DOM
    val appContainer = dom.document.getElementById("app")
    if appContainer == null then
      dom.console.error("FATAL: element #app tidak ditemukan di DOM")
    else
      appContainer.innerHTML = ""   // kosongkan spinner dulu
      render(appContainer, div(
        child <-- AppState.currentUser.signal.map {
          case None    => LoginPageComp()
          case Some(_) => NavBar()
        }
      ))
