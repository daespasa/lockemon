import hashlib
import hmac
import ipaddress
import json
import time
import urllib.error
import urllib.request
import uuid
import unittest
from concurrent.futures import ThreadPoolExecutor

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
            a = ipaddress.ip_address(ip)  # misma normalizacion que lib/iphash.js
            norm = ":".join(f"{int(x, 16):x}" for x in a.exploded.split(":")[:4]) + "::/64" if a.version == 6 else ip
            h = hmac.new(secret, norm.encode(), hashlib.sha256).hexdigest()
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

    def test_ipv6_counts_per_64(self):
        ok = {"terms_version": TERMS, "terms_accepted_now": True}
        codes = [self.ok(f"2001:db8:1:2::{c}", ok)[0] for c in "abc"]
        self.assertEqual(codes + [self.ok("2001:db8:1:2:0:0:0:d", ok)[0]], [200, 200, 200, 429])
        self.assertEqual(self.ok("2001:db8:1:3::a", ok)[0], 200)

    def test_failed_signup_keeps_slot(self):
        ok = {"terms_version": TERMS, "terms_accepted_now": True}
        for _ in range(4):
            self.assertEqual(self.ok("198.51.100.11", {**ok, "avatar": "cat"})[0], 400)
        self.assertEqual([self.ok("198.51.100.11", ok)[0] for _ in range(3)], [200] * 3)

    def test_parallel_signups_respect_cap(self):
        ok = {"terms_version": TERMS, "terms_accepted_now": True}
        with ThreadPoolExecutor(6) as ex:
            codes = sorted(ex.map(lambda _: self.ok("198.51.100.12", ok)[0], range(6)))
        self.assertEqual(codes, [200, 200, 200, 429, 429, 429])

    def test_superuser_exempt(self):
        _, r = call("POST", "/api/collections/users/records", {
            "email": f"{uuid.uuid4().hex[:10]}@test.local", "password": "pass-abcdefgh", "passwordConfirm": "pass-abcdefgh",
            "name": "T", "color": "#3E7A34", "terms_version": "x"}, self.admin)
        self.users.append(r["id"])
        self.assertEqual(r["terms_version"], "x")


class AccountTest(unittest.TestCase):
    # Solo los ayudantes de ApiTest: heredarla repetiria toda su bateria.
    setUpClass = classmethod(test_api.ApiTest.setUpClass.__func__)
    setUp, _cleanup, make, user, room_with_member = (
        test_api.ApiTest.setUp, test_api.ApiTest._cleanup, test_api.ApiTest.make,
        test_api.ApiTest.user, test_api.ApiTest.room_with_member)

    def pw_user(self):
        pw = "pass-" + uuid.uuid4().hex
        u = self.make("users", {"email": f"{uuid.uuid4().hex[:10]}@test.local", "password": pw,
                                "passwordConfirm": pw, "name": "T", "color": "#3E7A34"})
        _, r = call("POST", f"/api/collections/users/impersonate/{u['id']}", {"duration": 3600}, self.admin)
        return u, r["token"], pw

    def test_accept_terms_updates_user(self):
        u, tok, _ = self.pw_user()
        self.assertEqual(call("POST", "/api/lockemon/account/terms", {"terms_version": "2020-01-01"}, tok)[0], 400)
        s, r = call("POST", "/api/lockemon/account/terms", {"terms_version": TERMS}, tok)
        self.assertEqual((s, r), (200, {"terms_version": TERMS}))
        _, got = call("GET", f"/api/collections/users/records/{u['id']}", token=tok)
        self.assertEqual(got["terms_version"], TERMS)
        self.assertTrue(got["terms_accepted"])

    def test_delete_wrong_password_400(self):
        u, tok, _ = self.pw_user()
        self.assertEqual(call("POST", "/api/lockemon/account/delete", {"password": "nope"}, tok)[0], 400)
        self.assertEqual(call("GET", f"/api/collections/users/records/{u['id']}", token=self.admin)[0], 200)

    def test_delete_owner_alone_removes_room(self):
        u, tok, pw = self.pw_user()
        room, _ = self.room_with_member(u)
        self.assertEqual(call("POST", "/api/lockemon/account/delete", {"password": pw}, tok)[0], 204)
        self.assertEqual(call("GET", f"/api/collections/users/records/{u['id']}", token=self.admin)[0], 404)
        self.assertEqual(call("GET", f"/api/collections/rooms/records/{room['id']}", token=self.admin)[0], 404)

    def test_delete_owner_with_members_transfers_room(self):
        u, tok, pw = self.pw_user()
        room, _ = self.room_with_member(u)
        other, _ = self.user()
        third, _ = self.user()
        self.make("members", {"room": room["id"], "user": other["id"], "emulator_mode": "integrated"})
        self.make("members", {"room": room["id"], "user": third["id"], "emulator_mode": "integrated"})
        self.assertEqual(call("POST", "/api/lockemon/account/delete", {"password": pw}, tok)[0], 204)
        s, r = call("GET", f"/api/collections/rooms/records/{room['id']}", token=self.admin)
        self.assertEqual(s, 200)
        self.assertEqual(r["owner"], other["id"])
        self.assertIn(other["id"], r["admins"])
        self.assertNotIn(u["id"], r["admins"])

    def test_zz_delete_password_is_rate_limited(self):
        # Agota el cupo (5 cada 10 s; otros tests ya gastan parte) y espera a que se libere la ventana.
        _, tok, _ = self.pw_user()
        codes = [call("POST", "/api/lockemon/account/delete", {"password": "nope"}, tok)[0] for _ in range(7)]
        self.assertIn(400, codes)
        self.assertEqual(codes[-1], 429)
        time.sleep(11)

    def test_pilot_user_without_terms_can_still_use_api(self):
        u, tok = self.user()
        self.assertFalse(u.get("terms_version"))
        self.assertEqual(call("GET", "/api/collections/rooms/records", token=tok)[0], 200)


if __name__ == "__main__":
    unittest.main()
