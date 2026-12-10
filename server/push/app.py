"""Private bridge from PocketBase to the FCM HTTP v1 API."""
import hmac
import json
import logging
import os
import re
from concurrent.futures import ThreadPoolExecutor
from http.server import BaseHTTPRequestHandler, HTTPServer
from threading import Lock

import requests
from google.auth.exceptions import GoogleAuthError
from google.auth.transport.requests import Request
from google.oauth2.service_account import Credentials

CHANNEL = "room_activity"
TOKEN = re.compile(r"[A-Za-z0-9_:-]{1,4096}")
RECORD = re.compile(r"[a-z0-9]{15}")
TIMEOUT = (2, 4)
MAX_BODY = 140_000
LOG = logging.getLogger("lockemon.push")


def http_session():
    session = requests.Session()
    session.trust_env = False
    return session


class PocketBase:
    base = "http://pocketbase:8090/api"

    def __init__(self, identity, password, http):
        self.body = {"identity": identity, "password": password}
        self.http = http
        self.token = None

    def request(self, method, path, **kwargs):
        for _ in range(2):
            if self.token is None:
                auth = self.http.post(self.base + "/collections/_superusers/auth-with-password",
                                      json=self.body, timeout=TIMEOUT, allow_redirects=False)
                auth.raise_for_status()
                self.token = auth.json()["token"]
            result = self.http.request(method, self.base + path, headers={"Authorization": self.token},
                                       timeout=TIMEOUT, allow_redirects=False, **kwargs)
            if result.status_code != 401:
                return result
            self.token = None
        result.raise_for_status()

    def delete_token(self, token):
        if not TOKEN.fullmatch(token):
            return
        path = "/collections/push_tokens/records"
        result = self.request("GET", path, params={"filter": f"token = '{token}'", "perPage": 1})
        result.raise_for_status()
        for row in result.json()["items"]:
            record = row["id"]
            if RECORD.fullmatch(record):
                deleted = self.request("DELETE", f"{path}/{record}")
                if deleted.status_code != 404:
                    deleted.raise_for_status()


class Fcm:
    def __init__(self, credentials, http, delete):
        if not re.fullmatch(r"[a-z0-9-]+", credentials.project_id or ""):
            raise ValueError("Invalid Firebase project ID")
        self.credentials = credentials
        self.http = http
        self.delete = delete
        self.lock = Lock()
        self.url = f"https://fcm.googleapis.com/v1/projects/{credentials.project_id}/messages:send"

    def authorization(self):
        with self.lock:
            if not self.credentials.valid:
                with http_session() as session:
                    transport = Request(session=session)
                    self.credentials.refresh(lambda **kwargs: transport(**(kwargs | {"timeout": 4})))
            return "Bearer " + self.credentials.token

    def send(self, tokens, msg):
        headers = {"Authorization": self.authorization()}

        def send_one(token):
            try:
                response = self.http.post(self.url, headers=headers, json={"message": {
                    "token": token,
                    "notification": {"title": msg["title"], "body": msg["body"]},
                    "data": {"room": msg["room"]},
                    "android": {"ttl": "300s", "notification": {"channel_id": CHANNEL}},
                }}, timeout=TIMEOUT, allow_redirects=False)
                if response.status_code == 200:
                    return "sent"
                if response.status_code == 404:
                    details = response.json().get("error", {}).get("details", [])
                    if any(d.get("errorCode") == "UNREGISTERED" for d in details):
                        return "invalid"
                LOG.warning("FCM rechazó un aviso (HTTP %s)", response.status_code)
            except (requests.RequestException, ValueError):
                LOG.warning("FCM no pudo procesar un aviso")
            return "failed"

        with ThreadPoolExecutor(max_workers=8) as pool:
            outcomes = list(pool.map(send_one, tokens))
        invalid = [token for token, state in zip(tokens, outcomes) if state == "invalid"]
        for token in invalid:
            try:
                self.delete(token)
            except (requests.RequestException, ValueError, KeyError):
                LOG.warning("No se pudo retirar un token inválido de PocketBase")
        return {"sent": outcomes.count("sent"), "invalid": invalid}


def valid(data):
    if not isinstance(data, dict):
        return False
    tokens = data.get("tokens")
    return (isinstance(tokens, list) and 1 <= len(tokens) <= 32
            and all(isinstance(t, str) and TOKEN.fullmatch(t) for t in tokens)
            and all(isinstance(data.get(key), str) and 1 <= len(data[key]) <= limit
                    for key, limit in (("title", 100), ("body", 300)))
            and isinstance(data.get("room"), str) and RECORD.fullmatch(data["room"]))


def serve(address, secret, sender):
    if not secret:
        raise ValueError("PUSH_SECRET is required")
    expected = secret.encode()

    class Handler(BaseHTTPRequestHandler):
        def setup(self):
            self.request.settimeout(5)
            super().setup()

        def log_message(self, _format, *_args):
            # La línea de petición puede contener datos privados.
            return

        def reply(self, status, value):
            payload = json.dumps(value).encode()
            try:
                self.send_response(status)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(payload)))
                self.end_headers()
                self.wfile.write(payload)
            except (BrokenPipeError, ConnectionResetError, TimeoutError):
                pass  # PocketBase puede haber agotado su plazo mientras FCM termina.

        def do_GET(self):
            if self.path == "/health":
                self.reply(200, {"ok": True})
            else:
                self.reply(404, {})

        def do_POST(self):
            if self.path != "/send":
                return self.reply(404, {})
            if not hmac.compare_digest(self.headers.get("X-Push-Secret", "").encode(), expected):
                return self.reply(401, {})
            try:
                size = int(self.headers.get("Content-Length", "0"))
                if not 0 < size <= MAX_BODY:
                    return self.reply(400, {})
                data = json.loads(self.rfile.read(size))
                if not valid(data):
                    return self.reply(400, {})
            except (ValueError, TimeoutError):
                return self.reply(400, {})
            try:
                result = sender.send(list(dict.fromkeys(data["tokens"])), data)
            except (requests.RequestException, GoogleAuthError):
                LOG.warning("No se pudo autenticar el envío a FCM")
                return self.reply(502, {})
            self.reply(200, result)

    return HTTPServer(address, Handler)


def main():
    logging.basicConfig(level=logging.INFO)
    credentials = Credentials.from_service_account_file(
        os.environ["GOOGLE_APPLICATION_CREDENTIALS"],
        scopes=["https://www.googleapis.com/auth/firebase.messaging"],
    )
    with http_session() as pb_http:
        pb = PocketBase(os.environ["PB_ADMIN_EMAIL"], os.environ["PB_ADMIN_PASSWORD"], pb_http)

        class FcmHttp:
            def post(self, url, **kwargs):
                with http_session() as http:
                    return http.post(url, **kwargs)

        with serve(("0.0.0.0", 8080), os.environ["PUSH_SECRET"], Fcm(credentials, FcmHttp(), pb.delete_token)) as server:
            server.serve_forever()


if __name__ == "__main__":
    main()
