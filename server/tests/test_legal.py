import hashlib
import hmac
import json
import urllib.error
import urllib.request
import uuid
import unittest

import test_api
from test_api import BASE, _env, call

TERMS = "2026-12-03"


def signup(ip, extra=None):
    pw = "pass-" + uuid.uuid4().hex
    body = {"email": f"{uuid.uuid4().hex[:10]}@test.local", "password": pw, "passwordConfirm": pw,
            "name": "T", "color": "#3E7A34", **(extra or {})}
    req = urllib.request.Request(BASE + "/api/collections/users/records", method="POST",
                                 headers={"X-Forwarded-For": ip, "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, json.dumps(body).encode()) as r:
            return r.status, json.loads(r.read())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")


class SignupTest(unittest.TestCase):
    setUpClass = classmethod(test_api.ApiTest.setUpClass.__func__)

    def setUp(self):
        self.ips, self.users = set(), []
        self.addCleanup(self._cleanup)

    def _cleanup(self):
        for uid in self.users:
            call("DELETE", f"/api/collections/users/records/{uid}", token=self.admin)
        secret = _env("LOCKEMON_IP_SECRET").encode()
        for ip in self.ips:
            h = hmac.new(secret, ip.encode(), hashlib.sha256).hexdigest()
            _, r = call("GET", f"/api/collections/signup_ips/records?filter=ip_hash%3D%27{h}%27&perPage=50", token=self.admin)
            for it in r.get("items", []):
                call("DELETE", f"/api/collections/signup_ips/records/{it['id']}", token=self.admin)

    def ok(self, ip, extra=None):
        self.ips.add(ip)
        s, r = signup(ip, extra)
        if s == 200:
            self.users.append(r["id"])
        return s, r

    def test_signup_requires_terms(self):
        ip = "198.51.100.8"
        self.assertEqual(self.ok(ip)[0], 400)
        self.assertEqual(self.ok(ip, {"terms_version": "2020-01-01", "terms_accepted_now": True})[0], 400)
        self.assertEqual(self.ok(ip, {"terms_version": TERMS})[0], 400)
        s, r = self.ok(ip, {"terms_version": TERMS, "terms_accepted_now": True})
        self.assertEqual(s, 200, r)
        _, u = call("GET", f"/api/collections/users/records/{r['id']}", token=self.admin)
        self.assertEqual(u["terms_version"], TERMS)
        self.assertTrue(u["terms_accepted"])

    def test_signup_ignores_client_terms_accepted(self):
        s, r = self.ok("198.51.100.9", {"terms_version": TERMS, "terms_accepted_now": True,
                                         "terms_accepted": "2001-01-01 00:00:00.000Z"})
        self.assertEqual(s, 200, r)
        _, u = call("GET", f"/api/collections/users/records/{r['id']}", token=self.admin)
        self.assertGreater(u["terms_accepted"][:4], "2020")

    def test_signup_caps_three_per_ip_per_day(self):
        ok = {"terms_version": TERMS, "terms_accepted_now": True}
        codes = [self.ok("198.51.100.7", ok)[0] for _ in range(4)]
        self.assertEqual(codes, [200, 200, 200, 429])
        s, r = self.ok("198.51.100.7", ok)
        self.assertEqual(r["message"], "Demasiadas cuentas nuevas desde esta conexión. Prueba mañana.")

    def test_superuser_exempt(self):
        _, r = call("POST", "/api/collections/users/records", {
            "email": f"{uuid.uuid4().hex[:10]}@test.local", "password": "pass-abcdefgh", "passwordConfirm": "pass-abcdefgh",
            "name": "T", "color": "#3E7A34", "terms_version": "x"}, self.admin)
        self.users.append(r["id"])
        self.assertEqual(r["terms_version"], "x")


if __name__ == "__main__":
    unittest.main()
