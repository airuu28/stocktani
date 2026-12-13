package stocktani.state

import com.raquo.laminar.api.L.*
import stocktani.model.*

object AppState:

  // ── Auth ──────────────────────────────────────────────────────────────────
  val currentUser: Var[Option[UserAccount]] = Var(None)
  val usersList: Var[List[UserAccount]]     = Var(List.empty)

  // ── Inventory ─────────────────────────────────────────────────────────────
  val products: Var[List[Product]]          = Var(List.empty)
  val mutations: Var[List[StockMutation]]   = Var(List.empty)

  // ── UI state ──────────────────────────────────────────────────────────────
  val showNotifModal: Var[Boolean]          = Var(false)
  val productSearch: Var[String]            = Var("")
  val productFilter: Var[String]            = Var("SEMUA")
  val isLoading: Var[Boolean]              = Var(false)

  // ── Derived signals ───────────────────────────────────────────────────────
  val isOwner: Signal[Boolean] =
    currentUser.signal.map(_.exists(_.role == "Owner"))

  val alertCount: Signal[Int] = products.signal.map { ps =>
    ps.count(p => p.stock == 0 || (p.stock > 0 && p.stock <= p.minStock))
  }

  val depleted: Signal[List[Product]] =
    products.signal.map(_.filter(_.stock == 0))

  val lowStock: Signal[List[Product]] =
    products.signal.map(ps => ps.filter(p => p.stock > 0 && p.stock <= p.minStock))
