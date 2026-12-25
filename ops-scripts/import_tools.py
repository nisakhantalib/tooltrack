"""Bulk import of new tools into ToolTrack from a CSV file, through the REST API.

Typical use: a base receives a batch of new equipment and the supplier's list arrives as a spreadsheet.
Every row is checked first (the same rules as the Java service, so most problems are found before anything is
sent); then the valid rows are created one by one. The API still has the final say (for example a serial number
someone added a minute ago). Rows that fail are written to an error file that can be fixed and imported again.

CSV columns: serialNo, toolType, category, baseCode, certDue (YYYY-MM-DD), lastService (optional, YYYY-MM-DD)

Example:
  TOOLTRACK_API_KEY=... python import_tools.py samples/new_tools.csv --api https://.../tooltrack/api --dry-run
"""
from __future__ import annotations

import argparse
import csv
import os
import re
import sys
from dataclasses import dataclass, field
from datetime import date

from tooltrack_api import ApiError, ToolTrackApi

COLUMNS = ["serialNo", "toolType", "category", "baseCode", "certDue", "lastService"]
SERIAL = re.compile(r"[A-Z]{2,4}-\d{4}")


@dataclass
class RowResult:
    line: int
    row: dict
    errors: list[str] = field(default_factory=list)
    created_id: int | None = None


def parse_date(text: str) -> date | None:
    try:
        return date.fromisoformat(text)
    except ValueError:
        return None


def check_row(row: dict, base_codes: set[str], seen: set[str], existing: set[str], today: date) -> list[str]:
    """Problems with one row, in plain words. An empty list means the row can be sent."""
    errors = []
    serial = row.get("serialNo", "").strip().upper()
    if not SERIAL.fullmatch(serial):
        errors.append(f"serial number '{row.get('serialNo', '')}' must look like WL-1042")
    elif serial in existing:
        errors.append(f"{serial} is already in ToolTrack")
    elif serial in seen:
        errors.append(f"{serial} appears twice in this file")
    for col, limit in (("toolType", 60), ("category", 30)):
        value = row.get(col, "").strip()
        if not value or len(value) > limit:
            errors.append(f"{col} is required ({limit} characters or fewer)")
    if row.get("baseCode", "").strip().upper() not in base_codes:
        errors.append(f"unknown base code '{row.get('baseCode', '')}' (use one of {', '.join(sorted(base_codes))})")
    if parse_date(row.get("certDue", "").strip()) is None:
        errors.append("certDue must be a date like 2027-06-30")
    last = row.get("lastService", "").strip()
    if last:
        d = parse_date(last)
        if d is None:
            errors.append("lastService must be a date like 2026-11-30")
        elif d > today:
            errors.append("lastService can't be in the future")
    return errors


def read_csv(path: str) -> tuple[list[dict], list[str]]:
    with open(path, newline="", encoding="utf-8-sig") as f:  # utf-8-sig: Excel's byte order mark
        reader = csv.DictReader(f)
        missing = [c for c in COLUMNS[:5] if c not in (reader.fieldnames or [])]
        return list(reader), missing


def run(rows: list[dict], api: ToolTrackApi, today: date, dry_run: bool, actor: str) -> list[RowResult]:
    base_codes = {b["code"] for b in api.bases()}
    existing = {t["serialNo"] for t in api.tools()}
    seen: set[str] = set()
    results = []
    for i, row in enumerate(rows, start=2):  # line 1 is the header
        r = RowResult(i, row, check_row(row, base_codes, seen, existing, today))
        seen.add(row.get("serialNo", "").strip().upper())
        if not r.errors and not dry_run:
            body = {c: row.get(c, "").strip() for c in COLUMNS}
            body["serialNo"] = body["serialNo"].upper()
            body["baseCode"] = body["baseCode"].upper()
            body["actor"] = actor
            resp = api.create_tool(body)
            if resp.ok:
                r.created_id = resp.data["id"]
            else:
                fields = (resp.data or {}).get("fields") or {}
                r.errors.append("; ".join(fields.values()) or (resp.data or {}).get("error", f"HTTP {resp.status}"))
        results.append(r)
    return results


def write_errors(results: list[RowResult], path: str) -> None:
    with open(path, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(["line"] + COLUMNS + ["problem"])
        for r in results:
            if r.errors:
                w.writerow([r.line] + [r.row.get(c, "") for c in COLUMNS] + [" | ".join(r.errors)])


def main(argv: list[str] | None = None, api: ToolTrackApi | None = None, today: date | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("csv_file")
    p.add_argument("--api", default=os.environ.get("TOOLTRACK_API_URL", "http://localhost:8080/tooltrack/api"))
    p.add_argument("--dry-run", action="store_true", help="check every row but create nothing")
    p.add_argument("--errors", default="import_errors.csv", help="where to write rows that failed")
    p.add_argument("--actor", default="Bulk import", help="name written to each tool's history")
    a = p.parse_args(argv)

    rows, missing = read_csv(a.csv_file)
    if missing:
        print(f"Error: the CSV is missing column(s): {', '.join(missing)}", file=sys.stderr)
        return 2
    try:
        results = run(rows, api or ToolTrackApi(a.api, os.environ.get("TOOLTRACK_API_KEY", "")), today or date.today(),
                      a.dry_run, a.actor)
    except ApiError as e:
        print(f"Error: {e}", file=sys.stderr)
        return 3
    failed = [r for r in results if r.errors]
    for r in results:
        serial = r.row.get("serialNo", "")
        if r.errors:
            print(f"line {r.line} {serial}: NOT imported - {' | '.join(r.errors)}")
        else:
            print(f"line {r.line} {serial}: {'OK (dry run)' if a.dry_run else 'created, id ' + str(r.created_id)}")
    print(f"\n{len(results) - len(failed)} of {len(results)} row(s) {'valid' if a.dry_run else 'imported'}.")
    if failed:
        write_errors(results, a.errors)
        print(f"Rows to fix are in {a.errors}.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
