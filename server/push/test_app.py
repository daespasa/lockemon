from contextlib import closing
import http.client
import json
import threading
import unittest
from unittest.mock import Mock

from server.push.app import Fcm, serve


class PushTest(unittest.TestCase):
    def setUp(self):
        self.sender = Mock()
        self.sender.send.return_value = {"sent": 1, "invalid": ["old"]}
        self.server = serve(("127.0.0.1", 0), "test-shared-key", self.sender)
        self.thread = threading.Thread(target=self.server.serve_forever)
        self.thread.start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.thread.join)
        self.addCleanup(self.server.shutdown)

    def request(self, secret, tokens):
        conn = http.client.HTTPConnection(*self.server.server_address, timeout=3)
        with closing(conn):
            conn.request("POST", "/send", json.dumps({
                "tokens": tokens, "title": "Sala", "body": "Captura", "room": "abcdefghijklmno", "recipient": "zyxwvutsrqponml",
            }), {"X-Push-Secret": secret})
            response = conn.getresponse()
            return response.status, json.loads(response.read())

    def test_bad_secret_never_sends(self):
        self.assertEqual(self.request("wrong", ["old"])[0], 401)
        self.sender.send.assert_not_called()

    def test_invalid_fcm_token_is_removed_and_message_opens_room(self):
        http = Mock()
        def response(_url, **kwargs):
            if kwargs["json"]["message"]["token"] == "fresh":
                return Mock(status_code=200)
            return Mock(status_code=404, json=lambda: {"error": {"details": [{"errorCode": "UNREGISTERED"}]}})

        http.post.side_effect = response
        credentials = Mock(project_id="test-project", valid=True, token="mock-oauth")
        delete = Mock()
        fcm = Fcm(credentials, http, delete)
        msg = {"title": "Sala", "body": "Captura", "room": "abcdefghijklmno", "recipient": "zyxwvutsrqponml"}
        self.assertEqual(fcm.send(["fresh", "old"], msg), {"sent": 1, "invalid": ["old"]})
        delete.assert_called_once_with("old")
        sent = http.post.call_args_list[0].kwargs["json"]["message"]
        self.assertNotIn("notification", sent)
        self.assertNotIn("notification", sent["android"])
        self.assertEqual(sent["data"], msg)

    def test_rejects_malformed_tokens_even_with_correct_secret(self):
        self.assertEqual(self.request("test-shared-key", ["wrong'filter"])[0], 400)
        self.sender.send.assert_not_called()

    def test_project_not_found_does_not_remove_token(self):
        http = Mock()
        http.post.return_value = Mock(status_code=404, json=lambda: {"error": {"status": "NOT_FOUND"}})
        credentials = Mock(project_id="test-project", valid=True, token="mock-oauth")
        delete = Mock()
        msg = {"title": "Sala", "body": "Captura", "room": "abcdefghijklmno", "recipient": "zyxwvutsrqponml"}
        self.assertEqual(Fcm(credentials, http, delete).send(["fresh"], msg), {"sent": 0, "invalid": []})
        delete.assert_not_called()

    def test_valid_request_returns_send_counts(self):
        code, result = self.request("test-shared-key", ["fresh", "old"])
        self.assertEqual(code, 200)
        self.assertEqual(result, {"sent": 1, "invalid": ["old"]})
