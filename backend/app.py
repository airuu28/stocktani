from flask import Flask, request, jsonify
from flask_cors import CORS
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
    conn.commit()
    conn.close()

@app.route("/api/login", methods=["POST"])
def login():
    body = request.get_json()
    if body.get("username") == "owner" and body.get("password") == "stocktani123":
        return jsonify({"ok": True, "fullName": "Pemilik Toko Pupuk", "role": "Owner"})
    return jsonify({"ok": False, "message": "Username atau password salah"}), 401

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