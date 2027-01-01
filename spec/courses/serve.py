"""Fixture server behind a TLS reverse proxy. Run inside the artifact directory."""
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer


class Courses(SimpleHTTPRequestHandler):
    def end_headers(self):
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Cache-Control", "no-cache")
        super().end_headers()

    def list_directory(self, path):
        self.send_error(404)


ThreadingHTTPServer(("127.0.0.1", 17953), Courses).serve_forever()
