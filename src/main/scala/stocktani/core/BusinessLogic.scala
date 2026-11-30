package stocktani.core

import stocktani.model.*
import scala.annotation.tailrec

object BusinessLogic:

  // 1. Validasi input produk baru
  def validateProduct(p: Product): Either[String, Product] =
    if p.name.trim.isEmpty then Left("Nama produk tidak boleh kosong!")
    else if p.stock < 0 then Left("Stok tidak boleh negatif!")
    else if p.buyPrice <= 0 || p.sellPrice <= 0 then Left("Harga harus lebih dari 0!")
    else if p.sellPrice < p.buyPrice then Left("Harga jual tidak boleh lebih kecil dari harga beli!")
    else Right(p)

  // 2. Mutasi stok produk (Immutability)
  def applyMutation(product: Product, mutation: StockMutation): Product =
    mutation.mutationType match
      case MutationType.In  => product.copy(stock = product.stock + mutation.quantity)
      case MutationType.Out => product.copy(stock = math.max(0, product.stock - mutation.quantity))

  // 3. Diskon kadaluarsa
  def calculateExpiryDiscount(daysUntilExpiry: Int): Double =
    if daysUntilExpiry <= 0 then 0.50
    else if daysUntilExpiry <= 14 then 0.30
    else if daysUntilExpiry <= 30 then 0.15
    else 0.0

  // 4. Harga setelah diskon
  def applyDiscount(price: Double, discountRate: Double): Double =
    price * (1.0 - discountRate)

  // 5. Total modal gudang
  def calculateWarehouseAsset(products: List[Product]): Double =
    products.foldLeft(0.0)((acc, p) => acc + (p.stock * p.buyPrice))

  // 6. Estimasi laba bersih
  def calculateNetProfit(grossProfit: Double, operationalCost: Double): Double =
    val profitAfterOps = grossProfit - operationalCost
    val tax = if profitAfterOps > 0 then profitAfterOps * 0.005 else 0.0
    profitAfterOps - tax

  // 7. Generate ID Otomatis (Menggunakan foldLeft yang aman)
  def generateNextProductId(existingProducts: List[Product]): String =
    val maxId = existingProducts
      .flatMap(p => p.id.stripPrefix("P-").toIntOption)
      .foldLeft(0)(math.max)
    val nextNumber = maxId + 1
    f"P-$nextNumber%02d"

  // 8. Higher-Order Function (HOF)
  def filterWithStrategy(products: List[Product], predicate: Product => Boolean): List[Product] =
    products.filter(predicate)

  // 9. First-Class Functions & Lambda
  val stockFilters: Map[String, Product => Boolean] = Map(
    "SEMUA"   -> ((_: Product) => true),
    "MENIPIS" -> ((p: Product) => p.stock > 0 && p.stock <= p.minStock),
    "HABIS"   -> ((p: Product) => p.stock == 0),
    "AMAN"    -> ((p: Product) => p.stock > p.minStock)
  )

  // 10. Function Composition (andThen)
  def makeDiscountedProfitCalculator(discountRate: Double, buyPrice: Double): Double => Double =
    val discountStep: Double => Double = originalSellPrice => applyDiscount(originalSellPrice, discountRate)
    val profitStep: Double => Double   = discountedPrice => discountedPrice - buyPrice
    discountStep.andThen(profitStep)

  // 11. Function Chaining
  def calculateProjectedRevenueChaining(products: List[Product], minDaysToExpiry: Int): Double =
    products
      .filter(p => p.stock > 0)
      .map(p => p.stock * p.sellPrice)
      .foldLeft(0.0)((acc, revenue) => acc + revenue)

  // 12. Rekursi Tail-Call (@tailrec)
  @tailrec
  def calculateBulkDiscount(remainingStock: Int, tierDiscounts: List[(Int, Double)], currentMaxDiscount: Double = 0.0): Double =
    tierDiscounts match
      case Nil => currentMaxDiscount
      case (minQty, discount) :: tail =>
        if remainingStock >= minQty && discount > currentMaxDiscount then
          calculateBulkDiscount(remainingStock, tail, discount)
        else
          calculateBulkDiscount(remainingStock, tail, currentMaxDiscount)

end BusinessLogic