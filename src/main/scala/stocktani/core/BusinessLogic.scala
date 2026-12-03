package stocktani.core

import stocktani.model.*
import scala.annotation.tailrec

object BusinessLogic:

  def validateProduct(p: Product): Either[String, Product] =
    if p.name.trim.isEmpty then Left("Nama produk tidak boleh kosong!")
    else if p.stock < 0 then Left("Stok tidak boleh negatif!")
    else if p.buyPrice <= 0 || p.sellPrice <= 0 then Left("Harga harus lebih dari 0!")
    else if p.sellPrice < p.buyPrice then Left("Harga jual tidak boleh lebih kecil dari harga beli!")
    else Right(p)

  def applyMutation(product: Product, mutation: StockMutation): Product =
    mutation.mutationType match
      case MutationType.In  => product.copy(stock = product.stock + mutation.quantity)
      case MutationType.Out => product.copy(stock = math.max(0, product.stock - mutation.quantity))

  def calculateExpiryDiscount(daysUntilExpiry: Int): Double =
    if daysUntilExpiry <= 0 then 0.50
    else if daysUntilExpiry <= 14 then 0.30
    else if daysUntilExpiry <= 30 then 0.15
    else 0.0

  private def toEpochDays(dateStr: String): Option[Long] =
    dateStr.split("-").toList match
      case List(yStr, mStr, dStr) =>
        for
          y <- yStr.toIntOption
          m <- mStr.toIntOption
          d <- dStr.toIntOption
        yield
          val yr  = if m <= 2 then y - 1 else y
          val era = (if yr >= 0 then yr else yr - 399) / 400
          val yoe = yr - era * 400
          val doy = (153 * (m + (if m > 2 then -3 else 9)) + 2) / 5 + d - 1
          val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
          era * 146097L + doe - 719468L
      case _ => None

  def calculateDaysUntilExpiry(todayDate: String, expiryDate: String): Int =
    (toEpochDays(todayDate), toEpochDays(expiryDate)) match
      case (Some(today), Some(exp)) => (exp - today).toInt
      case _                        => 999

  def applyDiscount(price: Double, discountRate: Double): Double =
    price * (1.0 - discountRate)

  def calculateWarehouseAsset(products: List[Product]): Double =
    products.foldLeft(0.0)((acc, p) => acc + (p.stock * p.buyPrice))

  def calculateNetProfit(grossProfit: Double, operationalCost: Double): Double =
    val profitAfterOps = grossProfit - operationalCost
    val tax = if profitAfterOps > 0 then profitAfterOps * 0.005 else 0.0
    profitAfterOps - tax

  def generateNextProductId(existingProducts: List[Product]): String =
    val maxId = existingProducts
      .flatMap(p => p.id.stripPrefix("P-").toIntOption)
      .foldLeft(0)(math.max)
    val nextNumber = maxId + 1
    f"P-$nextNumber%02d"

  def filterWithStrategy(products: List[Product], predicate: Product => Boolean): List[Product] =
    products.filter(predicate)

  val stockFilters: Map[String, Product => Boolean] = Map(
    "SEMUA"   -> ((_: Product) => true),
    "MENIPIS" -> ((p: Product) => p.stock > 0 && p.stock <= p.minStock),
    "HABIS"   -> ((p: Product) => p.stock == 0),
    "AMAN"    -> ((p: Product) => p.stock > p.minStock)
  )

  def makeDiscountedProfitCalculator(discountRate: Double, buyPrice: Double): Double => Double =
    val discountStep: Double => Double = originalSellPrice => applyDiscount(originalSellPrice, discountRate)
    val profitStep: Double => Double   = discountedPrice => discountedPrice - buyPrice
    discountStep.andThen(profitStep)

  def calculateProjectedRevenueChaining(products: List[Product], minDaysToExpiry: Int): Double =
    products
      .filter(p => p.stock > 0)
      .map(p => p.stock * p.sellPrice)
      .foldLeft(0.0)((acc, revenue) => acc + revenue)

  @tailrec
  def calculateBulkDiscount(remainingStock: Int, tierDiscounts: List[(Int, Double)], currentMaxDiscount: Double = 0.0): Double =
    tierDiscounts match
      case Nil => currentMaxDiscount
      case (minQty, discount) :: tail =>
        if remainingStock >= minQty && discount > currentMaxDiscount then
          calculateBulkDiscount(remainingStock, tail, discount)
        else
          calculateBulkDiscount(remainingStock, tail, currentMaxDiscount)

  // Pure Function: Verifikasi login menggunakan Either & koleksi fungsional (.find)
  def authenticate(
    username: String,
    password: String,
    users: List[UserAccount]
  ): Either[String, UserAccount] =
    val cleanUser = username.trim
    if cleanUser.isEmpty || password.isEmpty then
      Left("Username dan password wajib diisi!")
    else
      users
        .find(u => u.username == cleanUser && u.password == password)
        .toRight("Username atau password salah!")

end BusinessLogic
