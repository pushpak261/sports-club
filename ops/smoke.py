"""Smoke test against a disposable Compose database; never run against production."""
import hashlib
import json
import os
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

BASE = "http://127.0.0.1:2424"


def request(path, body=None, method=None, token=None, key=None, expected=200):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if key:
        headers["Idempotency-Key"] = key
    req = urllib.request.Request(BASE + path, data=None if body is None else json.dumps(body).encode(),
                                 headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            status = response.status
            data = response.read()
    except urllib.error.HTTPError as error:
        status, data = error.code, error.read()
    assert status == expected, f"{path}: expected {expected}, got {status}: {data[:400]}"
    return json.loads(data) if data else {}


def compose(*args):
    return subprocess.check_output(["docker", "compose", *args], text=True).strip()


def sql(statement):
    return compose("exec", "-T", "mysql", "sh", "-c",
                   'MYSQL_PWD="$MYSQL_PASSWORD" mysql -N -u "$MYSQL_USER" "$MYSQL_DATABASE" -e "$1"',
                   "sh", statement)


def wait_for(predicate, description, timeout=120):
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            if predicate():
                print(description, flush=True)
                return
        except (OSError, AssertionError, subprocess.CalledProcessError):
            pass
        time.sleep(2)
    raise AssertionError("Timed out: " + description)


def register(email):
    result = request("/auth/register", {"name": "CI Fixture", "email": email,
        "password": "test-only-password", "phoneNumber": "0000000000", "role": "ADMIN"})
    assert result["user"]["role"] == "USER"


def login(email):
    return request("/auth/login", {"email": email, "password": "test-only-password"})["token"]


def main():
    wait_for(lambda: request("/actuator/health")["status"] == "UP", "API healthy (Flyway + Redis + MySQL)", 240)
    register("admin@example.test")
    register("buyer@example.test")
    register("other@example.test")
    sql("UPDATE users SET role=0 WHERE email='admin@example.test'; "
        "INSERT INTO products(name,description,price,stock,created_at) VALUES('CI ball','Fixture',12.35,100,NOW())")
    admin, buyer, other = (login(e) for e in ("admin@example.test", "buyer@example.test", "other@example.test"))
    product = int(sql("SELECT id FROM products WHERE name='CI ball'"))
    assert request(f"/product/{product}/stock")["available"] == 100
    # Warm Redis using two reads; a metadata update must evict the shared entry.
    for _ in range(2):
        assert request(f"/product/get-by-product-id/{product}")["product"]["name"] == "CI ball"
    assert compose("exec", "-T", "redis", "redis-cli", "EXISTS", f"sportshub:v1:productById:{product}") == "1"
    request(f"/product/update?productId={product}&name=CI+ball+updated", method="PUT", token=admin)
    assert request(f"/product/get-by-product-id/{product}")["product"]["name"] == "CI ball updated"
    request(f"/product/{product}/stock?quantity=100", method="PUT", token=buyer, expected=403)
    body = {"items": [{"productId": product, "quantity": 1}], "totalPrice": .01}
    first = request("/order/create", body, token=buyer, key="smoke-order")
    replay = request("/order/create", body, token=buyer, key="smoke-order")
    assert first["orderId"] == replay["orderId"] and first["orderTotal"] == 12.35
    assert request(f"/product/{product}/stock")["available"] == 99
    item = int(sql(f"SELECT id FROM order_items WHERE order_id={int(first['orderId'])}"))
    request(f"/order/items/{item}/cancel", method="PUT", token=other, expected=404)
    for _ in range(2):
        request(f"/order/items/{item}/cancel", method="PUT", token=buyer)
    assert request(f"/product/{product}/stock")["available"] == 100
    wait_for(lambda: sql("SELECT COUNT(*) FROM processed_order_events") == "2", "Kafka published and consumed checkout + cancellation")
    wait_for(lambda: sql("SELECT COUNT(*) FROM order_outbox WHERE published_at IS NULL") == "0", "Outbox drained")
    # Set a Redis window to its limit so the next request must be rejected, then clear it.
    redis_key = "sportshub:checkout:" + hashlib.sha256(b"buyer@example.test").hexdigest()
    compose("exec", "-T", "redis", "redis-cli", "SET", redis_key, os.getenv("SPORTS_CHECKOUT_LIMIT", "60"), "EX", "60")
    request("/order/create", body, token=buyer, key="blocked", expected=429)
    compose("exec", "-T", "redis", "redis-cli", "DEL", redis_key)
    with urllib.request.urlopen(urllib.request.Request(BASE + "/actuator/prometheus",
            headers={"Authorization": "Bearer " + admin}), timeout=15) as response:
        assert b"sportshub_outbox_pending" in response.read()
    Path("ops/metrics-token.txt").write_text(admin)
    Path("ops/metrics-token.txt").chmod(0o644)
    Path("ops/benchmark.env").write_text(f"CUSTOMER_TOKEN={buyer}\nPRODUCT_ID={product}\n")
    print("Smoke checks passed: Redis cache/rate limit, authorization, idempotency, restocking, Kafka projection and metrics.")


if __name__ == "__main__":
    main()
