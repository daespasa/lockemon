import json
import os
import unittest
import urllib.error
import urllib.request
import uuid

BASE = os.environ.get("LOCKEMON_API", "http://localhost:8090")


def _env(name):
    if name in os.environ:
        return os.environ[name]
    path = os.path.join(os.path.dirname(__file__), "..", "..", "deploy", ".env")
    with open(path) as f:
        for line in f:
            if line.startswith(name + "="):
                return line.split("=", 1)[1].strip()
    raise KeyError(name)


def call(method, path, body=None, token=None):
    req = urllib.request.Request(BASE + path, method=method)
    if token:
        req.add_header("Authorization", token)
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, data) as r:
            return r.status, json.loads(r.read() or b"{}")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")


class ApiTest(unittest.TestCase):
    def setUp(self):
        _, r = call("POST", "/api/collections/_superusers/auth-with-password",
                    {"identity": _env("PB_ADMIN_EMAIL"), "password": _env("PB_ADMIN_PASSWORD")})
        self.admin = r["token"]
        self.created = []  # (collection, id), borrado en orden inverso
        self.addCleanup(self._cleanup)

    def _cleanup(self):
        for col, rid in reversed(self.created):
            call("DELETE", f"/api/collections/{col}/records/{rid}", token=self.admin)

    def make(self, col, body):
        s, r = call("POST", f"/api/collections/{col}/records", body, self.admin)
        self.assertEqual(s, 200, r)
        self.created.append((col, r["id"]))
        return r

    def user(self):
        pw = "pass-" + uuid.uuid4().hex
        u = self.make("users", {"email": f"{uuid.uuid4().hex[:10]}@test.local", "password": pw,
                                "passwordConfirm": pw, "name": "T", "color": "#3E7A34"})
        _, r = call("POST", "/api/collections/users/auth-with-password",
                    {"identity": u["email"], "password": pw})
        return u, r["token"]

    def room_with_member(self, user):
        room = self.make("rooms", {"name": "R", "game": "emerald-es", "rom_sha1": "0" * 40,
                                   "invite_code": uuid.uuid4().hex[:6], "owner": user["id"],
                                   "admins": [user["id"]]})
        member = self.make("members", {"room": room["id"], "user": user["id"],
                                       "emulator_mode": "integrated"})
        return room, member

    def test_member_reads_own_room(self):
        u, tok = self.user()
        room, _ = self.room_with_member(u)
        s, r = call("GET", f"/api/collections/rooms/records/{room['id']}", token=tok)
        self.assertEqual(s, 200, r)

    def test_non_member_cannot_read_room_events(self):
        u, _ = self.user()
        _, other = self.user()
        room, member = self.room_with_member(u)
        self.make("events", {"room": room["id"], "member": member["id"], "kind": "joined", "payload": {}})
        s, r = call("GET", f"/api/collections/events/records?filter=room='{room['id']}'", token=other)
        self.assertEqual((s, r["items"]), (200, []))
        s, r = call("GET", f"/api/collections/rooms/records/{room['id']}", token=other)
        self.assertEqual(s, 404)

    def test_member_sees_room_events_and_peer_names_only(self):
        u, tok = self.user()
        v, _ = self.user()
        room, member = self.room_with_member(u)
        self.make("members", {"room": room["id"], "user": v["id"], "emulator_mode": "external"})
        self.make("events", {"room": room["id"], "member": member["id"], "kind": "joined", "payload": {}})
        s, r = call("GET", f"/api/collections/events/records?filter=room='{room['id']}'", token=tok)
        self.assertEqual(len(r["items"]), 1)
        s, r = call("GET", f"/api/collections/users/records/{v['id']}", token=tok)
        self.assertEqual(s, 200, r)
        self.assertEqual(r["name"], "T")
        self.assertNotIn("email", r)

    def test_cannot_create_snapshot_for_other_member(self):
        u, tok = self.user()
        v, _ = self.user()
        _, mine = self.room_with_member(u)
        _, theirs = self.room_with_member(v)
        s, _ = call("POST", "/api/collections/snapshots/records",
                    {"member": theirs["id"], "summary": {}}, tok)
        self.assertEqual(s, 400)
        s, r = call("POST", "/api/collections/snapshots/records",
                    {"member": mine["id"], "summary": {}}, tok)
        self.assertEqual(s, 200, r)
        self.created.append(("snapshots", r["id"]))

    def test_member_cannot_touch_dead_pids_or_delete_member(self):
        u, tok = self.user()
        _, member = self.room_with_member(u)
        path = f"/api/collections/members/records/{member['id']}"
        s, _ = call("PATCH", path, {"dead_pids": [1]}, tok)
        self.assertIn(s, (400, 403, 404))
        s, r = call("PATCH", path, {"emulator_mode": "external"}, tok)
        self.assertEqual(s, 200, r)
        s, _ = call("DELETE", path, token=tok)
        self.assertIn(s, (403, 404))

    def test_sav_file_is_protected(self):
        u, tok = self.user()
        _, other = self.user()
        _, member = self.room_with_member(u)
        boundary = "xBOUNDARYx"
        body = (f'--{boundary}\r\nContent-Disposition: form-data; name="member"\r\n\r\n{member["id"]}\r\n'
                f'--{boundary}\r\nContent-Disposition: form-data; name="sav"; filename="a.sav.bin"\r\n'
                f'Content-Type: application/octet-stream\r\n\r\nDATA\r\n--{boundary}--\r\n').encode()
        req = urllib.request.Request(BASE + "/api/collections/snapshots/records", body, method="POST",
                                     headers={"Authorization": tok,
                                              "Content-Type": "multipart/form-data; boundary=" + boundary})
        with urllib.request.urlopen(req) as r:
            snap = json.loads(r.read())
        self.created.append(("snapshots", snap["id"]))
        url = f"/api/files/snapshots/{snap['id']}/{snap['sav']}"

        def get(path):
            try:
                with urllib.request.urlopen(BASE + path) as r:
                    return r.status
            except urllib.error.HTTPError as e:
                return e.code

        self.assertIn(get(url), (403, 404))
        _, t = call("POST", "/api/files/token", {}, other)
        self.assertIn(get(url + "?token=" + t["token"]), (403, 404))
        _, t = call("POST", "/api/files/token", {}, tok)
        self.assertEqual(get(url + "?token=" + t["token"]), 200)

    def test_client_cannot_create_events(self):
        u, tok = self.user()
        room, member = self.room_with_member(u)
        s, _ = call("POST", "/api/collections/events/records",
                    {"room": room["id"], "member": member["id"], "kind": "badge", "payload": {}}, tok)
        self.assertIn(s, (400, 403))


if __name__ == "__main__":
    unittest.main()
