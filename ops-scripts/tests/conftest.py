import json
import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from tooltrack_api import ToolTrackApi  # noqa: E402

TOOLS = [
    {"id": 1, "serialNo": "MWD-2215", "toolType": "MWD tool", "baseName": "Labuan Base", "status": "AVAILABLE", "certDue": "2026-12-21"},
    {"id": 2, "serialNo": "JAR-4401", "toolType": "Drilling jar", "baseName": "Miri Base", "status": "AVAILABLE", "certDue": "2027-01-03"},
    {"id": 3, "serialNo": "WL-1088", "toolType": "Wireline logging tool", "baseName": "Port Klang Workshop", "status": "AVAILABLE", "certDue": "2027-12-25"},
    {"id": 4, "serialNo": "MTR-3118", "toolType": "Downhole mud motor", "baseName": "Bintulu Yard", "status": "ON_JOB", "location": "Rig Seroja-1", "certDue": "2027-01-19"},
]
BASES = [{"id": 1, "code": "LBN"}, {"id": 3, "code": "MRI"}, {"id": 4, "code": "BTU"}]


class FakeServer:
    """Answers like the Java API and records every call, so tests check exactly what was sent."""

    def __init__(self, tools=None):
        self.tools = list(tools if tools is not None else TOOLS)
        self.calls = []
        self.fail_next = 0

    def __call__(self, method, url, body, headers):
        self.calls.append((method, url, json.loads(body) if body else None, headers))
        if self.fail_next:
            self.fail_next -= 1
            return 503, ""
        path = url.split("/api/", 1)[1]
        if method == "GET" and path == "tools":
            return 200, json.dumps(self.tools)
        if method == "GET" and path == "bases":
            return 200, json.dumps(BASES)
        if method == "POST" and path == "tools":
            data = json.loads(body)
            if any(t["serialNo"] == data["serialNo"] for t in self.tools):
                return 400, json.dumps({"error": "Invalid input", "fields": {"serialNo": data["serialNo"] + " is already in the register"}})
            new = {**data, "id": 100 + len(self.tools), "status": "AVAILABLE"}
            self.tools.append(new)
            return 201, json.dumps(new)
        return 404, json.dumps({"error": "not found"})


@pytest.fixture
def server():
    return FakeServer()


@pytest.fixture
def api(server):
    return ToolTrackApi("http://test/tooltrack/api", api_key="k", transport=server, pause=0)
