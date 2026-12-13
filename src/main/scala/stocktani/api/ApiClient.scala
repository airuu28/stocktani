package stocktani.api

import org.scalajs.dom
import scala.scalajs.js
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import scala.concurrent.Future
import stocktani.model.*

object ApiClient:

  val base = "http://127.0.0.1:5000/api"

  // ── helpers ───────────────────────────────────────────────────────────────

  private def postJson(url: String, bodyStr: String): Future[String] =
    val init = new dom.RequestInit {}
    init.method  = dom.HttpMethod.POST
    init.headers = js.Dictionary("Content-Type" -> "application/json")
    init.body    = bodyStr
    dom.fetch(url, init).toFuture.flatMap(_.text().toFuture)

  private def deleteReq(url: String): Future[String] =
    val init = new dom.RequestInit {}
    init.method = dom.HttpMethod.DELETE
    dom.fetch(url, init).toFuture.flatMap(_.text().toFuture)

  private def putJson(url: String, bodyStr: String): Future[String] =
    val init = new dom.RequestInit {}
    init.method  = dom.HttpMethod.PUT
    init.headers = js.Dictionary("Content-Type" -> "application/json")
    init.body    = bodyStr
    dom.fetch(url, init).toFuture.flatMap(_.text().toFuture)

  private def parseJson(raw: String): js.Dynamic = js.JSON.parse(raw)

  // ── auth ──────────────────────────────────────────────────────────────────

  def login(username: String, password: String): Future[js.Dynamic] =
    val payload = js.JSON.stringify(js.Dictionary("username" -> username, "password" -> password))
    postJson(s"$base/login", payload).map(parseJson)

  // ── products ──────────────────────────────────────────────────────────────

  def fetchProducts(): Future[List[Product]] =
    dom.fetch(s"$base/products").toFuture
      .flatMap(_.text().toFuture)
      .map { raw =>
        val arr = js.JSON.parse(raw).asInstanceOf[js.Array[js.Dynamic]]
        arr.toList.map(parseProduct)
      }

  def addProduct(p: Product): Future[js.Dynamic] =
    val payload = js.JSON.stringify(productToJs(p))
    postJson(s"$base/products", payload).map(parseJson)

  def deleteProduct(id: String): Future[js.Dynamic] =
    deleteReq(s"$base/products/$id").map(parseJson)

  def updateProductStock(id: String, newStock: Int): Future[js.Dynamic] =
    val payload = js.JSON.stringify(js.Dictionary("stock" -> newStock.asInstanceOf[js.Any]))
    putJson(s"$base/products/$id/stock", payload).map(parseJson)

  // ── mutations ─────────────────────────────────────────────────────────────

  def fetchMutations(): Future[List[StockMutation]] =
    dom.fetch(s"$base/mutations").toFuture
      .flatMap(_.text().toFuture)
      .map { raw =>
        val arr = js.JSON.parse(raw).asInstanceOf[js.Array[js.Dynamic]]
        arr.toList.map(parseMutation)
      }

  def addMutation(m: StockMutation): Future[js.Dynamic] =
    val t = if m.mutationType == MutationType.In then "IN" else "OUT"
    val obj = js.Dictionary[js.Any](
      "id"        -> m.id,
      "productId" -> m.productId,
      "type"      -> t,
      "quantity"  -> m.quantity.asInstanceOf[js.Any],
      "date"      -> m.date,
      "note"      -> m.note
    )
    postJson(s"$base/mutations", js.JSON.stringify(obj)).map(parseJson)

  // ── users ─────────────────────────────────────────────────────────────────

  def fetchUsers(): Future[List[UserAccount]] =
    dom.fetch(s"$base/users").toFuture
      .flatMap(_.text().toFuture)
      .map { raw =>
        val arr = js.JSON.parse(raw).asInstanceOf[js.Array[js.Dynamic]]
        arr.toList.map { u =>
          UserAccount(u.username.toString, "", u.fullName.toString, u.role.toString)
        }
      }

  def createUser(username: String, fullName: String, password: String, role: String): Future[js.Dynamic] =
    val payload = js.JSON.stringify(js.Dictionary[js.Any](
      "username" -> username,
      "fullName" -> fullName,
      "password" -> password,
      "role"     -> role
    ))
    postJson(s"$base/users", payload).map(parseJson)

  def deleteUser(username: String): Future[js.Dynamic] =
    deleteReq(s"$base/users/$username").map(parseJson)

  // ── parsers ───────────────────────────────────────────────────────────────

  def parseProduct(item: js.Dynamic): Product =
    Product(
      id         = item.id.toString,
      name       = item.name.toString,
      category   = item.category.toString,
      stock      = item.stock.toString.toIntOption.getOrElse(0),
      buyPrice   = item.buyPrice.toString.toDoubleOption.getOrElse(0.0),
      sellPrice  = item.sellPrice.toString.toDoubleOption.getOrElse(0.0),
      minStock   = item.minStock.toString.toIntOption.getOrElse(0),
      expiryDate = item.expiryDate.toString
    )

  def parseMutation(item: js.Dynamic): StockMutation =
    val mType = if item.`type`.toString == "IN" then MutationType.In else MutationType.Out
    StockMutation(
      id           = item.id.toString,
      productId    = item.productId.toString,
      mutationType = mType,
      quantity     = item.quantity.toString.toIntOption.getOrElse(1),
      date         = item.date.toString,
      note         = item.note.toString
    )

  def productToJs(p: Product): js.Dictionary[js.Any] =
    js.Dictionary[js.Any](
      "id"         -> p.id,
      "name"       -> p.name,
      "category"   -> p.category,
      "stock"      -> p.stock.asInstanceOf[js.Any],
      "buyPrice"   -> p.buyPrice.asInstanceOf[js.Any],
      "sellPrice"  -> p.sellPrice.asInstanceOf[js.Any],
      "minStock"   -> p.minStock.asInstanceOf[js.Any],
      "expiryDate" -> p.expiryDate
    )
