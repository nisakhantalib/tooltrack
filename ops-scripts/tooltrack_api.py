"""Small client for the ToolTrack REST API, using only the Python standard library.

Reads are open; writes send the X-API-Key header. Connection errors and 5xx answers are retried twice with a
short pause, because a cloud host can be waking up. 4xx answers are returned, not raised, so a script can report
the API's explanation (for example which field was wrong) next to the row it concerns.
"""
from __future__ import annotations

import json
import time
import urllib.error
import urllib.request
from dataclasses import dataclass
from typing import Any, Callable

# A transport takes (method, url, body bytes or None, headers) and returns (status, body text).
Transport = Callable[[str, str, bytes | None, dict[str, str]], tuple[int, str]]


class ApiError(RuntimeError):
    """The API couldn't be reached, or answered with something that isn't usable."""


@dataclass
class Response:
    status: int
    data: Any

    @property
    def ok(self) -> bool:
        return 200 <= self.status < 300


def urllib_transport(method: str, url: str, body: bytes | None, headers: dict[str, str]) -> tuple[int, str]:
    req = urllib.request.Request(url, data=body, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, r.read().decode("utf-8")
    except urllib.error.HTTPError as e:  # 4xx and 5xx still carry a JSON body
        return e.code, e.read().decode("utf-8", errors="replace")


class ToolTrackApi:
    def __init__(self, base_url: str, api_key: str = "", transport: Transport = urllib_transport,
                 retries: int = 2, pause: float = 1.5):
        self.base_url = base_url.rstrip("/")
        self.api_key = api_key
        self.transport = transport
        self.retries = retries
        self.pause = pause

    def _call(self, method: str, path: str, payload: dict | None = None) -> Response:
        url = f"{self.base_url}/{path.lstrip('/')}"
        headers = {"Accept": "application/json"}
        body = None
        if payload is not None:
            body = json.dumps(payload).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if method != "GET":
            if not self.api_key:
                raise ApiError("TOOLTRACK_API_KEY is not set, so changes can't be made")
            headers["X-API-Key"] = self.api_key
        last: Exception | None = None
        for attempt in range(self.retries + 1):
            try:
                status, text = self.transport(method, url, body, headers)
            except OSError as e:  # connection refused, DNS, timeout
                last = e
            else:
                if status < 500:
                    try:
                        return Response(status, json.loads(text) if text else None)
                    except json.JSONDecodeError as e:
                        raise ApiError(f"{method} {url} answered HTTP {status} with text that isn't JSON") from e
                last = ApiError(f"{method} {url} answered HTTP {status}")
            if attempt < self.retries:
                time.sleep(self.pause * (attempt + 1))
        raise ApiError(f"{method} {url} failed after {self.retries + 1} attempts: {last}")

    def tools(self) -> list[dict]:
        r = self._call("GET", "tools")
        if not r.ok or not isinstance(r.data, list):
            raise ApiError(f"GET tools answered HTTP {r.status}")
        return r.data

    def bases(self) -> list[dict]:
        r = self._call("GET", "bases")
        if not r.ok:
            raise ApiError(f"GET bases answered HTTP {r.status}")
        return r.data

    def create_tool(self, tool: dict) -> Response:
        return self._call("POST", "tools", tool)
