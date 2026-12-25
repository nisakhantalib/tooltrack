"""Daily certificate reminder for ToolTrack.

Reads every tool from the REST API and lists the certificates that have expired or fall due within N days,
grouped by base, so each base supervisor knows what to send for recertification. Writes a CSV for the
recertification team and, with --markdown, a short summary (GitHub Actions shows it on the run page).

Exit codes, so a scheduler can raise an alert:
  0  nothing needs attention
  1  certificates expired or due soon (normal planning work)
  2  a tool's certificate has expired while it is out on a rig: a compliance problem to act on today

Example:
  python cert_reminder.py --api https://tooltrack-ashen.vercel.app/tooltrack/api --days 30 --csv due.csv
"""
from __future__ import annotations

import argparse
import csv
import os
import sys
from collections import defaultdict
from datetime import date

from tooltrack_api import ApiError, ToolTrackApi


def due_tools(tools: list[dict], today: date, days: int) -> list[dict]:
    """Tools whose certificate expired or falls due within `days`, most urgent first, with days_left added."""
    out = []
    for t in tools:
        left = (date.fromisoformat(t["certDue"]) - today).days
        if left <= days:
            out.append({**t, "days_left": left})
    return sorted(out, key=lambda t: (t["days_left"], t["serialNo"]))


def expired_on_rig(due: list[dict]) -> list[dict]:
    return [t for t in due if t["days_left"] < 0 and t["status"] == "ON_JOB"]


def describe(days_left: int) -> str:
    if days_left < 0:
        return f"expired {-days_left} day(s) ago"
    return "due today" if days_left == 0 else f"due in {days_left} day(s)"


def write_csv(due: list[dict], path: str) -> None:
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["base", "serial_no", "tool_type", "status", "cert_due", "days_left"])
        for t in due:
            w.writerow([t["baseName"], t["serialNo"], t["toolType"], t["status"], t["certDue"], t["days_left"]])


def summary(due: list[dict], days: int, today: date) -> str:
    lines = [f"## Certificate reminder, {today.isoformat()}", ""]
    if not due:
        return "\n".join(lines + [f"No certificates expired or due in the next {days} days."])
    alarms = expired_on_rig(due)
    if alarms:
        lines += ["**Action today:** certificate expired while on a rig:", ""]
        lines += [f"- {t['serialNo']} at {t.get('location') or 'a rig'} ({describe(t['days_left'])})" for t in alarms] + [""]
    by_base: dict[str, list[dict]] = defaultdict(list)
    for t in due:
        by_base[t["baseName"]].append(t)
    lines += [f"{len(due)} certificate(s) expired or due within {days} days:", "",
              "| Base | Tool | Status | Certificate |", "|---|---|---|---|"]
    for base in sorted(by_base):
        for t in by_base[base]:
            lines.append(f"| {base} | {t['serialNo']} | {t['status'].replace('_', ' ').lower()} | {describe(t['days_left'])} |")
    return "\n".join(lines)


def main(argv: list[str] | None = None, api: ToolTrackApi | None = None, today: date | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--api", default=os.environ.get("TOOLTRACK_API_URL", "http://localhost:8080/tooltrack/api"))
    p.add_argument("--days", type=int, default=30, help="look ahead this many days (default 30)")
    p.add_argument("--csv", help="write the list to this CSV file")
    p.add_argument("--markdown", help="write a Markdown summary to this file (for example $GITHUB_STEP_SUMMARY)")
    a = p.parse_args(argv)
    if a.days < 0 or a.days > 365:
        p.error("--days must be between 0 and 365")

    today = today or date.today()
    try:
        tools = (api or ToolTrackApi(a.api)).tools()
    except ApiError as e:
        print(f"Error: {e}", file=sys.stderr)
        return 3
    due = due_tools(tools, today, a.days)
    text = summary(due, a.days, today)
    print(text)
    if a.csv:
        write_csv(due, a.csv)
    if a.markdown:
        with open(a.markdown, "a", encoding="utf-8") as f:
            f.write(text + "\n")
    if expired_on_rig(due):
        return 2
    return 1 if due else 0


if __name__ == "__main__":
    sys.exit(main())
