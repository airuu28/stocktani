from flask import Flask, request, jsonify
from flask_cors import CORS
from werkzeug.security import generate_password_hash, check_password_hash
import sqlite3

app = Flask(__name__)
CORS(app)  # Mengizinkan request dari frontend Index.html

DB_FILE = "stocktani.db"

def load_data():
    conn = get_conn()
    products = [dict(row) for row in conn.execute("SELECT * FROM products").fetchall()]
    mutations = [dict(row) for row in conn.execute("SELECT * FROM mutations").fetchall()]
    conn.close()
    return {"products": products, "mutations": mutations}

def save_data(data):
    conn = get_conn()
    conn.execute("DELETE FROM products")
    conn.execute("DELETE FROM mutations")

    for p in data.get("products", []):
        conn.execute(
            "INSERT INTO products (id, name, category, stock, buyPrice, sellPrice, minStock, expiryDate) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            (p["id"], p["name"], p["category"], p["stock"], p["buyPrice"], p["sellPrice"], p["minStock"], p["expiryDate"])
        )

    for m in data.get("mutations", []):
        conn.execute(
            "INSERT INTO mutations (id, productId, type, quantity, date, note) VALUES (?, ?, ?, ?, ?, ?)",
            (m["id"], m["productId"], m["type"], m["quantity"], m["date"], m["note"])
        )

    conn.commit()
    conn.close()

def get_conn():
    conn = sqlite3.connect(DB_FILE)
    conn.row_factory = sqlite3.Row  # Supaya hasil query bisa diubah ke dict/JSON
    return conn

def init_db():
    conn = get_conn()
    conn.execute("""
        CREATE TABLE IF NOT EXISTS products (
            id TEXT PRIMARY KEY,
            name TEXT,
            category TEXT,
            stock INTEGER,
            buyPrice REAL,
            sellPrice REAL,
            minStock INTEGER,
            expiryDate TEXT
        )
    """)
    conn.execute("""
        CREATE TABLE IF NOT EXISTS mutations (
            id TEXT PRIMARY KEY,
            productId TEXT,
            type TEXT,
            quantity INTEGER,
            date TEXT,
            note TEXT
        )
    """)
    conn.execute("""
        CREATE TABLE IF NOT EXISTS users (
            username TEXT PRIMARY KEY,
            password_hash TEXT NOT NULL,
            fullName TEXT NOT NULL,
            role TEXT NOT NULL
        )
    """)

    # Seed akun default jika tabel users masih kosong
    existing_users = conn.execute("SELECT COUNT(*) FROM users").fetchone()[0]
    if existing_users == 0:
        default_users = [
            ("owner", generate_password_hash("stocktani123"), "Pemilik Toko Pupuk", "Owner"),
            ("kasir1", generate_password_hash("kasir123"), "Kasir Toko", "Kasir"),
        ]
        conn.executemany(
            "INSERT INTO users (username, password_hash, fullName, role) VALUES (?, ?, ?, ?)",
            default_users,
        )

    conn.commit()
    conn.close()

@app.route("/api/login", methods=["POST"])
def login():
    body = request.get_json() or {}
    username = (body.get("username") or "").strip()
    password = body.get("password") or ""

    conn = get_conn()
    row = conn.execute("SELECT * FROM users WHERE username = ?", (username,)).fetchone()
    conn.close()

    if row and check_password_hash(row["password_hash"], password):
        return jsonify({
            "ok": True,
            "user": {
                "username": row["username"],
                "fullName": row["fullName"],
                "role": row["role"],
            },
        })
    return jsonify({"ok": False, "message": "Username atau password salah"}), 401

@app.route("/api/users", methods=["GET"])
def get_users():
    conn = get_conn()
    rows = conn.execute("SELECT username, fullName, role FROM users ORDER BY role DESC, username ASC").fetchall()
    conn.close()
    return jsonify([dict(r) for r in rows])

@app.route("/api/users", methods=["POST"])
def create_user():
    body = request.get_json() or {}
    username = (body.get("username") or "").strip()
    password = body.get("password") or ""
    full_name = (body.get("fullName") or "").strip()
    role = (body.get("role") or "Kasir").strip()

    if not username or not password or not full_name:
        return jsonify({"ok": False, "message": "Username, password, dan nama lengkap wajib diisi."}), 400
    if role not in ("Owner", "Kasir"):
        return jsonify({"ok": False, "message": "Role harus Owner atau Kasir."}), 400
    if len(password) < 4:
        return jsonify({"ok": False, "message": "Password minimal 4 karakter."}), 400

    conn = get_conn()
    exists = conn.execute("SELECT 1 FROM users WHERE username = ?", (username,)).fetchone()
    if exists:
        conn.close()
        return jsonify({"ok": False, "message": f"Username '{username}' sudah digunakan."}), 409

    conn.execute(
        "INSERT INTO users (username, password_hash, fullName, role) VALUES (?, ?, ?, ?)",
        (username, generate_password_hash(password), full_name, role),
    )
    conn.commit()
    conn.close()
    return jsonify({"ok": True, "user": {"username": username, "fullName": full_name, "role": role}}), 201

@app.route("/api/users/<username>", methods=["DELETE"])
def delete_user(username):
    if username == "owner":
        return jsonify({"ok": False, "message": "Akun utama 'owner' tidak dapat dihapus."}), 400

    conn = get_conn()
    conn.execute("DELETE FROM users WHERE username = ?", (username,))
    conn.commit()
    conn.close()
    return jsonify({"ok": True})

@app.route("/api/products", methods=["GET"])
def get_products():
    data = load_data()
    return jsonify(data["products"])

@app.route("/api/products", methods=["POST"])
def add_product():
    data = load_data()
    new_product = request.get_json()
    data["products"].append(new_product)
    save_data(data)
    return jsonify(new_product), 201

@app.route("/api/data", methods=["GET"])
def get_all_data():
    return jsonify(load_data())

@app.route("/api/data", methods=["POST"])
def save_all_data():
    new_data = request.get_json()
    save_data(new_data)
    return jsonify({"status": "saved"})

if __name__ == "__main__":
    init_db()
    app.run(debug=True, port=5000)