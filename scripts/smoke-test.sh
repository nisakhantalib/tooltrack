#!/usr/bin/env bash
# End-to-end smoke test against a running ToolTrack (fresh sample data, MySQL or H2 demo mode).
# Usage: BASE=http://localhost:8080/tooltrack API_KEY=dev-key ./scripts/smoke-test.sh   (Git Bash works on Windows)
set -u
BASE=${BASE:-http://localhost:8080/tooltrack}
KEY=${API_KEY:-dev-key}
JAR=$(mktemp)
pass=0; fail=0
check() { # name expected actual
  if [ "$2" == "$3" ]; then echo "PASS  $1"; pass=$((pass+1)); else echo "FAIL  $1 (expected $2, got $3)"; fail=$((fail+1)); fi
}
code() { curl -s -o /dev/null -w "%{http_code}" "$@"; }
json() { curl -s -X "$1" -H "X-API-Key: $KEY" -H 'Content-Type: application/json' -d "$3" -w "\n%{http_code}" "$BASE$2"; }
first_id() { grep -o '"id":[0-9]*' | head -1 | cut -d: -f2; }
tool_id() { curl -s "$BASE/api/tools?q=$1" | first_id; }
NEXT_WEEK=$(date -d '+7 days' +%F 2>/dev/null || date -v+7d +%F)

check "GET /api/tools is 200"                        200 "$(code "$BASE/api/tools")"
check "GET /api/tools?status=BROKEN is 400"          400 "$(code "$BASE/api/tools?status=BROKEN")"
check "GET /api/tools/99999 is 404"                  404 "$(code "$BASE/api/tools/99999")"
check "GET /api/summary is 200"                      200 "$(code "$BASE/api/summary")"
check "POST without API key is 401"                  401 "$(code -X POST -H 'Content-Type: application/json' -d '{}' "$BASE/api/work-orders")"

EXPIRED=$(tool_id MWD-2215)
check "Dispatch of a tool with an expired certificate is 409" 409 "$(json POST /api/tools/$EXPIRED/dispatch '{"rig":"Rig Kenari-A"}' | tail -1)"

R=$(json POST /api/work-orders "{\"toolId\":$EXPIRED,\"type\":\"CERTIFICATION\",\"title\":\"Smoke test recertification\",\"priority\":\"HIGH\",\"assignee\":\"Kumar Selvam\",\"dueDate\":\"$NEXT_WEEK\"}")
check "Certification work order is 201" 201 "$(echo "$R" | tail -1)"
WO=$(echo "$R" | head -1 | first_id)
check "OPEN -> DONE is 409 (work must start first)" 409 "$(json PATCH /api/work-orders/$WO/status '{"status":"DONE"}' | tail -1)"
check "OPEN -> IN_PROGRESS is 200" 200 "$(json PATCH /api/work-orders/$WO/status '{"status":"IN_PROGRESS"}' | tail -1)"
check "IN_PROGRESS -> DONE is 200"  200 "$(json PATCH /api/work-orders/$WO/status '{"status":"DONE"}' | tail -1)"
check "Recertified tool can now be dispatched" 200 "$(json POST /api/tools/$EXPIRED/dispatch '{"rig":"Rig Kenari-A"}' | tail -1)"
check "Returning it opens a post-job inspection" 1 "$(json POST /api/tools/$EXPIRED/return '{}' | head -1 | grep -c '"type":"POST_JOB_INSPECTION"')"

check "Readiness report is a PDF" "%PDF" "$(curl -s "$BASE/reports/readiness.pdf" | head -c 4)"
check "Transfer note is a PDF"    "%PDF" "$(curl -s "$BASE/transfers/note.pdf?id=1" | head -c 4)"

check "Dashboard page is 200" 200 "$(code -c "$JAR" -b "$JAR" "$BASE/")"
FORM=$(curl -s -c "$JAR" -b "$JAR" "$BASE/work-orders/new")
CSRF=$(echo "$FORM" | grep -o 'name="_csrf" value="[^"]*"' | head -1 | sed 's/.*value="//; s/"$//')
check "Form POST without CSRF token is 403" 403 "$(code -c "$JAR" -b "$JAR" -d "title=x" "$BASE/work-orders/new")"
check "Form POST with blank fields is 400"  400 "$(code -c "$JAR" -b "$JAR" --data-urlencode "_csrf=$CSRF" -d "toolId=&title=" "$BASE/work-orders/new")"
FREE=$(tool_id MTR-3105)
XSS=$(curl -s -c "$JAR" -b "$JAR" --data-urlencode "_csrf=$CSRF" --data-urlencode "title=<script>alert(1)</script>" \
  -d "toolId=$FREE&type=REPAIR&priority=LOW&assignee=Aiman+Hakim&dueDate=$NEXT_WEEK" -L "$BASE/work-orders/new")
check "Script in a title is shown as text, not run" 1 "$(echo "$XSS" | grep -c '&lt;script&gt;alert(1)&lt;/script&gt;')"
check "Security headers are set" 1 "$(curl -sI "$BASE/" | grep -ci '^x-frame-options: DENY')"

rm -f "$JAR"
echo "----"; echo "$pass passed, $fail failed"
[ "$fail" -eq 0 ]
