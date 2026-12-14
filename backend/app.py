from flask import Flask, request, jsonify
from flask_cors import CORS
from werkzeug.security import generate_password_hash, check_password_hash
import sqlite3

app = Flask(__name__)
CORS(app, resources={r"/api/*": {"origins": "*"}}, supports_credentials=False)

@app.after_request
def add_cors_headers(response):
    response.headers["Access-Control-Allow-Origin"]  = "*"
    response.headers["Access-Control-Allow-Headers"] = "Content-Type, Authorization"
    response.headers["Access-Control-Allow-Methods"] = "GET, POST, PUT, DELETE, OPTIONS"
    return response

@app.route("/api/<path:path>", methods=["OPTIONS"])
def handle_options(path):
    return "", 204

DB_FILE = "stocktani.db"


# ── DB helpers ──────────────────────────────────────────────────────────────

def get_conn():
    conn = sqlite3.connect(DB_FILE)
    conn.row_factory = sqlite3.Row
    return conn


def init_db():
    conn = get_conn()

    conn.execute("""
        CREATE TABLE IF NOT EXISTS products (
            id         TEXT PRIMARY KEY,
            name       TEXT    NOT NULL,
            category   TEXT    NOT NULL,
            stock      INTEGER NOT NULL DEFAULT 0,
            buyPrice   REAL    NOT NULL,
            sellPrice  REAL    NOT NULL,
            minStock   INTEGER NOT NULL DEFAULT 5,
            expiryDate TEXT    NOT NULL
        )
    """)

    conn.execute("""
        CREATE TABLE IF NOT EXISTS mutations (
            id        TEXT PRIMARY KEY,
            productId TEXT    NOT NULL,
            type      TEXT    NOT NULL CHECK(type IN ('IN','OUT')),
            quantity  INTEGER NOT NULL,
            date      TEXT    NOT NULL,
            note      TEXT    NOT NULL DEFAULT ''
        )
    """)

    conn.execute("""
        CREATE TABLE IF NOT EXISTS users (
            username      TEXT PRIMARY KEY,
            password_hash TEXT NOT NULL,
            fullName      TEXT NOT NULL,
            role          TEXT NOT NULL CHECK(role IN ('Owner','Kasir'))
        )
    """)

    # Seed default users
    if conn.execute("SELECT COUNT(*) FROM users").fetchone()[0] == 0:
        conn.executemany(
            "INSERT INTO users (username, password_hash, fullName, role) VALUES (?,?,?,?)",
            [
                ("owner",  generate_password_hash("stocktani123"), "Pemilik Toko Pupuk", "Owner"),
                ("kasir1", generate_password_hash("kasir123"),     "Kasir Toko",         "Kasir"),
            ]
        )

    conn.commit()
    conn.close()


# ── Auth ────────────────────────────────────────────────────────────────────

@app.route("/api/login", methods=["POST"])
def login():
    body     = request.get_json() or {}
    username = (body.get("username") or "").strip()
    password = body.get("password") or ""

    conn = get_conn()
    row  = conn.execute("SELECT * FROM users WHERE username = ?", (username,)).fetchone()
    conn.close()

    if row and check_password_hash(row["password_hash"], password):
        return jsonify({
            "ok": True,
            "user": {
                "username": row["username"],
                "fullName": row["fullName"],
                "role":     row["role"],
            }
        })
    return jsonify({"ok": False, "message": "Username atau password salah"}), 401


# ── Products ─────────────────────────────────────────────────────────────────

@app.route("/api/products", methods=["GET"])
def get_products():
    conn = get_conn()
    rows = conn.execute("SELECT * FROM products ORDER BY id").fetchall()
    conn.close()
    return jsonify([dict(r) for r in rows])


@app.route("/api/products", methods=["POST"])
def add_product():
    p = request.get_json() or {}
    required = ["id", "name", "category", "stock", "buyPrice", "sellPrice", "minStock", "expiryDate"]
    missing  = [k for k in required if k not in p]
    if missing:
        return jsonify({"ok": False, "message": f"Field wajib: {', '.join(missing)}"}), 400

    conn = get_conn()
    exists = conn.execute("SELECT 1 FROM products WHERE id = ?", (p["id"],)).fetchone()
    if exists:
        conn.close()
        return jsonify({"ok": False, "message": f"ID '{p['id']}' sudah ada."}), 409

    conn.execute(
        "INSERT INTO products (id, name, category, stock, buyPrice, sellPrice, minStock, expiryDate) "
        "VALUES (?,?,?,?,?,?,?,?)",
        (p["id"], p["name"], p["category"], p["stock"],
         p["buyPrice"], p["sellPrice"], p["minStock"], p["expiryDate"])
    )
    conn.commit()
    conn.close()
    return jsonify({"ok": True, "product": p}), 201


@app.route("/api/products/<product_id>", methods=["DELETE"])
def delete_product(product_id):
    conn = get_conn()
    result = conn.execute("DELETE FROM products WHERE id = ?", (product_id,))
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        return jsonify({"ok": False, "message": "Produk tidak ditemukan."}), 404
    return jsonify({"ok": True})


@app.route("/api/products/<product_id>/stock", methods=["PUT"])
def update_stock(product_id):
    body      = request.get_json() or {}
    new_stock = body.get("stock")
    if new_stock is None or not isinstance(new_stock, int) or new_stock < 0:
        return jsonify({"ok": False, "message": "Nilai stok tidak valid."}), 400

    conn = get_conn()
    result = conn.execute(
        "UPDATE products SET stock = ? WHERE id = ?", (new_stock, product_id)
    )
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        return jsonify({"ok": False, "message": "Produk tidak ditemukan."}), 404
    return jsonify({"ok": True, "stock": new_stock})


# ── Mutations ────────────────────────────────────────────────────────────────

@app.route("/api/mutations", methods=["GET"])
def get_mutations():
    product_id = request.args.get("productId")
    conn       = get_conn()

    if product_id:
        rows = conn.execute(
            "SELECT * FROM mutations WHERE productId = ? ORDER BY date DESC", (product_id,)
        ).fetchall()
    else:
        rows = conn.execute("SELECT * FROM mutations ORDER BY date DESC").fetchall()

    conn.close()
    return jsonify([dict(r) for r in rows])


@app.route("/api/mutations", methods=["POST"])
def add_mutation():
    m = request.get_json() or {}
    required = ["productId", "type", "quantity", "date"]
    missing  = [k for k in required if k not in m]
    if missing:
        return jsonify({"ok": False, "message": f"Field wajib: {', '.join(missing)}"}), 400

    if m["type"] not in ("IN", "OUT"):
        return jsonify({"ok": False, "message": "type harus IN atau OUT"}), 400

    conn = get_conn()

    # Check product exists
    prod = conn.execute("SELECT stock FROM products WHERE id = ?", (m["productId"],)).fetchone()
    if not prod:
        conn.close()
        return jsonify({"ok": False, "message": "Produk tidak ditemukan."}), 404

    qty = int(m["quantity"])
    if m["type"] == "OUT":
        new_stock = max(0, prod["stock"] - qty)
    else:
        new_stock = prod["stock"] + qty

    # Auto-generate id kalau tidak ada
    mut_id = m.get("id") or f"M-{int(conn.execute('SELECT COUNT(*) FROM mutations').fetchone()[0]) + 1}"

    conn.execute(
        "INSERT INTO mutations (id, productId, type, quantity, date, note) VALUES (?,?,?,?,?,?)",
        (mut_id, m["productId"], m["type"], qty, m["date"], m.get("note", ""))
    )
    conn.execute("UPDATE products SET stock = ? WHERE id = ?", (new_stock, m["productId"]))
    conn.commit()
    conn.close()

    return jsonify({"ok": True, "mutation": dict(m), "newStock": new_stock}), 201


# ── Users ────────────────────────────────────────────────────────────────────

@app.route("/api/users", methods=["GET"])
def get_users():
    conn = get_conn()
    rows = conn.execute(
        "SELECT username, fullName, role FROM users ORDER BY role DESC, username ASC"
    ).fetchall()
    conn.close()
    return jsonify([dict(r) for r in rows])


@app.route("/api/users", methods=["POST"])
def create_user():
    body      = request.get_json() or {}
    username  = (body.get("username") or "").strip()
    password  = body.get("password") or ""
    full_name = (body.get("fullName") or "").strip()
    role      = (body.get("role") or "Kasir").strip()

    if not username or not password or not full_name:
        return jsonify({"ok": False, "message": "Username, password, dan nama lengkap wajib diisi."}), 400
    if role not in ("Owner", "Kasir"):
        return jsonify({"ok": False, "message": "Role harus Owner atau Kasir."}), 400
    if len(password) < 4:
        return jsonify({"ok": False, "message": "Password minimal 4 karakter."}), 400

    conn   = get_conn()
    exists = conn.execute("SELECT 1 FROM users WHERE username = ?", (username,)).fetchone()
    if exists:
        conn.close()
        return jsonify({"ok": False, "message": f"Username '{username}' sudah digunakan."}), 409

    conn.execute(
        "INSERT INTO users (username, password_hash, fullName, role) VALUES (?,?,?,?)",
        (username, generate_password_hash(password), full_name, role)
    )
    conn.commit()
    conn.close()
    return jsonify({"ok": True, "user": {"username": username, "fullName": full_name, "role": role}}), 201


@app.route("/api/users/<username>", methods=["DELETE"])
def delete_user(username):
    if username == "owner":
        return jsonify({"ok": False, "message": "Akun utama 'owner' tidak dapat dihapus."}), 400

    conn   = get_conn()
    result = conn.execute("DELETE FROM users WHERE username = ?", (username,))
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        return jsonify({"ok": False, "message": "Akun tidak ditemukan."}), 404
    return jsonify({"ok": True})


@app.route("/api/users/<username>/password", methods=["PUT"])
def change_password(username):
    body        = request.get_json() or {}
    new_password = body.get("password") or ""
    if len(new_password) < 4:
        return jsonify({"ok": False, "message": "Password minimal 4 karakter."}), 400

    conn   = get_conn()
    result = conn.execute(
        "UPDATE users SET password_hash = ? WHERE username = ?",
        (generate_password_hash(new_password), username)
    )
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        return jsonify({"ok": False, "message": "Akun tidak ditemukan."}), 404
    return jsonify({"ok": True})


if __name__ == "__main__":
    init_db()
    app.run(debug=True, port=5000)
