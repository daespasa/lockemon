import unittest

import test_api
from test_api import call


class BetaTest(unittest.TestCase):
    # Reutiliza los ayudantes de ApiTest sin heredar sus pruebas.
    setUpClass = classmethod(test_api.ApiTest.setUpClass.__func__)
    setUp = test_api.ApiTest.setUp
    _cleanup = test_api.ApiTest._cleanup
    make = test_api.ApiTest.make
    user = test_api.ApiTest.user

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


if __name__ == "__main__":
    unittest.main()
