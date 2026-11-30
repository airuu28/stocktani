package stocktani.model

// 1. Model Produk Pupuk (Immutable Case Class)
case class Product(
  id: String,
  name: String,
  category: String,       // Contoh: "Urea", "NPK", "Organik", "Pestisida"
  stock: Int,
  buyPrice: Double,       // Harga beli dari supplier
  sellPrice: Double,      // Harga jual normal ke petani
  minStock: Int,          // Batas minimum peringatan stok menipis
  expiryDate: String      // Format: "YYYY-MM-DD"
)

// Jenis Mutasi Barang
enum MutationType:
  case In   // Barang Masuk dari Supplier
  case Out  // Penjualan ke Petani

// 2. Model Riwayat Mutasi Stok (Immutable Case Class)
case class StockMutation(
  id: String,
  productId: String,
  mutationType: MutationType,
  quantity: Int,
  date: String,           // Format: "YYYY-MM-DD"
  note: String
)

// 3. Model Ringkasan Estimasi Keuntungan (Immutable Case Class)
case class ProfitSummary(
  totalAssetValue: Double,     // Valuasi modal gudang (stok * harga beli)
  projectedRevenue: Double,    // Proyeksi omset penjualan sisa stok
  grossProfit: Double,         // Potensi laba kotor
  netProfitEstimate: Double    // Estimasi laba bersih setelah operasional & pajak
)