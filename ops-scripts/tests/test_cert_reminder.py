from datetime import date

import cert_reminder
from conftest import FakeServer
from tooltrack_api import ToolTrackApi

TODAY = date(2026, 12, 25)


def test_lists_expired_and_due_tools_most_urgent_first(server):
    due = cert_reminder.due_tools(server.tools, TODAY, 30)
    assert [t["serialNo"] for t in due] == ["MWD-2215", "JAR-4401", "MTR-3118"]
    assert due[0]["days_left"] == -4


def test_exit_code_1_for_planning_work_and_writes_the_csv(api, tmp_path):
    out = tmp_path / "due.csv"
    assert cert_reminder.main(["--days", "30", "--csv", str(out)], api=api, today=TODAY) == 1
    lines = out.read_text(encoding="utf-8").splitlines()
    assert lines[0] == "base,serial_no,tool_type,status,cert_due,days_left"
    assert lines[1].startswith("Labuan Base,MWD-2215")


def test_exit_code_2_when_a_certificate_expired_on_a_rig(tmp_path):
    tools = [{"id": 9, "serialNo": "MTR-3140", "toolType": "Downhole mud motor", "baseName": "Miri Base",
              "status": "ON_JOB", "location": "Rig Seroja-1", "certDue": "2026-12-20"}]
    api = ToolTrackApi("http://test/tooltrack/api", transport=FakeServer(tools), pause=0)
    md = tmp_path / "summary.md"
    assert cert_reminder.main(["--markdown", str(md)], api=api, today=TODAY) == 2
    assert "Action today" in md.read_text()
    assert "MTR-3140 at Rig Seroja-1" in md.read_text()


def test_exit_code_0_when_nothing_is_due():
    api = ToolTrackApi("http://test/tooltrack/api", transport=FakeServer([]), pause=0)
    assert cert_reminder.main([], api=api, today=TODAY) == 0


def test_a_short_outage_is_retried(server, api):
    server.fail_next = 2
    assert len(api.tools()) == 4
    assert len(server.calls) == 3


def test_a_long_outage_gives_exit_code_3(server, api, capsys):
    server.fail_next = 5
    assert cert_reminder.main([], api=api, today=TODAY) == 3
    assert "failed after 3 attempts" in capsys.readouterr().err
