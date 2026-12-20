"""Posts marked in the user's own browser by the Chrome extension (see ../../extension): a local server appends them to marked.jsonl."""
import json
import os
import re
from http.server import BaseHTTPRequestHandler, HTTPServer

from .model import RawPost, read_posts

_POST_URL = re.compile(r"^https://(www|m|web)\.facebook\.com/\S+$")
MAX_BODY = 200_000


def read_marked(path):
    """The posts marked so far; empty when nothing was marked."""
    return read_posts(path) if os.path.exists(path) else []


def post_of(body, default_owner=""):
    """The RawPost of an extension request body, or None when it is not a Facebook post with text."""
    url, text = body.get("url") or "", (body.get("text") or "").strip()
    if not _POST_URL.match(url) or not text:
        return None
    images = tuple(u for u in (body.get("imageUrls") or ()) if isinstance(u, str) and u.startswith("https://"))
    return RawPost(url, text, images, "extension", owner=(body.get("owner") or default_owner).strip().lstrip("@"))


def handler(path, default_owner):
    """The request handler class writing to `path`. POST /mark needs the X-Fbimport header: a plain web page cannot send it cross-origin."""

    class Handler(BaseHTTPRequestHandler):
        def _reply(self, status, body):
            data = json.dumps(body).encode("utf-8")
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def do_GET(self):
            self._reply(200, {"ok": True}) if self.path == "/ping" else self._reply(404, {"message": "Not found"})

        def do_POST(self):
            if self.path != "/mark" or self.headers.get("X-Fbimport") != "1":
                return self._reply(403, {"message": "Not allowed"})
            length = int(self.headers.get("Content-Length") or 0)
            if length > MAX_BODY:
                return self._reply(413, {"message": "Too large"})
            try:
                post = post_of(json.loads(self.rfile.read(length) or b"{}"), default_owner)
            except (ValueError, AttributeError):
                post = None
            if post is None:
                return self._reply(400, {"message": "Need a facebook.com post url and its text"})
            with open(path, "a", encoding="utf-8") as handle:
                handle.write(post.to_json() + "\n")
            self._reply(200, {"url": post.url, "owner": post.owner})

        def log_message(self, *args):
            pass

    return Handler


def serve(path, port=8765, default_owner="", log=print):
    """Listens on 127.0.0.1 only, until interrupted."""
    server = HTTPServer(("127.0.0.1", port), handler(path, default_owner))
    log("listening on http://127.0.0.1:%d, writing %s (Ctrl+C to stop)" % (port, path))
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        server.server_close()
