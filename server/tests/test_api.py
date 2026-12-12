from binascii import crc_hqx
from pathlib import Path

import json
import os
import struct
import time
import unittest
import urllib.error
import urllib.parse
import urllib.request
import uuid
from contextvars import ContextVar

BASE = os.environ.get("LOCKEMON_API", "http://localhost:8090")
TEST_IP = ContextVar("test_ip", default=None)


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
    if TEST_IP.get():
        req.add_header("X-Forwarded-For", TEST_IP.get())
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



def emerald_sav(summary, previous=None, profile=None):
    """Genera sectores sintéticos en memoria para el contrato de subida."""
    small, large, flags_offset, first_badge, clear = profile or (3884, 15752, 0x1270, 0x867, 0x864)
    sizes = [small, 3968, 3968, 3968, large - 3968 * 3] + [3968] * 8 + [2000]
    sram = bytearray(0x20010)
    for slot, data in enumerate((summary, previous)):
        if data is None:
            continue
        sections = [bytearray(size) for size in sizes]
        seconds = data.get("playSeconds", 0)
        struct.pack_into("<HHHBB", sections[0], 0x0A, data.get("trainerId", 1),
                         data.get("secretId", 2), seconds // 3600, seconds // 60 % 60, seconds % 60)
        flags = list(range(first_badge, first_badge + data.get("badges", 0)))
        if data.get("hallOfFame", False):
            flags.append(clear)
        for flag in flags:
            offset = flags_offset + flag // 8
            sections[1 + offset // 3968][offset % 3968] |= 1 << (flag % 8)
        for i, section in enumerate(sections):
            start = slot * 0xE000 + ((i + 3 + slot) % 14) * 0x1000
            sram[start:start + len(section)] = section
            total = sum(v[0] for v in struct.iter_unpack("<I", section)) & 0xFFFFFFFF
            checksum = ((total >> 16) + (total & 0xFFFF)) & 0xFFFF
            struct.pack_into("<HHII", sram, start + 0xFF4, i, checksum, 0x08012025, data["saveIndex"])
    return bytes(sram)


def gen4_sav(game, index, badges, hall_of_fame=False):
    import binascii
    general, storage, length, excluded, trainer = {
        "ADAE": (0xC100, 0xC100, 0x121E0, 20, 0x64),
        "CPUE": (0xCF2C, 0xCF2C, 0x121E4, 20, 0x68),
        "IPKS": (0xF628, 0xF700, 0x12310, 16, 0x64),
    }[game]
    save = bytearray(b"\xff" * 0x80000)
    base = 0x40000
    for block_id, (start, size) in enumerate(((base, general), (base + storage, length))):
        save[start:start + size] = bytes(size)
        if excluded == 20:
            struct.pack_into("<I", save, start + size - 20, 1)
        struct.pack_into("<IIIH", save, start + size - 16, index, size, 0x20060623, block_id)
    struct.pack_into("<HH", save, base + trainer + 0x10, 123, 456)
    save[base + trainer + 0x1A] = (1 << min(8, badges)) - 1
    save[base + trainer + 0x1D] = int(hall_of_fame)
    save[base + trainer + 0x1F] = (1 << max(0, badges - 8)) - 1
    struct.pack_into("<HBB", save, base + trainer + 0x22, 2, 3, 4)
    for start, size in ((base, general), (base + storage, length)):
        crc = binascii.crc_hqx(save[start:start + size - excluded], 0xffff)
        struct.pack_into("<H", save, start + size - 2, crc)
    return bytes(save)


def gen5_sav(game, index, badge_flags=255, fame=False):
    family = "bw" if game.startswith(("IRA", "IRB")) else "b2w2"
    resources = Path(__file__).resolve().parents[2] / "core-nds/src/main/resources/dev/lockemon/nds"
    blocks = [tuple(int(field, 16) for field in line.split())
              for line in (resources / f"{family}-blocks.txt").read_text().splitlines()]
    result = bytearray(0x80000)
    struct.pack_into("<HH", result, 0x19414, 123, 456)
    struct.pack_into("<HBB", result, 0x19424, 2, 3, 4)
    result[0x21204 if family == "bw" else 0x21104] = badge_flags
    result[0x1d93c] = int(fame)
    table, length, checksum, _ = blocks[-1]
    struct.pack_into("<II", result, table + length, index, checksum + 2)
    for offset, length, local, mirror in blocks:
        value = crc_hqx(result[offset:offset + length], 0xffff)
        struct.pack_into("<H", result, local, value)
        struct.pack_into("<H", result, mirror, value)
    return bytes(result)


def send_snapshot(token, member, summary, sav=None):
    if sav is None:
        sav = emerald_sav(summary)
    boundary = uuid.uuid4().hex
    fields = "".join(
        f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"\r\n\r\n{value}\r\n'
        for name, value in (("member", member), ("summary", json.dumps(summary)))
    )
    header = (f'--{boundary}\r\nContent-Disposition: form-data; name="sav"; filename="game.sav.bin"\r\n'
              f'Content-Type: application/octet-stream\r\n\r\n')
    body = fields.encode() + header.encode() + sav + f"\r\n--{boundary}--\r\n".encode()
    req = urllib.request.Request(BASE + "/api/collections/snapshots/records", body, method="POST",
                                 headers={"Authorization": token,
                                          "Content-Type": "multipart/form-data; boundary=" + boundary})
    if TEST_IP.get():
        req.add_header("X-Forwarded-For", TEST_IP.get())
    try:
        with urllib.request.urlopen(req) as r:
            return r.status, json.loads(r.read())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read())


class ApiTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        # Un solo login de superusuario: *:auth tiene limite por IP (3_rate_limits.js).
        _, r = call("POST", "/api/collections/_superusers/auth-with-password",
                    {"identity": _env("PB_ADMIN_EMAIL"), "password": _env("PB_ADMIN_PASSWORD")})
        cls.admin = r["token"]

    def setUp(self):
        # Una IP por caso evita agotar cupos entre pruebas y permite probar el límite dentro de un caso.
        ip = TEST_IP.set(f"2001:db8:{uuid.uuid4().int & 0xffff:x}:{uuid.uuid4().int & 0xffff:x}::1")
        self.addCleanup(TEST_IP.reset, ip)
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
        # Token por suplantacion (superusuario, sin limite) en vez de login: no gasta el cupo de *:auth.
        _, r = call("POST", f"/api/collections/users/impersonate/{u['id']}", {"duration": 3600}, self.admin)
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

    def test_users_avatar_on_signup_and_update(self):
        from test_legal import signup  # alta pública, como la app: con condiciones y desde una IP propia
        ip = f"198.51.100.{uuid.uuid4().int % 200 + 20}"
        terms = {"terms_version": "2026-12-03", "terms_accepted_now": True}
        self.assertEqual(signup(ip, {**terms, "avatar": "cat"})[0], 400)
        s, u = signup(ip, {**terms, "avatar": "girl"})
        self.assertEqual(s, 200, u)
        self.created.append(("users", u["id"]))
        _, r = call("POST", f"/api/collections/users/impersonate/{u['id']}", {"duration": 3600}, self.admin)
        s, r = call("PATCH", f"/api/collections/users/records/{u['id']}", {"avatar": "boy"}, r["token"])
        self.assertEqual((s, r.get("avatar")), (200, "boy"), r)
        v, tok = self.user()
        room, _ = self.room_with_member(v)
        self.make("members", {"room": room["id"], "user": u["id"], "emulator_mode": "external"})
        s, r = call("GET", f"/api/collections/users/records/{u['id']}", token=tok)
        self.assertEqual((s, r.get("avatar")), (200, "boy"), r)
        self.assertEqual(call("PATCH", f"/api/collections/users/records/{u['id']}", {"avatar": "girl"}, tok)[0], 404)

    def test_cannot_create_snapshot_for_other_member(self):
        u, tok = self.user()
        v, _ = self.user()
        _, mine = self.room_with_member(u)
        _, theirs = self.room_with_member(v)
        s, _ = send_snapshot(tok, theirs["id"], {"saveIndex": 1})
        self.assertEqual(s, 400)
        s, r = send_snapshot(tok, mine["id"], {"saveIndex": 1})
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
        room, member = self.room_with_member(u)
        peer_user, peer = self.user()
        self.make("members", {"room": room["id"], "user": peer_user["id"], "emulator_mode": "integrated"})
        status, snap = send_snapshot(tok, member["id"], {"saveIndex": 1})
        self.assertEqual(status, 200, snap)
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
        peer_view = f"/api/collections/snapshots/records/{snap['id']}"
        self.assertEqual(call("GET", peer_view, token=peer)[0], 200)
        _, peer_file = call("POST", "/api/files/token", {}, peer)
        self.assertIn(get(url + "?token=" + peer_file["token"]), (403, 404))
        _, t = call("POST", "/api/files/token", {}, tok)
        self.assertEqual(get(url + "?token=" + t["token"]), 200)

    def test_reactions_are_idempotent_and_private_to_the_room(self):
        actor, owner, room = self.room_via_api()
        _, peer, _ = self.join_room(room["room"])
        _, stranger = self.user()
        event = self.make("events", {"room": room["room"], "member": room["member"],
                                    "kind": "badge", "payload": {"badge": 1}})
        path = f"/api/lockemon/events/{event['id']}/react"
        self.assertEqual(call("POST", path, {"kind": "fire", "active": True}, stranger)[0], 403)
        self.assertEqual(call("POST", path, {"kind": "other", "active": True}, peer)[0], 400)
        for token in (owner, owner, peer):
            self.assertEqual(call("POST", path, {"kind": "fire", "active": True}, token)[0], 200)
        records = "/api/collections/event_reactions/records"
        self.assertEqual(call("GET", records, token=peer)[1]["totalItems"], 2)
        self.assertEqual(call("GET", records, token=stranger)[1]["totalItems"], 0)
        self.assertIn(call("POST", records, {"event": event["id"], "room": room["room"],
                                            "user": actor["id"], "kind": "wow"}, owner)[0], (400, 403))
        for _ in range(2):
            self.assertEqual(call("POST", path, {"kind": "fire", "active": False}, owner)[0], 200)
        self.assertEqual(call("GET", records, token=peer)[1]["totalItems"], 1)

    def test_tournament_draw_advancement_and_reward(self):
        owner, owner_token = self.user()
        room, _ = self.room_with_member(owner)
        players = {owner["id"]: owner_token}
        for _ in range(2):
            user, token = self.user()
            self.make("members", {"room": room["id"], "user": user["id"], "emulator_mode": "integrated"})
            players[user["id"]] = token
        _, outsider = self.user()
        root = "/api/lockemon/tournaments"
        request = {"room": room["id"], "name": "Copa", "format": "libre"}
        self.assertEqual(call("POST", root, request, outsider)[0], 403)
        self.assertEqual(call("POST", root, {**request, "format": "level_cap"}, owner_token)[0], 400)
        status, record = call("POST", root, request, owner_token)
        self.assertEqual(status, 200, record)
        tournament = f"{root}/{record['id']}"
        for token in players.values():
            self.assertEqual(call("POST", tournament + "/entry", {"active": True}, token)[0], 200)
        self.assertEqual(call("POST", tournament + "/draw", {}, owner_token)[0], 200)
        matches = "/api/collections/tournament_matches/records"
        self.assertEqual(call("GET", matches, token=outsider)[1]["items"], [])
        board = call("GET", matches, token=owner_token)[1]["items"]
        self.assertEqual(len(board), 3)
        opening = next(m for m in board if m["round"] == 1 and m["status"] == "pending")
        for match in (opening, next(m for m in board if m["round"] == 2)):
            match = call("GET", f"{matches}/{match['id']}", token=owner_token)[1]
            winner, other = match["player_a"], match["player_b"]
            path = f"{root}/matches/{match['id']}/result"
            self.assertEqual(call("POST", path, {"winner": winner}, outsider)[0], 403)
            self.assertEqual(call("POST", path, {"winner": winner}, players[winner])[0], 200)
            for _ in range(2):
                self.assertEqual(call("POST", path, {"winner": winner}, players[other])[0], 200)
        final = call("GET", f"/api/collections/tournaments/records/{record['id']}", token=owner_token)[1]
        self.assertEqual((final["status"], final["winner"]), ("finished", winner))
        balance = call("GET", f"/api/collections/members/records?filter=user='{winner}'", token=self.admin)[1]
        expected = 300 if winner == opening["player_a"] else 150
        self.assertEqual(balance["items"][0]["pokedollars"], expected)

    def test_tournament_uses_saved_level_cap_and_duel_reward(self):
        owner, owner_token = self.user()
        guest, guest_token = self.user()
        room, member = self.room_with_member(owner)
        self.make("members", {"room": room["id"], "user": guest["id"], "emulator_mode": "integrated"})
        rules = {"overrides": {"levelCap": {"mode": "fixed", "level": 35}, "coins": {"duel": 275}}}
        status, saved = call("POST", f"/api/lockemon/rooms/{room['id']}/rules", rules, owner_token)
        self.assertEqual(status, 200, saved)
        root = "/api/lockemon/tournaments"
        status, tournament = call("POST", root, {"room": room["id"], "name": "Copa", "format": "level_cap"}, owner_token)
        self.assertEqual(status, 200, tournament)
        path = f"{root}/{tournament['id']}"
        stored = call("GET", f"/api/collections/tournaments/records/{tournament['id']}", token=owner_token)[1]
        self.assertEqual(stored["level_cap"], 35)
        for token in (owner_token, guest_token):
            self.assertEqual(call("POST", path + "/entry", {"active": True}, token)[0], 200)
        self.assertEqual(call("POST", path + "/draw", {}, owner_token)[0], 200)
        match = call("GET", "/api/collections/tournament_matches/records", token=owner_token)[1]["items"][0]
        result = f"{root}/matches/{match['id']}/result"
        for _ in range(2):
            self.assertEqual(call("POST", result, {"winner": owner["id"]}, owner_token)[0], 200)
        self.assertEqual(self.get("members", member["id"])["pokedollars"], 275)

    def test_four_player_bracket_requires_cross_confirmation(self):
        owner, owner_token = self.user()
        room, _ = self.room_with_member(owner)
        tokens = {}
        root = "/api/lockemon/tournaments"
        status, tournament = call("POST", root, {"room": room["id"], "name": "Copa de cuatro", "format": "libre"}, owner_token)
        self.assertEqual(status, 200, tournament)
        for _ in range(4):
            user, token = self.user()
            self.make("members", {"room": room["id"], "user": user["id"], "emulator_mode": "integrated"})
            tokens[user["id"]] = token
            self.assertEqual(call("POST", f"{root}/{tournament['id']}/entry", {"active": True}, token)[0], 200)
        self.assertEqual(call("POST", f"{root}/{tournament['id']}/draw", {}, owner_token)[0], 200)
        matches = "/api/collections/tournament_matches/records"
        board = call("GET", matches, token=owner_token)[1]["items"]
        opening = [match for match in board if match["round"] == 1]
        self.assertEqual(len(opening), 2)
        self.assertEqual({player for match in opening for player in (match["player_a"], match["player_b"])}, set(tokens))
        for match in opening:
            first, second = match["player_a"], match["player_b"]
            path = f"{root}/matches/{match['id']}/result"
            for _ in range(2):
                self.assertEqual(call("POST", path, {"winner": first}, tokens[first])[0], 200)
            self.assertEqual(call("GET", f"{matches}/{match['id']}", token=owner_token)[1]["status"], "reported")
            self.assertEqual(call("POST", path, {"winner": second}, tokens[second])[0], 409)
            self.assertEqual(call("POST", path, {"winner": first}, tokens[second])[0], 200)
        final_id = next(match["id"] for match in board if match["round"] == 2)
        final = call("GET", f"{matches}/{final_id}", token=owner_token)[1]
        self.assertEqual({final["player_a"], final["player_b"]}, {match["player_a"] for match in opening})
        self.assertEqual(call("POST", f"{root}/matches/{final_id}/result", {"winner": final["player_a"]}, owner_token)[0], 200)
        completed = call("GET", f"/api/collections/tournaments/records/{tournament['id']}", token=owner_token)[1]
        self.assertEqual((completed["status"], completed["winner"]), ("finished", final["player_a"]))

    @unittest.skipUnless(os.environ.get("LOCKEMON_TEST_TOURNAMENT_ENGINE"), "No hay simulador aislado")
    def test_native_battle_confirms_tournament_from_engine_only(self):
        owner, owner_token = self.user()
        guest, guest_token = self.user()
        _, outsider = self.user()
        room, _ = self.room_with_member(owner)
        self.make("members", {"room": room["id"], "user": guest["id"], "emulator_mode": "integrated"})
        root = "/api/lockemon/tournaments"
        status, record = call("POST", root, {"room": room["id"], "name": "Copa Gen 3", "format": "libre"}, owner_token)
        self.assertEqual(status, 200, record)
        for token in (owner_token, guest_token):
            self.assertEqual(call("POST", f"{root}/{record['id']}/entry", {"active": True}, token)[0], 200)
        self.assertEqual(call("POST", f"{root}/{record['id']}/draw", {}, owner_token)[0], 200)
        match = call("GET", "/api/collections/tournament_matches/records", token=owner_token)[1]["items"][0]
        path = f"{root}/matches/{match['id']}/battle"
        self.assertEqual(call("POST", path, {}, outsider)[0], 403)
        self.assertEqual(call("POST", path, {"team": "Especie inexistente\n- Tackle"}, owner_token)[0], 400)
        self.assertEqual(call("POST", path, {}, owner_token)[1]["ready"], [False, False])
        self.assertEqual(call("POST", path, {"team": "Zapdos\n- Thunderbolt"}, owner_token)[0], 200)
        status, view = call("POST", path, {"team": "Squirtle\nLevel: 1\n- Tackle"}, guest_token)
        self.assertEqual(status, 200, view)
        self.assertEqual(view["request"]["active"][0]["moves"][0]["move"], "Tackle")
        self.assertEqual(call("POST", f"{root}/matches/{match['id']}/result", {"winner": guest["id"]}, owner_token)[0], 409)
        direct = "/api/collections/tournament_battles/records"
        self.assertIn(call("GET", direct, token=guest_token)[0], (403, 404))
        stale = {"choice": "move 1", "turn": 1, "rematch": 0}
        self.assertEqual(call("POST", path, stale, guest_token)[0], 409)
        for token in (owner_token, guest_token):
            status, view = call("POST", path, {"choice": "move 1", "turn": 0, "rematch": 0}, token)
            self.assertEqual(status, 200, view)
        self.assertEqual(view["winner"], owner["id"])
        self.assertTrue(any(line.startswith("|move|") for line in view["history"]))
        self.assertEqual({sprite["number"] for sprite in view["active"]}, {7, 145})
        final = call("GET", f"/api/collections/tournaments/records/{record['id']}", token=guest_token)[1]
        self.assertEqual((final["status"], final["winner"]), ("finished", owner["id"]))

    @unittest.skipUnless(os.environ.get("LOCKEMON_TEST_TOURNAMENT_ENGINE"), "No hay simulador aislado")
    def test_gen4_tournament_plays_a_complete_showdown_battle(self):
        self._nds_battle("CPUS", 4, "Garchomp", 445)

    @unittest.skipUnless(os.environ.get("LOCKEMON_TEST_TOURNAMENT_ENGINE"), "No hay simulador aislado")
    def test_gen5_tournament_plays_a_complete_showdown_battle(self):
        for game in ("IRBO", "IREO", "boundless-b2"):
            with self.subTest(game=game):
                self._nds_battle(game, 5, "Landorus", 645)

    def _nds_battle(self, game, generation, attacker, national_id):
        owner, owner_token = self.user()
        guest, guest_token = self.user()
        status, room = call("POST", "/api/lockemon/rooms/nds",
                            {"name": game, "game": game, "rom_sha1": "b" * 40}, owner_token)
        self.assertEqual(status, 200, room)
        self.created.append(("rooms", room["room"]))
        self.make("members", {"room": room["room"], "user": guest["id"], "emulator_mode": "integrated"})
        root = "/api/lockemon/tournaments"
        status, record = call("POST", root, {"room": room["room"], "name": f"Copa Gen {generation}", "format": "libre"}, owner_token)
        self.assertEqual(status, 200, record)
        for token in (owner_token, guest_token):
            self.assertEqual(call("POST", f"{root}/{record['id']}/entry", {"active": True}, token)[0], 200)
        self.assertEqual(call("POST", f"{root}/{record['id']}/draw", {}, owner_token)[0], 200)
        match = call("GET", "/api/collections/tournament_matches/records", token=owner_token)[1]["items"][0]
        path = f"{root}/matches/{match['id']}/battle"
        for token, team in ((owner_token, f"{attacker}\n- Earthquake"), (guest_token, "Squirtle\nLevel: 1\n- Tackle")):
            status, view = call("POST", path, {"team": team}, token)
            self.assertEqual(status, 200, view)
        for token in (owner_token, guest_token):
            status, view = call("POST", path, {"choice": "move 1", "turn": 0, "rematch": 0}, token)
            self.assertEqual(status, 200, view)
        self.assertEqual(view["winner"], owner["id"])
        self.assertIn(f"|gen|{generation}", view["history"])
        self.assertEqual({sprite["number"] for sprite in view["active"]}, {7, national_id})
        final = call("GET", f"/api/collections/tournaments/records/{record['id']}", token=guest_token)[1]
        self.assertEqual((final["status"], final["winner"]), ("finished", owner["id"]))

    def test_push_tokens_are_private_and_unique(self):
        owner, owner_token = self.user()
        _, other_token = self.user()
        path = "/api/collections/push_tokens/records"
        body = {"user": owner["id"], "token": "device-" + uuid.uuid4().hex}
        status, first = call("POST", path, body, owner_token)
        self.assertEqual(status, 200, first)
        self.assertEqual(call("POST", path, body, owner_token)[0], 400)
        self.assertIn(call("POST", path, {**body, "token": "another"}, other_token)[0], (400, 403))
        self.assertEqual(call("GET", path + "/" + first["id"], token=other_token)[0], 404)
        self.assertEqual(call("GET", path, token=other_token)[1]["items"], [])
        self.assertEqual(call("POST", path, {**body, "token": body["token"] + "-2"}, owner_token)[0], 200)

    def test_push_outbox_keeps_snapshot_when_bridge_is_unavailable(self):
        _, owner, room = self.room_via_api()
        self.join_room(room["room"])
        member = room["member"]
        self.upload(owner, member, self.summary())
        start = time.monotonic()
        self.upload(owner, member, self.summary(party=[self.mon(42)]))
        self.assertLess(time.monotonic() - start, 3)
        rows = self.events(room["room"], "capture")
        self.assertEqual(len(rows), 1)
        path = "/api/collections/push_outbox/records"
        status, outbox = call("GET", path, token=self.admin)
        self.assertEqual(status, 200)
        self.assertTrue(any(row["event"] == rows[0]["id"] for row in outbox["items"]))
        self.assertIn(call("GET", path, token=owner)[0], (403, 404))

    def test_push_outbox_only_enqueues_admin_gifts(self):
        _, token, room = self.room_via_api()
        member = room["member"]
        edit = {"room": room["room"], "member": member, "op": {"op": "give_item", "item": 13, "qty": 1}}
        expected = self.send_edit(token, room["room"], member, edit["op"])
        self.assertEqual(expected[0], 200, expected[1])
        routine = self.make("pending_edits", {**edit, "source": "shop", "status": "pending"})
        rows = call("GET", "/api/collections/push_outbox/records", token=self.admin)[1]["items"]
        edits = {row["edit"] for row in rows if row["edit"]}
        self.assertNotIn(routine["id"], edits)
        admin_ids = {row["id"] for row in call("GET", "/api/collections/pending_edits/records", token=self.admin)[1]["items"]
                     if row["member"] == member and row["source"] == "admin"}
        self.assertTrue(admin_ids & edits)

    @unittest.skipUnless(os.environ.get("LOCKEMON_PUSH_CAPTURE"), "requiere puente push simulado en Docker")
    def test_push_cron_targets_all_devices_except_actor_and_rewards_are_private(self):
        actor, owner, room = self.room_via_api()
        peer, peer_token, member = self.join_room(room["room"])
        stranger, stranger_token = self.user()
        path = "/api/collections/push_tokens/records"
        prefix = uuid.uuid4().hex
        for user, token, suffix in [(actor, owner, "actor"), (stranger, stranger_token, "stranger"),
                                    (peer, peer_token, "one"), (peer, peer_token, "two")]:
            status, row = call("POST", path, {"user": user["id"], "token": prefix + suffix}, token)
            self.assertEqual(status, 200, row)
        self.upload(owner, room["member"], self.summary(badges=1))
        self.upload(owner, room["member"], self.summary(party=[self.mon(42)], badges=1))
        result = self.send_edit(owner, room["room"], member, {"op": "give_item", "item": 13, "qty": 1})
        self.assertEqual(result[0], 200, result[1])
        old_purchase = self.make("pending_edits", {
            "room": room["room"], "member": member, "op": {"op": "give_item", "item": 13, "qty": 1},
            "source": "shop", "status": "pending",
        })
        self.make("push_outbox", {"edit": old_purchase["id"]})
        room_path = f"/api/lockemon/rooms/{room['room']}"
        self.assertEqual(call("POST", room_path + "/admins", {"member": member, "admin": True}, owner)[0], 200)
        self.assertEqual(call("POST", room_path + "/close", {}, peer_token)[0], 200)
        self.assertEqual(call("POST", "/api/crons/push-outbox", {}, self.admin)[0], 204)
        for _ in range(30):
            with urllib.request.urlopen(os.environ["LOCKEMON_PUSH_CAPTURE"], timeout=2) as response:
                notices = json.load(response)
            notices = [notice for notice in notices if notice["room"] == room["room"]]
            if all(any(phrase in n["body"] for n in notices) for phrase in ("capturó", "recompensa", "ha terminado")):
                break
            time.sleep(.1)
        for phrase in ("capturó", "recompensa"):
            matching = [n for n in notices if phrase in n["body"]]
            self.assertEqual(len(matching), 1, notices)
            self.assertCountEqual(matching[0]["tokens"], [prefix + "one", prefix + "two"])
            self.assertEqual(matching[0]["recipient"], peer["id"])
        endings = [n for n in notices if n["body"] == "El locke ha terminado"]
        self.assertEqual([n["tokens"] for n in endings], [[prefix + "actor"]])
        self.assertEqual([n["recipient"] for n in endings], [actor["id"]])

    @unittest.skipUnless(os.environ.get("LOCKEMON_PUSH_CAPTURE"), "requiere puente push simulado en Docker")
    def test_push_badges_use_room_badge_limit(self):
        actor, owner = self.user()
        guest, guest_token = self.user()
        status, token = call("POST", "/api/collections/push_tokens/records",
                             {"user": guest["id"], "token": "badge-" + uuid.uuid4().hex}, guest_token)
        self.assertEqual(status, 200, token)

        expected = {}
        for game, badge, max_badges in (("IPKS", 9, 16), ("emerald-es", 8, 8)):
            status, room = call("POST", "/api/lockemon/rooms/create",
                                {"name": game, "game": game, "rom_sha1": "b" * 40}, owner)
            self.assertEqual(status, 200, room)
            room_id = room["room"]
            self.created.append(("rooms", room_id))
            self.make("members", {"room": room_id, "user": guest["id"], "emulator_mode": "integrated"})
            self.make("events", {"room": room_id, "member": room["member"], "kind": "badge",
                                 "payload": {"badge": badge}})
            expected[room_id] = f"{actor['name']} ganó una medalla ({badge}/{max_badges})"

        self.assertEqual(call("POST", "/api/crons/push-outbox", {}, self.admin)[0], 204)
        for _ in range(30):
            with urllib.request.urlopen(os.environ["LOCKEMON_PUSH_CAPTURE"], timeout=2) as response:
                notices = json.load(response)
            received = {n["room"]: n["body"] for n in notices if n["room"] in expected
                        and "ganó una medalla" in n["body"] and n["recipient"] == guest["id"]}
            if received.keys() == expected.keys():
                break
            time.sleep(.1)
        self.assertEqual(received, expected)

    def test_gba_room_checks_save_layout_and_restores_backup(self):
        for game, profile in (
            ("BPEE", (0xF2C, 0x3D88, 0x1270, 0x867, 0x864)),
            ("AXPS", (0x890, 0x3AC0, 0x1220, 0x807, 0x804)),
            ("BPRS", (0xF24, 0x3D68, 0xEE0, 0x820, 0x82C)),
        ):
            with self.subTest(game=game):
                _, token = self.user()
                status, room = call("POST", "/api/lockemon/rooms/gen3",
                                    {"name": game, "rom_sha1": "b" * 40, "game": game}, token)
                self.assertEqual(status, 200, room)
                self.created.append(("rooms", room["room"]))
                _, record = call("GET", f"/api/collections/rooms/records/{room['room']}", token=token)
                self.assertEqual(record["game"], game)
                if game == "BPEE":
                    _, guest = self.user()
                    invite = {"invite_code": room["invite_code"]}
                    self.assertEqual(call("POST", "/api/lockemon/join", invite, guest)[0], 409)
                    self.assertEqual(call("POST", "/api/lockemon/join", {**invite, "gen3": True}, guest)[0], 200)
                summary = {"saveIndex": 3, **self.summary(badges=2, hall_of_fame=True)}
                if game != "BPEE":
                    self.assertEqual(send_snapshot(token, room["member"], summary)[0], 400)
                save = emerald_sav(summary, profile=profile)
                status, created = send_snapshot(token, room["member"], summary, save)
                self.assertEqual(status, 200, created)
                path = f"/api/lockemon/rooms/{room['room']}/backup"
                request = urllib.request.Request(BASE + path, headers={"Authorization": token})
                with urllib.request.urlopen(request) as backup:
                    self.assertEqual(backup.headers["X-Lockemon-Save-Index"], "3")
                    self.assertEqual(backup.read(), save)

    def test_nds_schema_retains_gba_catalog_and_sets_storage_limits(self):
        def field(collection, name):
            status, schema = call("GET", f"/api/collections/{collection}", token=self.admin)
            self.assertEqual(status, 200, schema)
            return next(field for field in schema["fields"] if field["name"] == name)

        codes = set(field("rooms", "game")["values"])
        gba = {title + suffix for title in ("AXP", "AXV", "BPE", "BPG", "BPR") for suffix in "DEFIJS"}
        nds = {title + suffix for title in ("ADA", "APA", "CPU", "IPK", "IPG", "IRB", "IRA", "IRE", "IRD")
               for suffix in "DEFIJKOPS"}
        self.assertEqual(codes, gba | nds | {"emerald-es", "boundless-b2"})
        self.assertEqual(field("snapshots", "sav")["maxSize"], 1048576)
        self.assertEqual(field("rooms", "graveyard_box")["max"], 24)
        self.assertEqual(field("members", "badges")["max"], 16)
        self.assertEqual(field("roulette_spins", "badge")["max"], 16)

    def test_nds_join_requires_capability_for_private_and_public_rooms(self):
        _, owner = self.user()
        _, guest = self.user()
        for game, mode in (("IRBO", "private"), ("IREO", "public"), ("boundless-b2", "public")):
            with self.subTest(game=game):
                status, room = call("POST", "/api/lockemon/rooms/nds",
                                    {"name": game, "game": game, "mode": mode, "rom_sha1": "b" * 40}, owner)
                self.assertEqual(status, 200, room)
                self.created.append(("rooms", room["room"]))
                self.assertEqual(self.get("rooms", room["room"])["game"], game)
                if mode == "private":
                    path, body = "/api/lockemon/join", {"invite_code": room["invite_code"]}
                else:
                    path, body = f"/api/lockemon/world/{room['room']}/join", {}
                rejected = call("POST", path, {**body, "gen3": True, "nds": "true"}, guest)
                self.assertEqual(rejected[0], 409, rejected)
                self.assertIn("Actualiza Lockemon", rejected[1]["message"])
                self.assertEqual(call("POST", path, {**body, "nds": True}, guest)[0], 200)

    def test_room_profiles_bound_snapshots_and_edits(self):
        _, owner = self.user()
        for game, badges, boxes, species, item in (
            ("BPEE", 8, 14, 411, 376),
            ("CPUE", 8, 18, 493, 536),
            ("IPKS", 16, 18, 493, 536),
            ("IRBE", 8, 24, 649, 638),
        ):
            with self.subTest(game=game):
                status, room = call("POST", "/api/lockemon/rooms/create",
                                    {"name": game, "game": game, "rom_sha1": "b" * 40}, owner)
                self.assertEqual(status, 200, room)
                self.created.append(("rooms", room["room"]))
                self.assertEqual(self.get("rooms", room["room"])["graveyard_box"], boxes)
                for op, key in (({"op": "give_egg", "species": species}, "species"),
                                ({"op": "give_item", "item": item, "qty": 1}, "item")):
                    self.assertEqual(self.send_edit(owner, room["room"], room["member"], op)[0], 200)
                    invalid = {**op, key: op[key] + 1}
                    self.assertEqual(self.send_edit(owner, room["room"], room["member"], invalid)[0], 400)

                summary = {"saveIndex": 1, "badges": badges, "boxes": [[] for _ in range(boxes)]}
                if boxes == 14:
                    save = emerald_sav(summary).ljust(262144, b"\0")
                    oversized = save + b"\0"
                else:
                    save = bytes(1048576)
                    oversized = save + b"\0"
                for invalid, message in (
                    ({"badges": badges + 1}, "badges"),
                    ({"boxes": summary["boxes"] + [[]]}, "Lista de Pokémon"),
                    ({"party": [{"pid": 1, "otId": 2, "species": species + 1}]}, "Pokémon no válido"),
                ):
                    status, result = send_snapshot(owner, room["member"], {**summary, **invalid}, save)
                    self.assertEqual(status, 400, result)
                    self.assertIn(message, result["message"])
                self.assertEqual(send_snapshot(owner, room["member"], summary, oversized)[0], 400)
                status, result = send_snapshot(owner, room["member"], summary, save)
                if boxes == 14:
                    self.assertEqual(status, 200, result)
                else:
                    self.assertEqual(status, 400, result)
                    self.assertIn("Adjunta el archivo SAV", result["message"])
                    status, result = send_snapshot(owner, room["member"], summary, bytes(524287))
                    self.assertEqual(status, 400, result)
                    self.assertIn("Adjunta el archivo SAV", result["message"])
                    self.assertFalse(self.get("members", room["member"])["badges"])

    def test_gen4_verified_snapshot_backup_and_johto_league(self):
        for game, badges in (("ADAE", 8), ("CPUE", 8), ("IPKS", 8), ("IPKS", 16)):
            with self.subTest(game=game):
                _, owner = self.user()
                status, room = call("POST", "/api/lockemon/rooms/nds",
                                    {"name": game, "game": game, "rom_sha1": "b" * 40}, owner)
                self.assertEqual(status, 200, room)
                self.created.append(("rooms", room["room"]))
                member = room["member"]
                self.assertEqual(send_snapshot(owner, member, {"saveIndex": 9}, gen4_sav(game, 9, 8))[0], 200)
                save = gen4_sav(game, 10, badges, True)
                damaged = bytearray(save)
                damaged[0x40000] ^= 1
                self.assertEqual(send_snapshot(owner, member, {"saveIndex": 10}, bytes(damaged))[0], 400)
                self.assertEqual(send_snapshot(owner, member, {"saveIndex": 10, "trainerId": 999}, save)[0], 400)
                status, snapshot = send_snapshot(owner, member, {"saveIndex": 10}, save)
                self.assertEqual(status, 200, snapshot)
                self.assertEqual(snapshot["summary"], {"saveIndex": 10, "trainerId": 123, "secretId": 456,
                                                       "playSeconds": 7384, "badges": badges, "hallOfFame": True})
                self.assertTrue(snapshot["progress_verified"])
                self.assertTrue(self.get("members", member)["hall_of_fame"])
                request = urllib.request.Request(BASE + f"/api/lockemon/rooms/{room['room']}/backup",
                                                 headers={"Authorization": owner})
                with urllib.request.urlopen(request) as backup:
                    self.assertEqual(backup.headers["X-Lockemon-Save-Index"], "10")
                    self.assertEqual(backup.read(), save)

    def test_gen5_verified_upload_and_backup_including_boundless(self):
        for game in ("IRBO", "IREO", "boundless-b2"):
            with self.subTest(game=game):
                _, owner = self.user()
                status, room = call("POST", "/api/lockemon/rooms/nds",
                                    {"name": game, "game": game, "rom_sha1": "b" * 40}, owner)
                self.assertEqual(status, 200, room)
                self.created.append(("rooms", room["room"]))
                member = room["member"]
                self.assertEqual(send_snapshot(owner, member, {"saveIndex": 9}, gen5_sav(game, 9))[0], 200)
                save = gen5_sav(game, 10, fame=True)
                damaged = bytearray(save)
                damaged[0x19414] ^= 1
                self.assertEqual(send_snapshot(owner, member, {"saveIndex": 10}, bytes(damaged))[0], 400)
                status, snapshot = send_snapshot(owner, member, {"saveIndex": 10}, save)
                self.assertEqual(status, 200, snapshot)
                self.assertEqual(snapshot["summary"], {"saveIndex": 10, "trainerId": 123, "secretId": 456,
                                                       "playSeconds": 7384, "badges": 8, "hallOfFame": True})
                self.assertTrue(snapshot["progress_verified"])
                self.assertTrue(self.get("members", member)["hall_of_fame"])
                request = urllib.request.Request(BASE + f"/api/lockemon/rooms/{room['room']}/backup",
                                                 headers={"Authorization": owner})
                with urllib.request.urlopen(request) as backup:
                    self.assertEqual(backup.headers["X-Lockemon-Save-Index"], "10")
                    self.assertEqual(backup.read(), save)

    def test_backup_is_latest_readable_and_private(self):
        _, owner, room = self.room_via_api()
        _, peer, _ = self.join_room(room["room"])
        _, outsider = self.user()
        path = f"/api/lockemon/rooms/{room['room']}/backup"
        self.upload(owner, room["member"], self.summary())
        latest = self.upload(owner, room["member"], self.summary())
        broken = self.upload(owner, room["member"], self.summary())
        status, _ = call("PATCH", f"/api/collections/snapshots/records/{broken['id']}", {"sav": ""}, self.admin)
        self.assertEqual(status, 200)
        request = urllib.request.Request(BASE + path, headers={"Authorization": owner})
        with urllib.request.urlopen(request) as response:
            self.assertEqual(response.headers["X-Lockemon-Save-Index"], "2")
            self.assertEqual(response.headers["X-Lockemon-Save-Created"], latest["created"])
            self.assertEqual(response.headers["Cache-Control"], "no-store")
            self.assertEqual(response.read(), emerald_sav({"saveIndex": 2}))
        self.assertEqual(call("GET", path, token=peer)[0], 404)
        self.assertEqual(call("GET", path, token=outsider)[0], 403)

    def test_manage_members_preserves_admin_and_checks_permissions(self):
        u, owner, room = self.room_via_api()
        peer_user, peer, member = self.join_room(room["room"])
        _, outsider = self.user()
        path = f"/api/lockemon/rooms/{room['room']}"
        reset = f"{path}/members/{member}/reset-baseline"
        self.assertEqual(call("POST", reset, {}, peer)[0], 403)
        self.assertEqual(call("POST", reset, {}, outsider)[0], 403)
        self.assertEqual(call("POST", reset, {}, owner)[0], 200)
        self.assertEqual(call("POST", reset, {}, owner)[0], 200)
        _, other_member = self.room_with_member(peer_user)
        foreign = other_member["id"]
        self.assertEqual(call("POST", f"{path}/members/{foreign}/reset-baseline", {}, owner)[0], 404)
        self.assertEqual(call("POST", path + "/admins", {"member": foreign, "admin": True}, owner)[0], 404)
        self.assertEqual(call("POST", path + "/admins", {"member": room["member"], "admin": False}, owner)[0], 409)
        self.assertTrue(self.get("members", member)["reset_baseline"])
        self.assertEqual(call("POST", path + "/leave", {}, owner)[0], 409)
        self.assertEqual(call("POST", path + "/kick", {"member": room["member"]}, owner)[0], 409)
        promote = {"member": member, "admin": True}
        self.assertEqual(call("POST", path + "/admins", promote, peer)[0], 403)
        for _ in range(2):
            self.assertEqual(call("POST", path + "/admins", promote, owner)[0], 200)
        self.assertCountEqual(self.get("rooms", room["room"])["admins"], [u["id"], peer_user["id"]])
        self.assertEqual(call("POST", path + "/admins", {"member": member, "admin": False}, owner)[0], 200)
        self.assertEqual(self.get("rooms", room["room"])["admins"], [u["id"]])
        self.assertEqual(call("POST", path + "/admins", promote, owner)[0], 200)
        for _ in range(2):
            self.assertEqual(call("POST", path + "/leave", {}, owner)[0], 200)
        remaining = self.get("rooms", room["room"])
        self.assertEqual(remaining["owner"], peer_user["id"])
        self.assertEqual(remaining["admins"], [peer_user["id"]])

    def test_kick_revokes_membership_and_removes_admin(self):
        _, owner, room = self.room_via_api()
        _, peer, member = self.join_room(room["room"])
        path = f"/api/lockemon/rooms/{room['room']}"
        self.assertEqual(call("POST", path + "/admins", {"member": member, "admin": True}, owner)[0], 200)
        for _ in range(2):
            self.assertEqual(call("POST", path + "/kick", {"member": member}, owner)[0], 200)
        self.assertEqual(call("GET", path + "/backup", token=peer)[0], 403)
        self.assertEqual(len(self.get("rooms", room["room"])["admins"]), 1)

    def test_leaving_solo_closes_room_and_keeps_career_history(self):
        user, owner = self.user()
        status, room = call("POST", "/api/lockemon/rooms",
                            {"name": "Solo", "rom_sha1": "a" * 40, "mode": "solo"}, owner)
        self.assertEqual(status, 200, room)
        self.created.append(("rooms", room["room"]))
        path = f"/api/lockemon/rooms/{room['room']}"
        self.upload(owner, room["member"], self.summary(badges=1))
        for _ in range(2):
            self.assertEqual(call("POST", path + "/leave", {}, owner)[0], 200)
        self.assertEqual(self.get("rooms", room["room"])["status"], "finished")
        self.assertEqual(call("GET", path + "/backup", token=owner)[0], 403)
        status, history = call("GET", f"/api/collections/locke_history/records?filter=user='{user['id']}'", token=owner)
        self.assertEqual(status, 200, history)
        self.assertEqual([(h["member"], h["badges"]) for h in history["items"]], [("", 1)])

    def test_client_cannot_create_events(self):
        u, tok = self.user()
        room, member = self.room_with_member(u)
        s, _ = call("POST", "/api/collections/events/records",
                    {"room": room["id"], "member": member["id"], "kind": "badge", "payload": {}}, tok)
        self.assertIn(s, (400, 403))

    # ---- Task 9: unirse y eventos desde snapshots ----
    def mon(self, pid, hp=10, egg=False, ot=None, species=277, tid=1, sid=2):
        return {"pid": pid, "otId": tid + sid * 65536 if ot is None else ot, "species": species,
                "nickname": f"M{pid}", "isEgg": egg, "currentHp": hp}

    def summary(self, party=(), box=(), badges=0, undecodable=0, grave=(), daycare=(), tid=1, hall_of_fame=False, play_seconds=0):
        boxes = [[None] * 30 for _ in range(14)]
        for i, p in enumerate(box):
            boxes[0][i] = p
        for i, p in enumerate(grave):
            boxes[13][i] = p
        return {"badges": badges, "trainerId": tid, "secretId": 2, "party": list(party),
                "boxes": boxes, "undecodable": undecodable, "daycare": list(daycare),
                "hallOfFame": hall_of_fame, "playSeconds": play_seconds}

    def room_via_api(self):
        u, tok = self.user()
        s, r = call("POST", "/api/lockemon/rooms", {"name": "Sala", "rom_sha1": "a" * 40}, tok)
        self.assertEqual(s, 200, r)
        self.created += [("rooms", r["room"])]
        return u, tok, r

    def upload(self, tok, member, summary):
        self.save_index = getattr(self, "save_index", 0) + 1
        summary = {"saveIndex": self.save_index, **summary}
        s, r = send_snapshot(tok, member, summary)
        self.assertEqual(s, 200, r)
        self.created.append(("snapshots", r["id"]))
        return r

    def events(self, room, kind=None):
        f = f"room='{room}'" + (f"&&kind='{kind}'" if kind else "")
        _, r = call("GET", f"/api/collections/events/records?perPage=200&sort=created&filter=" + urllib.parse.quote(f"({f})"), token=self.admin)
        return r["items"]

    def room_with_rules(self, rules=None):
        u, tok = self.user()
        body = {"name": "Sala", "rom_sha1": "a" * 40}
        if rules is not None:
            body["rules"] = rules
        s, r = call("POST", "/api/lockemon/rooms", body, tok)
        self.assertEqual(s, 200, r)
        self.created += [("rooms", r["room"])]
        return u, tok, r

    def get(self, col, rid):
        s, r = call("GET", f"/api/collections/{col}/records/{rid}", token=self.admin)
        self.assertEqual(s, 200, r)
        return r

    def test_economy_grants_and_charges_once_per_action(self):
        _, tok, r = self.room_via_api()
        _, other = self.user()
        path = f"/api/lockemon/rooms/{r['room']}/economy"

        self.assertEqual(call("GET", path, token=other)[0], 404)
        self.assertEqual(call("POST", path, {"action": "mission", "item": "first-badge"}, tok)[0], 400)
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)]))
        self.upload(tok, r["member"], self.summary(badges=4, party=[self.mon(1), self.mon(2, species=300)]))
        _, status = call("GET", path, token=tok)
        self.assertTrue(status["dailyReady"], status)
        self.assertEqual([m["ready"] for m in status["missions"]], [True, True, False])
        before = self.get("members", r["member"])["pokedollars"]
        charges = 0
        for action, item in (("mission", "first-badge"), ("daily", ""), ("scratch", ""), ("gacha", ""), ("shop", "potion")):
            body = {"action": action, "item": item, "nonce": str(uuid.uuid4())}
            code, result = call("POST", path, body, tok)
            self.assertEqual(code, 200, result)
            retry = call("POST", path, body, tok)
            self.assertEqual(retry, (200, result))
            charges += result["coins"] - result["price"]
        self.assertEqual(self.get("members", r["member"])["pokedollars"], before + charges)
        _, pending = call("GET", "/api/collections/pending_edits/records", token=tok)
        self.assertCountEqual([e["source"] for e in pending["items"]], ["shop", "gacha"])

    def test_nds_shop_uses_gen4_item_ids(self):
        _, owner = self.user()
        status, room = call("POST", "/api/lockemon/rooms/nds",
                            {"name": "Platino", "game": "CPUS", "rom_sha1": "b" * 40}, owner)
        self.assertEqual(status, 200, room)
        self.created.append(("rooms", room["room"]))
        self.assertEqual(self.get("rooms", room["room"])["graveyard_box"], 18)
        self.assertEqual(call("PATCH", f"/api/collections/members/records/{room['member']}",
                              {"pokedollars": 9000}, self.admin)[0], 200)
        path = f"/api/lockemon/rooms/{room['room']}/economy"
        for item, expected in (("potion", 17), ("rare-candy", 50)):
            status, result = call("POST", path, {"action": "shop", "item": item, "nonce": str(uuid.uuid4())}, owner)
            self.assertEqual(status, 200, result)
            self.assertEqual(result["op"], {"op": "give_item", "item": expected, "qty": 1})
        status, result = call("GET", path, token=owner)
        self.assertEqual(status, 200, result)
        offer = result["shopRotation"]["offers"][0]
        self.assertIn(offer["item"], (2, 23, 24, 29, 38, 40, 51))
        status, result = call("POST", path, {"action": "shop_offer", "item": offer["id"],
                                            "nonce": str(uuid.uuid4())}, owner)
        self.assertEqual(status, 200, result)
        self.assertEqual(result["op"]["item"], offer["item"])

    def test_daily_shop_offers_are_shared_but_purchases_are_personal(self):
        _, owner, room = self.room_via_api()
        _, guest = self.user()
        _, joined = call("POST", "/api/lockemon/join", {"invite_code": room["invite_code"]}, guest)
        path = f"/api/lockemon/rooms/{room['room']}/economy"

        _, status = call("GET", path, token=owner)
        _, guest_status = call("GET", path, token=guest)
        rotation = status["shopRotation"]
        self.assertEqual(len(rotation["offers"]), 2)
        self.assertEqual(rotation["offers"], guest_status["shopRotation"]["offers"])
        self.assertGreater(rotation["endsInMs"], 0)
        self.assertLessEqual(rotation["endsInMs"], 86400000)

        offer = rotation["offers"][0]
        self.assertLess(offer["price"], offer["regularPrice"])
        body = {"action": "shop_offer", "item": offer["id"], "nonce": str(uuid.uuid4()), "price": 0}
        self.assertEqual(call("POST", path, body, owner)[0], 400)
        member_path = f"/api/collections/members/records/{room['member']}"
        self.assertEqual(call("PATCH", member_path, {"pokedollars": 5000}, self.admin)[0], 200)

        expired = {**body, "item": f"2000-01-01-{offer['item']}"}
        self.assertEqual(call("POST", path, expired, owner)[0], 409)
        self.assertEqual(call("POST", path, {**body, "action": "shop", "item": str(offer["item"])}, owner)[0], 400)
        code, result = call("POST", path, body, owner)
        self.assertEqual(code, 200, result)
        self.assertEqual(result["op"], {"op": "give_item", "item": offer["item"], "qty": 1})
        self.assertEqual(result["price"], offer["price"])
        self.assertEqual(call("POST", path, body, owner), (200, result))
        self.assertEqual(call("POST", path, {**body, "nonce": str(uuid.uuid4())}, owner)[0], 409)
        self.assertEqual(self.get("members", room["member"])["pokedollars"], 5000 - offer["price"])
        self.assertEqual(self.get("members", joined["member"])["pokedollars"], 0)
        self.assertTrue(call("GET", path, token=owner)[1]["shopRotation"]["offers"][0]["purchased"])
        self.assertFalse(call("GET", path, token=guest)[1]["shopRotation"]["offers"][0]["purchased"])

        rule_path = f"/api/lockemon/rooms/{room['room']}/rules"
        self.assertEqual(call("POST", rule_path, {"overrides": {"shop": {"open": False}}}, owner)[0], 200)
        self.assertIsNone(call("GET", path, token=owner)[1]["shopRotation"])
        second = {**body, "item": rotation["offers"][1]["id"], "nonce": str(uuid.uuid4())}
        self.assertEqual(call("POST", path, second, owner)[0], 409)

    def test_advanced_rules_validate_and_preserve_randomized_room(self):
        randomizer = {"version": 1, "seed": 245, "wild": True, "starters": False}
        _, tok, r = self.room_with_rules({"randomizer": randomizer})
        path = f"/api/lockemon/rooms/{r['room']}/rules"
        code, result = call("POST", path, {"preset": "altomando", "overrides": {
            "captureRules": {"notes": " Sin legendarios en el equipo. ", "duplicates": False},
            "sideRewards": {"gachaPrice": 500}, "coins": {"badge": 10},
        }}, tok)
        self.assertEqual(code, 200, result)
        rules = result["rules"]
        self.assertEqual(rules["randomizer"], randomizer)
        self.assertEqual(rules["captureRules"]["notes"], "Sin legendarios en el equipo.")
        self.assertFalse(rules["captureRules"]["duplicates"])
        self.assertEqual(rules["coins"]["badge"], 10)
        self.assertEqual(rules["coins"]["capture"], 15)
        self.assertEqual(call("POST", path, {"randomizer": {**randomizer, "seed": 2}}, tok)[0], 400)
        self.assertEqual(call("POST", path, {"overrides": {"sideRewards": {"gachaPrice": -1}}}, tok)[0], 400)

    def test_zx_sources_require_matching_games_and_capable_guests(self):
        _, owner = self.user()
        _, guest = self.user()
        for game, source, mode in [
            ("BPRS", "ab8f6bfe0ccdaf41188cd015c8c74c314d02296a", "private"),
            ("CPUS", "12faf0dbcf0fb558438e464afbfe7c5b5e79e8c6", "public"),
            ("IRBS", "68b55b82f5a033f9e9666c232f429e31ed658e54", "private"),
        ]:
            recipe = {"version": 3, "seed": 245, "seedMode": "shared", "settings": "a" * 96, "sourceSha1": source}
            body = {"game": game, "mode": mode, "name": "Sala", "rom_sha1": "a" * 40, "rules": {"randomizer": recipe}}
            for changes in ({"game": "boundless-b2"}, {"rom_sha1": source}):
                self.assertEqual(call("POST", "/api/lockemon/rooms", {**body, **changes}, owner)[0], 400)
            status, created = call("POST", "/api/lockemon/rooms", body, owner)
            self.assertEqual(status, 200, created)
            rid = created["room"]
            self.created.append(("rooms", rid))
            path = f"/api/lockemon/world/{rid}/join" if mode == "public" else "/api/lockemon/join"
            args = {"gen3": True, "nds": True, "invite_code": created.get("invite_code")}
            self.assertEqual(call("POST", path, args, guest)[0], 409)
            self.assertEqual(call("POST", path, {**args, "zxSources": True}, guest)[0], 200)
            status, changed = call("POST", f"/api/lockemon/rooms/{rid}/rules", {"preset": "altomando"}, owner)
            self.assertEqual(status, 200, changed)
            self.assertEqual(changed["rules"]["randomizer"], recipe)

    def test_zx_room_preserves_profile_and_individual_seed_mode(self):
        randomizer = {"version": 2, "seed": 245, "seedMode": "personal", "settings": "a" * 96}
        _, tok, r = self.room_with_rules({"randomizer": randomizer})
        rules_path = f"/api/lockemon/rooms/{r['room']}/rules"
        code, result = call("POST", rules_path, {"preset": "altomando"}, tok)
        self.assertEqual(code, 200, result)
        self.assertEqual(result["rules"]["randomizer"], randomizer)
        _, guest = self.user()
        code, _ = call("POST", "/api/lockemon/join", {"invite_code": r["invite_code"]}, guest)
        self.assertEqual(code, 200)
        code, room = call("GET", f"/api/collections/rooms/records/{r['room']}", token=guest)
        self.assertEqual(code, 200, room)
        self.assertEqual(room["rules"]["randomizer"], randomizer)
        for changes in ({"seedMode": "free"}, {"settings": "invalid"}, {"version": 1}):
            code, _ = call("POST", "/api/lockemon/rooms", {
                "name": "Sala", "rom_sha1": "a" * 40, "rules": {"randomizer": {**randomizer, **changes}},
            }, tok)
            self.assertEqual(code, 400, changes)

    def test_room_default_rules(self):
        _, _, r = self.room_with_rules()
        room = self.get("rooms", r["room"])
        self.assertEqual(room["rules"]["preset"], "clasico")
        self.assertEqual(room["rules"]["ending"], "hall_of_fame")
        self.assertEqual(room["rules"]["version"], 1)
        self.assertIn(room["status"], ("", "playing"))

    def test_room_preset_altomando_gives_player_lives(self):
        _, _, r = self.room_with_rules({"preset": "altomando"})
        rules = self.get("rooms", r["room"])["rules"]
        self.assertEqual(rules["lives"], {"mode": "player", "count": 5})
        self.assertFalse(rules["captureRules"]["battleItems"])
        self.assertTrue(rules["captureRules"]["setMode"])
        self.assertEqual(self.get("members", r["member"])["lives"], 5)

    def test_room_preset_shop_items_differ_by_preset(self):
        _, _, rc = self.room_with_rules({"preset": "clasico"})
        _, _, rt = self.room_with_rules({"preset": "tranquila"})
        clasico_items = [it["item"] for it in self.get("rooms", rc["room"])["rules"]["shop"]["items"]]
        tranquila_items = [it["item"] for it in self.get("rooms", rt["room"])["rules"]["shop"]["items"]]
        self.assertNotIn("revive", clasico_items)
        self.assertIn("revive", tranquila_items)

    def test_room_group_lives(self):
        _, _, r = self.room_with_rules({"preset": "clasico", "overrides": {"lives": {"mode": "group", "count": 5}}})
        self.assertEqual(self.get("rooms", r["room"])["group_lives"], 5)
        self.assertIn(self.get("members", r["member"])["lives"], (0, None))

    def test_member_cannot_edit_own_lives_or_result(self):
        _, tok, r = self.room_with_rules({"preset": "altomando"})
        for body in ({"lives": 99}, {"eliminated": False}, {"hall_of_fame": True}, {"usage": {"1": 5}}):
            s, _ = call("PATCH", f"/api/collections/members/records/{r['member']}", body, tok)
            self.assertNotEqual(s, 200, body)
        self.assertEqual(self.get("members", r["member"])["lives"], 5)

    def join_room(self, room_id):
        # Como superusuario: /api/lockemon/join tiene límite de 5 cada 10 s (3_rate_limits.js).
        u, tok = self.user()
        m = self.make("members", {"room": room_id, "user": u["id"], "emulator_mode": "integrated"})
        return u, tok, m["id"]

    def test_bad_overrides_rejected(self):
        u, tok = self.user()
        s, r = call("POST", "/api/lockemon/rooms", {"name": "Mala", "rom_sha1": "a" * 40,
                    "rules": {"overrides": {"lives": {"mode": "player", "count": 0}}}}, tok)
        self.assertEqual(s, 400, r)
        self.assertIn("rules.lives.count", r["message"].lower())
        _, rooms = call("GET", "/api/collections/rooms/records?filter=" + urllib.parse.quote(f"owner='{u['id']}'"), token=self.admin)
        self.assertEqual(rooms["items"], [])

    def test_unknown_override_key_rejected(self):
        _, tok = self.user()
        s, r = call("POST", "/api/lockemon/rooms", {"name": "Mala", "rom_sha1": "a" * 40,
                    "rules": {"overrides": {"foo": 1}}}, tok)
        self.assertEqual(s, 400, r)
        self.assertIn("rules.foo", r["message"].lower())

    def test_non_admin_cannot_change_rules_or_close(self):
        _, _, r = self.room_with_rules()
        _, tok2, _ = self.join_room(r["room"])
        room = r["room"]
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{room}/rules", {"preset": "altomando"}, tok2)[0], 403)
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{room}/close", {}, tok2)[0], 403)

    def test_admin_changes_rules_before_start_and_lives_follow(self):
        _, tok, r = self.room_with_rules()
        s, out = call("POST", f"/api/lockemon/rooms/{r['room']}/rules", {"preset": "altomando"}, tok)
        self.assertEqual(s, 200, out)
        self.assertEqual(self.get("rooms", r["room"])["rules"]["preset"], "altomando")
        self.assertEqual(self.get("members", r["member"])["lives"], 5)

    def test_rules_can_change_after_start(self):
        _, tok, r = self.room_with_rules()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.assertEqual(len(self.events(r["room"], "capture")), 1)
        s, out = call("POST", f"/api/lockemon/rooms/{r['room']}/rules", {"preset": "altomando"}, tok)
        self.assertEqual(s, 200, out)
        self.assertEqual(out["rules"]["preset"], "altomando")
        self.assertEqual(self.get("members", r["member"])["lives"], 5)
        self.assertEqual(len(self.events(r["room"], "capture")), 1)

    def test_editing_unrelated_rules_preserves_lives(self):
        _, tok, r = self.room_with_rules({"preset": "altomando"})
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1, hp=0)]))
        s, _ = call("POST", f"/api/lockemon/rooms/{r['room']}/rules",
                    {"preset": "altomando", "overrides": {"afterBadge": "none"}}, tok)
        self.assertEqual(s, 200)
        self.assertEqual(self.get("members", r["member"])["lives"], 4)

    def test_medal_spin_is_private_and_replay_returns_same_prize(self):
        _, tok, r = self.room_with_rules({"overrides": {"roulette": [
            {"prize": "rare-candy", "weight": 1}, {"prize": "nothing", "weight": 0},
        ]}})
        _, other, _ = self.join_room(r["room"])
        self.upload(tok, r["member"], self.summary(badges=0))
        self.upload(tok, r["member"], self.summary(badges=1))
        path = "/api/collections/roulette_spins/records"
        _, listing = call("GET", path, token=tok)
        self.assertEqual(len(listing["items"]), 1)
        spin = listing["items"][0]
        _, listing = call("GET", path, token=other)
        self.assertEqual(listing["items"], [])
        path = f"/api/lockemon/roulette/{spin['id']}/spin"
        self.assertEqual(call("POST", path, {}, other)[0], 404)
        status, result = call("POST", path, {}, tok)
        self.assertEqual(status, 200, result)
        self.assertEqual(result["op"], {"op": "give_item", "item": 68, "qty": 1})
        self.assertEqual(call("POST", path, {}, tok), (200, result))
        self.assertEqual(len(self.events(r["room"], "roulette")), 1)
        _, listing = call("GET", "/api/collections/pending_edits/records", token=tok)
        self.assertEqual(len(listing["items"]), 1)
        self.assertEqual(listing["items"][0]["source"], "roulette")

    def test_trainer_card_has_history_and_respects_shared_rooms(self):
        user, tok, r = self.room_with_rules()
        _, friend, _ = self.join_room(r["room"])
        _, stranger = self.user()
        user_path = f"/api/collections/users/records/{user['id']}"
        self.assertEqual(call("PATCH", user_path, {"trainer_banner": "night", "trainer_avatar": "hiker"}, tok)[0], 200)
        self.upload(tok, r["member"], self.summary(badges=0))
        self.upload(tok, r["member"], self.summary(badges=2))
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)[0], 200)
        path = f"/api/lockemon/trainers/{user['id']}"
        self.assertEqual(call("GET", path, token=stranger)[0], 404)
        code, card = call("GET", path, token=friend)
        self.assertEqual(code, 200, card)
        self.assertEqual((card["banner"], card["avatar"], card["badges"]), ("night", "hiker", 2))
        self.assertEqual(card["points"], 1050)
        self.assertEqual(len(card["history"]), 1)

        status, private = call("POST", "/api/lockemon/rooms", {"name": "Privada", "rom_sha1": "a" * 40}, tok)
        self.assertEqual(status, 200, private)
        self.created.append(("rooms", private["room"]))
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{private['room']}/close", {}, tok)[0], 200)
        _, owner_card = call("GET", path, token=tok)
        _, peer_card = call("GET", path, token=friend)
        self.assertEqual(len(owner_card["history"]), 2)
        self.assertEqual(peer_card, card)
        status, listing = call("GET", "/api/collections/locke_history/records", token=friend)
        self.assertEqual(status, 200, listing)
        self.assertTrue(listing["items"])
        self.assertTrue(all(row["room"] == r["room"] for row in listing["items"]))

    def test_admin_close_ranks_and_writes_history(self):
        a, tok, r = self.room_with_rules()
        b, tok2, mb = self.join_room(r["room"])
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)], badges=2))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)], badges=3))  # Pokemon 2 muere
        self.upload(tok2, mb, self.summary(party=[self.mon(5)], badges=2, tid=7))
        self.upload(tok2, mb, self.summary(party=[self.mon(5)], badges=3, tid=7))
        s, out = call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)
        self.assertEqual(s, 200, out)
        room = self.get("rooms", r["room"])
        self.assertEqual(room["status"], "finished")
        self.assertEqual(room["result"]["reason"], "admin")
        self.assertFalse(room["result"].get("winner"))
        self.assertEqual([x["member"] for x in room["result"]["ranking"]], [mb, r["member"]])
        _, hist = call("GET", "/api/collections/locke_history/records?sort=place&filter=" + urllib.parse.quote(f"room='{r['room']}'"), token=self.admin)
        self.assertEqual([(h["user"], h["place"], h["deaths"]) for h in hist["items"]], [(b["id"], 1, 0), (a["id"], 2, 1)])
        self.assertEqual(len(self.events(r["room"], "locke_end")), 1)

    def test_close_twice_conflicts(self):
        _, tok, r = self.room_with_rules()
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)[0], 200)
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)[0], 409)

    def test_history_visible_to_roommates_only(self):
        _, tok, r = self.room_with_rules()
        _, tok2, _ = self.join_room(r["room"])
        _, stranger = self.user()
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)[0], 200)
        q = "/api/collections/locke_history/records?filter=" + urllib.parse.quote(f"room='{r['room']}'")
        self.assertEqual(len(call("GET", q, token=tok2)[1]["items"]), 2)
        self.assertEqual(call("GET", q, token=stranger)[1]["items"], [])

    def mons(self, *pids, tid=1):
        return [self.mon(p, tid=tid) for p in pids]

    def test_player_lives_and_elimination(self):
        _, tok, r = self.room_with_rules({"preset": "altomando"})
        m = r["member"]
        self.upload(tok, m, self.summary(party=self.mons(1, 2, 3, 4, 5, 6)))
        for alive, lives in (((1, 3, 4, 5, 6), 4), ((1, 4, 5, 6), 3), ((1, 5, 6), 2), ((1, 6), 1), ((1,), 0)):
            self.upload(tok, m, self.summary(party=self.mons(*alive)))
            self.assertEqual(self.get("members", m)["lives"], lives)
        self.assertEqual(len(self.events(r["room"], "life_lost")), 5)
        self.assertEqual(len(self.events(r["room"], "eliminated")), 1)
        self.assertTrue(self.get("members", m)["eliminated"])
        room = self.get("rooms", r["room"])
        self.assertEqual((room["status"], room["result"]["reason"]), ("finished", "all_eliminated"))

    def test_group_lives_shared(self):
        _, tok, r = self.room_with_rules({"overrides": {"lives": {"mode": "group", "count": 2}}})
        _, tok2, mb = self.join_room(r["room"])
        self.upload(tok, r["member"], self.summary(party=self.mons(1, 2)))
        self.upload(tok2, mb, self.summary(party=self.mons(5, 6, tid=7), tid=7))
        self.upload(tok, r["member"], self.summary(party=self.mons(1)))
        self.assertEqual(self.get("rooms", r["room"])["group_lives"], 1)
        self.upload(tok2, mb, self.summary(party=self.mons(5, tid=7), tid=7))
        room = self.get("rooms", r["room"])
        self.assertEqual((room["group_lives"], room["status"]), (0, "finished"))
        self.assertTrue(self.get("members", r["member"])["eliminated"])
        self.assertTrue(self.get("members", mb)["eliminated"])

    def test_hall_of_fame_wins(self):
        u, tok, r = self.room_with_rules()
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=8))
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=8, hall_of_fame=True))
        room = self.get("rooms", r["room"])
        self.assertEqual((room["result"]["reason"], room["result"]["winner"]), ("hall_of_fame", r["member"]))
        self.assertEqual(len(self.events(r["room"], "hall_of_fame")), 1)
        _, hist = call("GET", "/api/collections/locke_history/records?filter=" + urllib.parse.quote(f"room='{r['room']}'"), token=self.admin)
        self.assertEqual([(h["place"], h["winner"]) for h in hist["items"]], [(1, True)])

    def test_hall_of_fame_on_baseline_ignored(self):
        _, tok, r = self.room_with_rules()
        self.upload(tok, r["member"], self.summary(party=self.mons(1), hall_of_fame=True))
        self.assertEqual(self.get("rooms", r["room"])["status"], "playing")
        self.upload(tok, r["member"], self.summary(party=self.mons(9, tid=3), tid=3, hall_of_fame=True))  # otra partida
        self.assertEqual(self.get("rooms", r["room"])["status"], "playing")

    def test_second_hall_of_fame_does_not_change_result(self):
        _, tok, r = self.room_with_rules()
        _, tok2, mb = self.join_room(r["room"])
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=8))
        self.upload(tok2, mb, self.summary(party=self.mons(5, tid=7), tid=7, badges=8))
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=8, hall_of_fame=True))
        self.upload(tok2, mb, self.summary(party=self.mons(5, tid=7), tid=7, badges=8, hall_of_fame=True))
        self.assertEqual(self.get("rooms", r["room"])["result"]["winner"], r["member"])
        self.assertEqual(len(self.events(r["room"], "locke_end")), 1)
        self.assertFalse(self.get("members", mb)["hall_of_fame"])

    def test_snapshots_after_finish_keep_result(self):
        _, tok, r = self.room_with_rules({"preset": "altomando"})
        self.upload(tok, r["member"], self.summary(party=self.mons(1, 2)))
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{r['room']}/close", {}, tok)[0], 200)
        before = self.get("rooms", r["room"])["result"]
        self.upload(tok, r["member"], self.summary(party=self.mons(1)))
        self.assertEqual(len(self.events(r["room"], "death")), 1)
        self.assertEqual(self.events(r["room"], "life_lost"), [])
        self.assertEqual(self.get("rooms", r["room"])["result"], before)
        self.assertEqual(self.get("members", r["member"])["lives"], 5)

    def test_usage_counts_party_species(self):
        _, tok, r = self.room_with_rules()
        torchic = [self.mon(1, species=255)]
        self.upload(tok, r["member"], self.summary(party=torchic))
        self.upload(tok, r["member"], self.summary(party=torchic))
        self.assertEqual(self.get("members", r["member"])["usage"], {"255": 2})

    def test_hall_of_fame_needs_eight_badges_before(self):
        _, tok, r = self.room_with_rules()
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=7))
        self.upload(tok, r["member"], self.summary(party=self.mons(1), badges=8, hall_of_fame=True))
        self.assertEqual(self.get("rooms", r["room"])["status"], "playing")

    def test_party_over_six_rejected(self):
        _, tok, r = self.room_with_rules()
        s, out = call("POST", "/api/collections/snapshots/records",
                      {"member": r["member"], "summary": {"saveIndex": 1, **self.summary(party=self.mons(*range(1, 8)))}}, tok)
        self.assertEqual(s, 400, out)

    def send_edit(self, tok, room, member, op):
        return call("POST", f"/api/lockemon/rooms/{room}/edits", {"member": member, "op": op}, tok)

    def edits_seen(self, tok, member):
        q = "/api/collections/pending_edits/records?filter=" + urllib.parse.quote(f"member='{member}'")
        return call("GET", q, token=tok)[1].get("items", [])

    def test_admin_sends_edit_and_player_acks(self):
        _, admin, r = self.room_with_rules()
        _, player, mb = self.join_room(r["room"])
        s, out = self.send_edit(admin, r["room"], mb, {"op": "give_item", "item": 68, "qty": 2})
        self.assertEqual(s, 200, out)
        [edit] = self.edits_seen(player, mb)
        self.assertEqual((edit["status"], edit["op"], edit["source"]), ("pending", {"op": "give_item", "item": 68, "qty": 2}, "admin"))
        s, out = call("POST", f"/api/lockemon/edits/{edit['id']}/ack", {"status": "applied"}, player)
        self.assertEqual(s, 200, out)
        done = self.get("pending_edits", edit["id"])
        self.assertEqual(done["status"], "applied")
        self.assertTrue(done["applied"])

    def test_non_admin_cannot_send_edit(self):
        _, _, r = self.room_with_rules()
        _, player, mb = self.join_room(r["room"])
        self.assertEqual(self.send_edit(player, r["room"], mb, {"op": "give_egg", "species": 280})[0], 403)

    def test_edit_for_other_room_member_rejected(self):
        _, admin, r = self.room_with_rules()
        _, _, other = self.room_with_rules()
        s, out = self.send_edit(admin, r["room"], other["member"], {"op": "give_egg", "species": 280})
        self.assertEqual(s, 400, out)

    def test_bad_op_rejected(self):
        _, admin, r = self.room_with_rules()
        for op, field in (({"op": "give_item", "item": 68, "qty": 0}, "op.qty"), ({"op": "give_pokemon", "species": 280, "level": 101}, "op.level"),
                          ({"op": "give_egg", "species": 0}, "op.species"), ({"op": "steal"}, "op.op")):
            s, out = self.send_edit(admin, r["room"], r["member"], op)
            self.assertEqual(s, 400, out)
            self.assertIn(field, out["message"].lower())

    def test_only_owner_acks_and_only_once(self):
        _, admin, r = self.room_with_rules()
        _, player, mb = self.join_room(r["room"])
        _, out = self.send_edit(admin, r["room"], mb, {"op": "give_egg", "species": 280})
        ack = f"/api/lockemon/edits/{out['id']}/ack"
        self.assertEqual(call("POST", ack, {"status": "applied"}, admin)[0], 403)
        self.assertEqual(call("POST", ack, {"status": "failed", "reason": "boxes_full"}, player)[0], 200)
        self.assertEqual(self.get("pending_edits", out["id"])["reason"], "boxes_full")
        self.assertEqual(call("POST", ack, {"status": "applied"}, player)[0], 409)

    def test_edits_visible_to_owner_and_admin_only(self):
        _, admin, r = self.room_with_rules()
        _, player, mb = self.join_room(r["room"])
        _, other, _ = self.join_room(r["room"])
        _, stranger = self.user()
        self.send_edit(admin, r["room"], mb, {"op": "give_egg", "species": 280})
        self.assertEqual(len(self.edits_seen(player, mb)), 1)
        self.assertEqual(len(self.edits_seen(admin, mb)), 1)
        self.assertEqual(self.edits_seen(other, mb), [])
        self.assertEqual(self.edits_seen(stranger, mb), [])

    def test_world_lists_only_open_public_rooms_and_join_requires_membership_path(self):
        _, owner = self.user()
        _, visitor = self.user()
        def create(mode):
            status, data = call("POST", "/api/lockemon/rooms/create",
                                {"name": mode, "mode": mode, "emblem": "wave", "rom_sha1": "a" * 40}, owner)
            self.assertEqual(status, 200, data)
            self.created.append(("rooms", data["room"]))
            return data

        public = create("public")
        private = create("private")
        solo = create("solo")
        closed = create("public")
        self.assertRegex(private["invite_code"], "^[A-HJ-NP-Z2-9]{6}$")
        self.assertEqual((public["invite_code"], solo["invite_code"]), ("", ""))
        self.assertEqual(call("POST", f"/api/lockemon/rooms/{closed['room']}/close", {}, owner)[0], 200)

        self.assertEqual(call("GET", "/api/lockemon/world")[0], 401)
        status, world = call("GET", "/api/lockemon/world", token=visitor)
        self.assertEqual(status, 200, world)
        self.assertEqual(world["rooms"], [{"id": public["room"], "name": "public", "emblem": "wave"}])
        self.assertIsNone(world["next"])
        _, final_page = call("GET", f"/api/lockemon/world?after={public['room']}", token=visitor)
        self.assertEqual(final_page["rooms"], [])
        self.assertEqual(call("GET", f"/api/collections/rooms/records/{public['room']}", token=visitor)[0], 404)
        for hidden in (private, solo, closed):
            self.assertEqual(call("POST", f"/api/lockemon/world/{hidden['room']}/join", {}, visitor)[0], 404)
        self.assertEqual(call("POST", "/api/lockemon/join", {"invite_code": solo["invite_code"]}, visitor)[0], 404)
        status, joined = call("POST", f"/api/lockemon/world/{public['room']}/join", {}, visitor)
        self.assertEqual(status, 200, joined)
        self.assertEqual(call("POST", f"/api/lockemon/world/{public['room']}/join", {}, visitor), (200, joined))
        self.assertEqual(call("GET", f"/api/collections/rooms/records/{public['room']}", token=visitor)[0], 200)
        self.assertEqual(len(self.events(solo["room"], "joined")), 1)

    def test_owner_can_edit_identity_with_mode_fixed(self):
        _, owner, room = self.room_via_api()
        _, visitor = self.user()
        route = f"/api/lockemon/rooms/{room['room']}/identity"
        self.assertEqual(call("POST", route, {"name": "Ruta", "emblem": "invalid"}, owner)[0], 400)
        self.assertEqual(call("POST", route, {"name": "Ruta", "emblem": "star"}, visitor)[0], 403)
        status, identity = call("POST", route, {"name": " Ruta ", "emblem": "star", "mode": "public"}, owner)
        self.assertEqual((status, identity), (200, {"name": "Ruta", "emblem": "star"}))
        _, saved = call("GET", f"/api/collections/rooms/records/{room['room']}", token=owner)
        self.assertEqual((saved["name"], saved["emblem"], saved["mode"], saved["invite_code"]),
                         ("Ruta", "star", "private", room["invite_code"]))
        self.assertEqual(call("POST", "/api/lockemon/rooms",
                              {"name": "Ruta", "mode": "unknown", "rom_sha1": "a" * 40}, owner)[0], 400)

    def test_create_room_validates_and_creates_member(self):
        u, tok = self.user()
        for body in ({"name": "", "rom_sha1": "a" * 40}, {"name": "x" * 41, "rom_sha1": "a" * 40},
                     {"name": "ok", "rom_sha1": "zz"}):
            self.assertEqual(call("POST", "/api/lockemon/rooms", body, tok)[0], 400)
        self.assertEqual(call("POST", "/api/lockemon/rooms", {"name": "ok", "rom_sha1": "a" * 40})[0], 401)
        _, tok, r = self.room_via_api()
        self.assertRegex(r["invite_code"], "^[A-HJ-NP-Z2-9]{6}$")
        _, room = call("GET", f"/api/collections/rooms/records/{r['room']}", token=tok)
        self.assertEqual((room["game"], room["graveyard_box"]), ("emerald-es", 14))
        self.assertEqual([e["kind"] for e in self.events(r["room"])], ["joined"])

    def test_join_with_code_creates_member_and_event(self):
        _, _, r = self.room_via_api()
        v, tok = self.user()
        s, j = call("POST", "/api/lockemon/join", {"invite_code": r["invite_code"].lower()}, tok)
        self.assertEqual(s, 200, j)
        self.assertEqual(j["room"], r["room"])
        s, m = call("GET", f"/api/collections/members/records/{j['member']}", token=self.admin)
        self.assertEqual((m["user"], m["dead_pids"], m["badges"], m["emulator_mode"]),
                         (v["id"], [], 0, "integrated"))
        self.assertEqual(len(self.events(r["room"], "joined")), 2)
        s, j2 = call("POST", "/api/lockemon/join", {"invite_code": r["invite_code"]}, tok)
        self.assertEqual(j2["member"], j["member"])
        self.assertEqual(len(self.events(r["room"], "joined")), 2)

    def test_join_unknown_code_404(self):
        _, tok = self.user()
        self.assertEqual(call("POST", "/api/lockemon/join", {"invite_code": "ZZZZZZ"}, tok)[0], 404)

    def test_new_badges_create_events(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(badges=3))
        self.assertEqual(self.events(r["room"], "badge"), [])
        self.upload(tok, r["member"], self.summary(badges=5))
        self.assertEqual([e["payload"]["badge"] for e in self.events(r["room"], "badge")], [4, 5])
        _, m = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        self.assertEqual(m["badges"], 5)

    def test_capture_event_and_first_snapshot_silent(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)]))
        self.assertEqual(self.events(r["room"], "capture"), [])
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)], box=[self.mon(2, species=300)]))
        ev = self.events(r["room"], "capture")
        self.assertEqual([(e["payload"]["species"], e["payload"]["nickname"]) for e in ev], [(300, "M2")])

    def test_caught_locations_persist_and_follow_the_save_trainer(self):
        _, tok, r = self.room_via_api()
        first = dict(self.mon(1, species=288), metLevel=4, metLocation=16)
        hatched = dict(self.mon(2), metLevel=0, metLocation=17)
        traded = dict(self.mon(3, ot=99), metLevel=4, metLocation=18)
        egg = dict(self.mon(4, egg=True), metLevel=4, metLocation=19)
        daycare = dict(self.mon(5), metLevel=3, metLocation=20)
        starter = dict(self.mon(6, species=281), metLevel=5, metLocation=16)
        castform = dict(self.mon(7, species=385), metLevel=25, metLocation=34)
        self.upload(tok, r["member"], self.summary(party=[starter, hatched], box=[traded, egg, castform], daycare=[daycare]))
        path = f"/api/collections/members/records/{r['member']}"
        _, member = call("GET", path, token=tok)
        self.assertEqual(member["caught_locations"], {"trainer": 131073, "locations": [20]})
        self.assertIn(call("PATCH", path, {"caught_locations": {}}, tok)[0], (400, 403, 404))
        self.upload(tok, r["member"], self.summary(box=[first]))
        self.upload(tok, r["member"], self.summary())
        _, member = call("GET", path, token=tok)
        self.assertEqual(member["caught_locations"]["locations"], [16, 20])
        self.upload(tok, r["member"], self.summary(tid=2))
        _, member = call("GET", path, token=tok)
        self.assertEqual(member["caught_locations"], {"trainer": 131074, "locations": []})

    def test_fainted_party_member_is_death_once(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        dead = self.summary(party=[self.mon(1, hp=0), self.mon(2)])
        self.upload(tok, r["member"], dead)
        self.upload(tok, r["member"], dead)
        ev = self.events(r["room"], "death")
        self.assertEqual([e["payload"]["pid"] for e in ev], [1])
        _, m = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        self.assertEqual(m["dead_pids"], [1])

    def test_moved_to_graveyard_box_is_death(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(2)], grave=[self.mon(1)]))
        self.assertEqual([e["payload"]["pid"] for e in self.events(r["room"], "death")], [1])

    def test_moved_to_normal_box_is_not_death(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(2)], box=[self.mon(1)]))
        self.assertEqual(self.events(r["room"], "death"), [])

    def test_late_save_cannot_remove_a_party_member(self):
        _, tok, r = self.room_via_api()
        current = dict(self.summary(party=[self.mon(1)], badges=2), saveIndex=15)
        self.upload(tok, r["member"], current)
        for index in (14, 15):
            old = dict(self.summary(), saveIndex=index)
            status, _ = send_snapshot(tok, r["member"], old)
            self.assertEqual(status, 409)
        self.upload(tok, r["member"], dict(current, saveIndex=16))
        self.assertEqual(self.events(r["room"], "death"), [])
        self.assertEqual(self.events(r["room"], "capture"), [])
        _, snaps = call("GET", f"/api/collections/snapshots/records?filter=member='{r['member']}'", token=tok)
        self.assertEqual(snaps["totalItems"], 2)

    def test_requires_an_emerald_save(self):
        _, tok, r = self.room_via_api()
        summary = dict(self.summary(), saveIndex=1)
        path = "/api/collections/snapshots/records"
        self.assertEqual(call("POST", path, {"member": r["member"], "summary": summary}, tok)[0], 400)
        self.assertEqual(send_snapshot(tok, r["member"], summary, bytes(0x20000))[0], 400)

    def test_rejects_badges_and_victory_that_do_not_match_the_save(self):
        _, tok, r = self.room_with_rules()
        self.upload(tok, r["member"], self.summary(badges=7))
        real = dict(self.summary(badges=8), saveIndex=2)
        for field, value in (("badges", 7), ("hallOfFame", True), ("trainerId", 3), ("saveIndex", 3)):
            status, result = send_snapshot(tok, r["member"], {**real, field: value}, emerald_sav(real))
            self.assertEqual(status, 400, result)
            self.assertIn(field, result["message"])
        self.assertEqual(self.events(r["room"], "badge"), [])
        self.assertEqual(self.get("rooms", r["room"])["status"], "playing")
        self.assertEqual(self.get("members", r["member"])["badges"], 7)
        status, accepted = send_snapshot(tok, r["member"], real, emerald_sav(real))
        self.assertEqual(status, 200, accepted)
        self.assertTrue(accepted["progress_verified"])
        self.assertEqual(self.get("members", r["member"])["badges"], 8)

    def test_uses_the_newest_valid_rotated_save_slot(self):
        _, tok, r = self.room_via_api()
        current = dict(self.summary(badges=3), saveIndex=5)
        older = dict(self.summary(badges=2), saveIndex=4)
        sav = emerald_sav(older, current)
        self.assertEqual(send_snapshot(tok, r["member"], older, sav)[0], 400)
        self.assertEqual(send_snapshot(tok, r["member"], current, sav)[0], 200)

    def test_verifies_the_previous_save_even_if_it_predates_the_migration(self):
        _, tok, r = self.room_with_rules()
        first = self.upload(tok, r["member"], self.summary(badges=7))
        status, result = call("PATCH", f"/api/collections/snapshots/records/{first['id']}",
                              {"progress_verified": False}, self.admin)
        self.assertEqual(status, 200, result)
        self.upload(tok, r["member"], self.summary(badges=8))
        self.assertEqual(len(self.events(r["room"], "badge")), 1)

    def test_snapshot_without_summary_is_400(self):
        _, tok, r = self.room_via_api()
        s, _ = call("POST", "/api/collections/snapshots/records", {"member": r["member"]}, tok)
        self.assertEqual(s, 400)
        _, snaps = call("GET", f"/api/collections/snapshots/records?filter=member='{r['member']}'", token=tok)
        self.assertEqual(snaps["totalItems"], 0)

    def test_rejected_snapshot_changes_nothing(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], dict(self.summary(party=[self.mon(1), self.mon(2)], badges=1), saveIndex=5))
        self.upload(tok, r["member"], dict(self.summary(party=[self.mon(2)], badges=2), saveIndex=6))
        _, before = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        s, _ = send_snapshot(tok, r["member"], dict(self.summary(party=[], badges=0), saveIndex=3))
        self.assertEqual(s, 409)
        _, after = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        self.assertEqual((after["badges"], after["dead_pids"]), (before["badges"], before["dead_pids"]))
        self.assertEqual((after["badges"], after["dead_pids"]), (2, [1]))
        _, snaps = call("GET", f"/api/collections/snapshots/records?filter=member='{r['member']}'", token=tok)
        self.assertEqual(snaps["totalItems"], 2)

    def test_malformed_boxes_generate_no_deaths(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        bad = self.summary(party=[self.mon(2)])
        bad["boxes"] = bad["boxes"][:3]
        self.upload(tok, r["member"], bad)
        self.assertEqual(self.events(r["room"], "death"), [])

    def test_released_is_death(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(2)]))
        self.assertEqual([e["payload"]["pid"] for e in self.events(r["room"], "death")], [1])

    def test_undecodable_snapshot_generates_no_deaths(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)], badges=1))
        self.upload(tok, r["member"], self.summary(party=[self.mon(2, hp=0)], badges=2, undecodable=1))
        self.assertEqual(self.events(r["room"], "death"), [])
        self.assertEqual(len(self.events(r["room"], "badge")), 1)

    def test_eggIsNotCaptureOrDeath(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(9, egg=True, hp=0)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)], box=[self.mon(8, egg=True)]))
        self.assertEqual(self.events(r["room"], "death"), [])
        self.assertEqual(self.events(r["room"], "capture"), [])

    def test_tradedIsNotCapture(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2, ot=0xFFFFFFFF)]))
        self.assertEqual(self.events(r["room"], "capture"), [])

    def test_keeps_last_10_snapshots(self):
        _, tok, r = self.room_via_api()
        for i in range(12):
            self.upload(tok, r["member"], self.summary(badges=i % 8))
        _, res = call("GET", f"/api/collections/snapshots/records?perPage=50&filter=member='{r['member']}'", token=self.admin)
        self.assertEqual(res["totalItems"], 10)

    # ---- Revision final: guarderia, nueva base y limites ----
    def test_party_mon_left_at_daycare_is_not_death(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(2)], daycare=[self.mon(1)]))
        self.upload(tok, r["member"], self.summary(party=[self.mon(1), self.mon(2)]))
        self.assertEqual(self.events(r["room"], "death"), [])
        self.assertEqual(self.events(r["room"], "capture"), [])

    def post_snapshot(self, tok, member, summary):
        s, r = send_snapshot(tok, member, summary)
        if s == 200:
            self.created.append(("snapshots", r["id"]))
        return s

    def test_new_game_with_other_trainer_id_is_new_baseline(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], dict(self.summary(party=[self.mon(1), self.mon(2)], badges=3), saveIndex=50))
        call("PATCH", f"/api/collections/members/records/{r['member']}", {"dead_pids": [9]}, self.admin)
        # Partida nueva (otro ID): saveIndex menor, sin equipo y con un Pokemon desconocido -> aceptada sin eventos.
        new = dict(self.summary(party=[self.mon(7, tid=5)], tid=5), saveIndex=2)
        self.assertEqual(self.post_snapshot(tok, r["member"], new), 200)
        self.assertEqual([e["kind"] for e in self.events(r["room"]) if e["kind"] != "joined"], [])
        _, m = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        self.assertEqual(m["dead_pids"], [9])
        # La misma partida sigue con la regla normal.
        self.assertEqual(self.post_snapshot(tok, r["member"], new), 409)

    def test_reset_baseline_accepts_older_save_once(self):
        _, tok, r = self.room_via_api()
        self.upload(tok, r["member"], dict(self.summary(party=[self.mon(1), self.mon(2)], badges=2), saveIndex=40))
        old = dict(self.summary(party=[self.mon(2)]), saveIndex=3)
        self.assertEqual(self.post_snapshot(tok, r["member"], old), 409)
        s, _ = call("PATCH", f"/api/collections/members/records/{r['member']}", {"reset_baseline": True}, self.admin)
        self.assertEqual(s, 200)
        self.assertEqual(self.post_snapshot(tok, r["member"], old), 200)
        self.assertEqual(self.events(r["room"], "death"), [])
        _, m = call("GET", f"/api/collections/members/records/{r['member']}", token=self.admin)
        self.assertEqual((m["reset_baseline"], m["dead_pids"]), (False, []))
        self.assertEqual(self.post_snapshot(tok, r["member"], dict(old, saveIndex=2)), 409)

    def test_client_cannot_set_reset_baseline(self):
        u, tok = self.user()
        _, member = self.room_with_member(u)
        s, _ = call("PATCH", f"/api/collections/members/records/{member['id']}", {"reset_baseline": True}, tok)
        self.assertIn(s, (400, 403, 404))
        _, m = call("GET", f"/api/collections/members/records/{member['id']}", token=self.admin)
        self.assertFalse(m["reset_baseline"])

    def test_zz_rate_limits_auth_and_join(self):
        # Ultimo por orden alfabetico: agota el cupo de la ventana (10 s) y luego la deja pasar.
        _, tok = self.user()
        joins = [call("POST", "/api/lockemon/join", {"invite_code": "ZZZZZZ"}, tok)[0] for _ in range(7)]
        self.assertIn(404, joins)
        self.assertEqual(joins[-1], 429)
        logins = [call("POST", "/api/collections/users/auth-with-password",
                       {"identity": "nadie@test.local", "password": "x"})[0] for _ in range(7)]
        self.assertIn(400, logins)
        self.assertEqual(logins[-1], 429)
        time.sleep(11)


if __name__ == "__main__":
    unittest.main()
