package stocktani.model

case class Product(
  id: String,
  name: String,
  category: String,
  stock: Int,
  buyPrice: Double,
  sellPrice: Double,
  minStock: Int,
  expiryDate: String
)

enum MutationType:
  case In
  case Out

case class StockMutation(
  id: String,
  productId: String,
  mutationType: MutationType,
  quantity: Int,
  date: String,
  note: String
)

case class ProfitSummary(
  totalAssetValue: Double,
  projectedRevenue: Double,
  grossProfit: Double,
  netProfitEstimate: Double
)

case class UserAccount(
  username: String,
  password: String,
  fullName: String,
  role: String
)
