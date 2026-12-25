from datetime import date
from pathlib import Path

import import_tools

TODAY = date(2026, 12, 25)
SAMPLE = Path(__file__).resolve().parents[1] / "samples" / "new_tools.csv"


def test_the_sample_file_imports_three_rows_and_reports_the_rest(api, server, tmp_path, capsys):
    errors = tmp_path / "errors.csv"
    code = import_tools.main([str(SAMPLE), "--errors", str(errors), "--actor", "Nisa test"], api=api, today=TODAY)
    assert code == 1
    created = [c[2] for c in server.calls if c[0] == "POST"]
    assert [c["serialNo"] for c in created] == ["MWD-2260", "MWD-2261", "ESP-5541"]
    assert created[0]["actor"] == "Nisa test"
    assert all(c[3]["X-API-Key"] == "k" for c in server.calls if c[0] == "POST")
    problems = errors.read_text(encoding="utf-8")
    assert "must look like WL-1042" in problems
    assert "unknown base code 'KCH'" in problems
    assert "appears twice in this file" in problems
    assert "certDue must be a date" in problems and "can't be in the future" in problems
    assert "3 of 7 row(s) imported" in capsys.readouterr().out


def test_dry_run_sends_nothing(api, server):
    assert import_tools.main([str(SAMPLE), "--dry-run", "--errors", "/dev/null"], api=api, today=TODAY) == 1
    assert not [c for c in server.calls if c[0] == "POST"]


def test_a_serial_already_in_tooltrack_is_caught_before_sending(api, server):
    row = {"serialNo": "mwd-2215", "toolType": "MWD tool", "category": "Drilling", "baseCode": "LBN", "certDue": "2027-01-01"}
    results = import_tools.run([row], api, TODAY, dry_run=False, actor="x")
    assert results[0].errors == ["MWD-2215 is already in ToolTrack"]


def test_the_api_has_the_final_say(api, server):
    row = {"serialNo": "ESP-5550", "toolType": "Pump", "category": "Artificial lift", "baseCode": "MRI", "certDue": "2027-01-01"}
    # Someone adds ESP-5550 between the script's check and its POST: the check saw the old list, the API sees the new one.
    old_list = list(server.tools)
    server.tools.append({"id": 77, "serialNo": "ESP-5550"})
    api.tools = lambda: old_list
    results = import_tools.run([row], api, TODAY, dry_run=False, actor="x")
    assert "already in the register" in results[0].errors[0]


def test_missing_columns_stop_the_import(tmp_path, api, capsys):
    bad = tmp_path / "bad.csv"
    bad.write_text("serial,type\nWL-1,Wireline\n", encoding="utf-8")
    assert import_tools.main([str(bad)], api=api, today=TODAY) == 2
    assert "missing column" in capsys.readouterr().err


def test_writing_without_a_key_is_refused(server):
    from tooltrack_api import ApiError, ToolTrackApi
    import pytest
    with pytest.raises(ApiError, match="TOOLTRACK_API_KEY"):
        ToolTrackApi("http://test/tooltrack/api", transport=server).create_tool({})
