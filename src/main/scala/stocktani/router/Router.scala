package stocktani.router

import com.raquo.laminar.api.L.*
import org.scalajs.dom

sealed trait Page
case object LoginPage   extends Page
case object ProdukPage  extends Page
case object MutasiPage  extends Page
case object DiskonPage  extends Page
case object LabaPage    extends Page
case object AkunPage    extends Page

object router:

  private val _currentPage: Var[Page] = Var(LoginPage)

  val currentPageSignal: Signal[Page] = _currentPage.signal

  def currentPage: Page = _currentPage.now()

  def pushState(page: Page): Unit =
    val hash = page match
      case LoginPage  => "#/login"
      case ProdukPage => "#/produk"
      case MutasiPage => "#/mutasi"
      case DiskonPage => "#/diskon"
      case LabaPage   => "#/laba"
      case AkunPage   => "#/akun"
    dom.window.location.hash = hash
    _currentPage.set(page)

  private def hashToPage(hash: String): Page =
    hash.stripPrefix("#").stripPrefix("/") match
      case "login"  => LoginPage
      case "produk" => ProdukPage
      case "mutasi" => MutasiPage
      case "diskon" => DiskonPage
      case "laba"   => LabaPage
      case "akun"   => AkunPage
      case _        => ProdukPage

  def init(): Unit =
    // Set initial page from current URL hash
    val initialHash = dom.window.location.hash
    if initialHash.nonEmpty then
      _currentPage.set(hashToPage(initialHash))

    // Listen for browser back/forward
    dom.window.addEventListener("hashchange", (_: dom.Event) => {
      _currentPage.set(hashToPage(dom.window.location.hash))
    })
