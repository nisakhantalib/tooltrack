# ToolTrack runbook

For whoever deploys or supports the app. The live demo runs on Vercel (Docker container) with a Neon PostgreSQL database.

## Environment variables

| Variable | Needed | What it is |
|---|---|---|
| `DATABASE_URL` | Live demo | `postgres://user:password@host/db` (Vercel's Neon integration adds it). `DATABASE_URL_UNPOOLED` is used first if present. |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Instead of the above | JDBC address for MySQL/MariaDB, or H2 (the image's default, demo only). |
| `SESSION_SECRET` | Yes, when more than one copy runs | At least 32 random characters. Signs the sign-in cookie; the PHP module uses it to read the same cookie. Every copy must have the same value, or sign-ins fail at random. Changing it signs everyone out. |
| `API_KEY` | Yes | Key for writes through the REST API (`X-API-Key`). The PHP planner and the Python import use it. |
| `DEMO_RESET` | Demo only | `daily`: reload the sample data once a day (PostgreSQL). |
| `DB_POOL_SIZE` | No | Connections per copy (default 5). Keep copies × pool size under the database's limit. |
| `TZ` | No | `Asia/Kuala_Lumpur` in the image, so "today" matches Malaysia. |

If `SESSION_SECRET` is missing, the container derives it from `DATABASE_URL` (the same in every copy, and secret because it holds the database password); without either, it makes a random one, which is only right for a single copy. If `API_KEY` is missing, each container makes a random one: the PHP planner still works, because it calls the Java app inside the same container, but outside callers such as the Python import can't write until `API_KEY` is set. The live demo currently relies on these fallbacks; setting both values in Vercel → Settings → Environment Variables is the better production set-up.

## Deploy

1. Push to `main`. GitHub Actions runs the Java tests (H2 and MySQL 8), PHP and Python tests and the container smoke test.
2. Vercel builds the root `Dockerfile` and starts the new version; the old one keeps serving until the new one answers.
3. Check: `GET /tooltrack/health` returns `{"status":"UP","database":"UP"}`, then sign in as `viewer` and open the dashboard.

Schema change on the demo: edit `database/schema.sql` or `seed.sql` and raise `DemoData.DATA_VERSION`; the first copy to start reloads the data (an advisory lock stops two copies doing it at once).

## Roll back

Vercel → project → Deployments → the last good one → Promote to Production. The database is the same for every version, so roll back only to a version with the same `DATA_VERSION`, or the reload runs again.

## Common problems

| Symptom | Likely cause | What to do |
|---|---|---|
| Signed out after every click | Copies have different `SESSION_SECRET` | Set one value for all environments and redeploy |
| `/health` returns 503 | Database unreachable or out of connections | Check Neon's status page and connection count; lower `DB_POOL_SIZE` |
| "Account locked" | 5 wrong passwords | A supervisor opens Team & sign-ins and presses Unlock, or wait 15 minutes |
| PHP planner says the API key is not set | `API_KEY` missing in the container | Set it and redeploy |
| Daily reminder workflow fails | The live demo didn't answer after 3 tries | Open `/tooltrack/health`; rerun the workflow from the Actions tab |
| Data looks out of date by a day | `TZ` not set | Keep `TZ=Asia/Kuala_Lumpur` |

## Logs

Vercel → project → Logs. Tomcat's log shows the database address (without the password) at start-up, `Demo data reloaded in PostgreSQL` once a day, and warnings if a secret is missing. Sign-in attempts are in the `sign_in_log` table and on the Team & sign-ins page.
