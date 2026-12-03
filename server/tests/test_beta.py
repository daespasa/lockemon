import hashlib
import hmac
import json
import os
import random
import time
import unittest
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

import test_api
from test_api import BASE, _env, call

APK = os.path.join(os.path.dirname(__file__), "..", "..", "deploy", "release", "lockemon.apk")
LATEST = os.path.join(os.path.dirname(APK), "latest.json")
# Una IP de 203.0.113.0/24 por prueba: el limite de 1 ticket por IP y dia y el rate limit van por IP.
_IPS = random.sample(range(1, 255), 254)


def beta(method, path, body=None, ip=None):
    req = urllib.request.Request(BASE + "/api/lockemon/beta" + path, method=method,
                                 headers={"X-Forwarded-For": ip or BetaTest.ip()})
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, data) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")


def works(ch, counter):
    digest = int(hashlib.sha256(f"{ch['nonce']}:{counter}".encode()).hexdigest(), 16)
    return digest >> (256 - ch["bits"]) == 0


def solve(ch):
    counter = 0
    while not works(ch, counter):
        counter += 1
    return dict(ch, counter=counter)


class BetaTest(unittest.TestCase):
    # Reutiliza los ayudantes de ApiTest sin heredar sus pruebas.
    @classmethod
    def setUpClass(cls):
        test_api.ApiTest.setUpClass.__func__(cls)
        os.makedirs(os.path.dirname(APK), exist_ok=True)
        if not os.path.exists(APK):
            with open(APK, "wb") as f:
                f.write(os.urandom(1024))
        cls.limit = int(_env("LOCKEMON_BETA_LIMIT"))

    setUp = test_api.ApiTest.setUp
    _cleanup = test_api.ApiTest._cleanup
    make = test_api.ApiTest.make
    user = test_api.ApiTest.user

    @staticmethod
    def ip():
        return f"203.0.113.{_IPS.pop()}"

    def forget(self, url):
        token_hash = hashlib.sha256(url.rsplit("/", 1)[1].encode()).hexdigest()
        _, r = call("GET", f"/api/collections/beta_downloads/records?filter=token_hash='{token_hash}'",
                    token=self.admin)
        for item in r["items"]:
            self.created.append(("beta_downloads", item["id"]))

    def ticket(self, ip):
        s, ch = beta("POST", "/challenge", {})
        self.assertEqual(s, 200, ch)
        s, r = beta("POST", "/ticket", solve(ch), ip=ip)
        self.assertEqual(s, 200, r)
        self.forget(r["url"])
        return r["url"]

    def redeemed(self):
        _, r = call("GET", "/api/collections/beta_downloads/records?perPage=1&filter=redeemed!=''", token=self.admin)
        return r["totalItems"]

    def apk(self, url):
        req = urllib.request.Request(BASE + url, headers={"X-Forwarded-For": self.ip()})
        try:
            with urllib.request.urlopen(req) as r:
                return r.status, r.read(), r.headers
        except urllib.error.HTTPError as e:
            return e.code, e.read(), e.headers

    def test_status_reports_remaining(self):
        s, r = beta("GET", "")
        self.assertEqual(s, 200, r)
        self.assertEqual(r, {"open": self.limit - self.redeemed() > 0,
                             "remaining": self.limit - self.redeemed(), "limit": self.limit})

    def test_challenge_shape(self):
        s, ch = beta("POST", "/challenge", {})
        self.assertEqual(s, 200, ch)
        self.assertRegex(ch["nonce"], r"^[0-9a-f]{32}$")
        self.assertEqual(ch["bits"], int(_env("LOCKEMON_BETA_BITS")))
        self.assertGreater(ch["expires"], time.time() * 1000)

    def test_ticket_rejects_bad_pow(self):
        _, ch = beta("POST", "/challenge", {})
        bad = next(c for c in range(10_000) if not works(ch, c))
        s, r = beta("POST", "/ticket", dict(ch, counter=bad), ip=self.ip())
        self.assertEqual(s, 400, r)

    def test_ticket_rejects_tampered_sig(self):
        _, ch = beta("POST", "/challenge", {})
        tampered = solve(dict(ch, bits=0))
        s, r = beta("POST", "/ticket", tampered, ip=self.ip())
        self.assertEqual(s, 400, r)

    def test_ticket_rejects_expired(self):
        nonce, bits, expires = os.urandom(16).hex(), int(_env("LOCKEMON_BETA_BITS")), int(time.time() * 1000) - 1000
        sig = hmac.new(_env("LOCKEMON_BETA_SECRET").encode(), f"{nonce}|{bits}|{expires}".encode(),
                       hashlib.sha256).hexdigest()
        s, r = beta("POST", "/ticket", solve({"nonce": nonce, "bits": bits, "expires": expires, "sig": sig}),
                    ip=self.ip())
        self.assertEqual(s, 400, r)

    def test_nonce_single_use(self):
        _, ch = beta("POST", "/challenge", {})
        solved = solve(ch)
        s, r = beta("POST", "/ticket", solved, ip=self.ip())
        self.assertEqual(s, 200, r)
        self.forget(r["url"])
        s, r = beta("POST", "/ticket", solved, ip=self.ip())
        self.assertEqual(s, 409, r)

    def test_one_ticket_per_ip_per_day(self):
        ip = self.ip()
        self.ticket(ip)
        _, ch = beta("POST", "/challenge", {})
        s, r = beta("POST", "/ticket", solve(ch), ip=ip)
        self.assertEqual(s, 429, r)

    def test_token_redownload_does_not_consume(self):
        before = self.redeemed()
        url = self.ticket(self.ip())
        self.assertRegex(url, r"^/api/lockemon/beta/apk/[A-Za-z0-9]{43}$")
        with open(APK, "rb") as f:
            expected = f.read()
        for _ in range(2):
            s, body, headers = self.apk(url)
            self.assertEqual(s, 200, body)
            self.assertEqual(body, expected)
            self.assertEqual(headers["Content-Type"], "application/vnd.android.package-archive")
            self.assertEqual(headers["Content-Disposition"], 'attachment; filename="lockemon-beta.apk"')
        self.assertEqual(self.redeemed(), before + 1)
        self.assertEqual(beta("GET", "")[1]["remaining"], self.limit - before - 1)

    def test_unknown_token_is_gone(self):
        s, _, _ = self.apk("/api/lockemon/beta/apk/" + "x" * 43)
        self.assertEqual(s, 410)

    def test_closes_exactly_at_limit_under_concurrency(self):
        free = self.limit - self.redeemed()
        self.assertGreater(free, 0, "no quedan plazas libres en la instancia de pruebas")
        urls = [self.ticket(self.ip()) for _ in range(free + 3)]
        with ThreadPoolExecutor(len(urls)) as pool:
            codes = sorted(s for s, _, _ in pool.map(self.apk, urls))
        self.assertEqual(codes, [200] * free + [410] * 3)
        self.assertEqual(self.redeemed(), self.limit)
        s, r = beta("GET", "")
        self.assertEqual((r["open"], r["remaining"]), (False, 0))
        s, r = beta("POST", "/challenge", {})
        self.assertEqual(s, 410, r)

    def test_purge_keeps_redeemed_slots(self):
        kept, dropped = self.ticket(self.ip()), self.ticket(self.ip())
        self.assertEqual(self.apk(kept)[0], 200)
        before = self.redeemed()
        month_later = int(time.time() * 1000) + 31 * 24 * 60 * 60 * 1000
        s, r = call("POST", "/api/lockemon/beta/purge", {"now": month_later}, self.admin)
        self.assertEqual(s, 204, r)
        rows = {}
        for url in (kept, dropped):
            token_hash = hashlib.sha256(url.rsplit("/", 1)[1].encode()).hexdigest()
            _, r = call("GET", f"/api/collections/beta_downloads/records?filter=token_hash='{token_hash}'",
                        token=self.admin)
            rows[url] = r["items"]
        self.assertEqual(rows[dropped], [])
        self.assertEqual([row["ip_hash"] for row in rows[kept]], [""])
        self.assertEqual(self.redeemed(), before)

    def test_purge_requires_superuser(self):
        _, tok = self.user()
        s, _ = call("POST", "/api/lockemon/beta/purge", {}, tok)
        self.assertIn(s, (401, 403))

    def test_missing_apk_is_closed(self):
        os.rename(APK, APK + ".bak")
        try:
            s, r = beta("GET", "")
            self.assertEqual((s, r["open"]), (200, False))
            s, r = beta("POST", "/challenge", {})
            self.assertEqual(s, 503, r)
            self.assertEqual(r["message"].rstrip("."), "La beta aún no está abierta")  # PocketBase añade el punto
        finally:
            os.rename(APK + ".bak", APK)

    def test_schema_is_private(self):
        _, tok = self.user()
        for col in ("beta_downloads", "beta_nonces", "signup_ips"):
            s, _ = call("GET", f"/api/collections/{col}/records", token=tok)
            self.assertIn(s, (403, 404), col)
            s, r = call("GET", f"/api/collections/{col}/records", token=self.admin)
            self.assertEqual(s, 200, (col, r))

    def test_client_cannot_write_terms(self):
        u, tok = self.user()
        s, r = call("PATCH", f"/api/collections/users/records/{u['id']}",
                    {"terms_version": "x", "terms_accepted": "2020-01-01 00:00:00.000Z", "name": "Nuevo"}, tok)
        self.assertEqual(s, 200, r)
        self.assertEqual(r["name"], "Nuevo")
        _, r = call("GET", f"/api/collections/users/records/{u['id']}", token=self.admin)
        self.assertEqual((r["terms_version"], r["terms_accepted"]), ("", ""))
        # el superusuario sí puede
        s, r = call("PATCH", f"/api/collections/users/records/{u['id']}", {"terms_version": "2026-12-03"}, self.admin)
        self.assertEqual((s, r["terms_version"]), (200, "2026-12-03"))

    def app_get(self, path, token=None):
        req = urllib.request.Request(BASE + "/api/lockemon/app" + path, headers={"X-Forwarded-For": self.ip()})
        if token:
            req.add_header("Authorization", token)
        try:
            with urllib.request.urlopen(req) as r:
                return r.status, r.read(), r.headers
        except urllib.error.HTTPError as e:
            return e.code, e.read(), e.headers

    def test_latest_returns_manifest(self):
        s, _, _ = self.app_get("/latest")
        self.assertEqual(s, 404)
        manifest = {"versionCode": 2, "versionName": "0.2.0", "sha256": "ab" * 32, "size": 1024, "notes": "Notas"}
        with open(LATEST, "w") as f:
            json.dump(manifest, f)
        try:
            s, body, h = self.app_get("/latest")
            self.assertEqual(s, 200)
            self.assertEqual(json.loads(body), manifest)
            self.assertEqual(h["Cache-Control"], "public, max-age=300")
        finally:
            os.remove(LATEST)

    def test_apk_requires_auth(self):
        s, _, _ = self.app_get("/apk")
        self.assertEqual(s, 401)

    def test_apk_with_auth_does_not_count(self):
        _, tok = self.user()
        _, before = beta("GET", "")
        s, body, h = self.app_get("/apk", tok)
        self.assertEqual(s, 200)
        with open(APK, "rb") as f:
            self.assertEqual(body, f.read())
        self.assertEqual(h["Content-Type"], "application/vnd.android.package-archive")
        _, after = beta("GET", "")
        self.assertEqual(after["remaining"], before["remaining"])


if __name__ == "__main__":
    unittest.main()
