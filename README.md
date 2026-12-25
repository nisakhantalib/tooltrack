# ToolTrack: oilfield tool readiness tracker

[![CI](https://github.com/nisakhantalib/tooltrack/actions/workflows/ci.yml/badge.svg)](https://github.com/nisakhantalib/tooltrack/actions/workflows/ci.yml)

**Live demo: <https://tooltrack-ashen.vercel.app>** — sign in as `farah` (supervisor), `aiman` (technician) or `viewer` (read-only); every demo password is `demo1234`. The data resets every day.

A full-stack web app for an oilfield services company that keeps serialised downhole tools (MWD tools, mud motors, drilling jars, wireline tools, pumps) moving between supply bases and rigs. It answers one question for the operations team: **which tools can go to a rig today, and what is stopping the rest?**

- **Java (Spring Framework 6 on Apache Tomcat 10.1):** Spring MVC with JSP/JSTL server-side templates (no JavaScript on the main pages), a REST API, JdbcTemplate, JasperReports PDFs, sign-in with three roles, a supervisor approval step and an audit log.
- **PHP 8 module:** certificate-expiry analytics with a D3.js chart, and a recertification planner that creates work orders through the Java REST API. It reads the Java app's signed sign-in cookie, so one sign-in covers both.
- **Python scripts:** a daily certificate reminder (run every morning by GitHub Actions against the live demo) and a validated CSV bulk import of new tools through the API.
- **Databases:** MySQL 8 / MariaDB, PostgreSQL (Neon, for the live demo) and H2 for fast tests. The same JUnit tests run on H2 and on a real MySQL 8 in CI.
- **Tests:** 93 JUnit, 21 PHPUnit and 12 pytest tests, plus a 28-step end-to-end smoke test against the Docker image. GitHub Actions runs all of them on every push.

Personal portfolio project. Every tool, base, rig, serial number and person in the sample data is fictional.

![Fleet readiness dashboard](docs/screenshots/1-dashboard.png)

## The problem it models

Serialised tools can only go offshore with a valid inspection certificate. They come back needing an inspection, move between bases, and wait in maintenance. ToolTrack enforces those rules in one service layer used by both the pages and the API:

| Rule | Where it is enforced |
|---|---|
| A tool with an expired certificate can't be sent to a rig | `ToolService.dispatch` (409 in the API, a red box on the page) |
| A tool coming back from a rig goes into maintenance and gets a post-job inspection work order, due in 3 days | `ToolService.returnFromJob` |
| Work orders move Open → In progress → Done (or Cancelled); Open → Done is refused | `WorkOrderStatus.nextAllowed` |
| Finishing a certification renews the certificate for 12 months, and **only a base supervisor can sign it off** | `WorkOrderService.changeStatus`, `needsSupervisor` |
| When the last open work order closes, the tool is available again | `WorkOrderService.changeStatus` |
| A transfer is requested, **approved by a supervisor who didn't request it** (separation of duties), shipped, then received | `ToolService.approve`, `TransferStatus` |
| Only supervisors can cancel a transfer or a work order; viewers can't change anything | `@Allowed` + `AuthInterceptor`, and the services |
| Every change is written to the history with the signed-in person's name, in the same transaction | `EventDao`, Activity log page |
| Five wrong passwords lock an account for 15 minutes; every sign-in attempt is logged | `AuthService.signIn` |

## Roles

| Role | Can do | Demo account |
|---|---|---|
| Technician | Send tools out, log returns, raise and work on work orders, request and ship transfers | `aiman`, `kumar`, `siti` |
| Base supervisor | Everything above, plus approve transfers, cancel, sign off certifications, unlock accounts, see the sign-in log, plan recertifications in the PHP module | `farah`, `jonathan` |
| Viewer | Read everything, download PDFs and the CSV export; every change button is hidden and the server refuses changes (403) | `viewer` |

Try it: sign in as `jonathan` and open TRF-00007 — he requested it, so the page tells him another supervisor has to approve. Sign in as `farah` and approve it, then as `aiman` and ship it.

## What it does

| Page or feature | Where |
|---|---|
| Fleet readiness dashboard: % ready, counts by status, tools per base, items needing attention, recent activity | Java, `/` |
| Tool list with filters and certificate flags; tool page with actions and history | Java, `/tools` |
| Transfers: request → supervisor approval → shipped → received, late shipments flagged | Java, `/transfers` |
| Work orders with paging, a validated form and the workflow | Java, `/work-orders` |
| **Activity log** across all tools, filtered by person, type and dates, with a **CSV export** (safe to open in Excel) | Java, `/activity` |
| **Team and sign-ins** (supervisors): accounts, locked accounts with an Unlock button, the last 40 sign-in attempts with IP addresses | Java, `/team` |
| Transfer note PDF and fleet readiness report PDF, built with JasperReports | Java, `/transfers/note.pdf`, `/reports/readiness.pdf` |
| REST API (JSON) for other systems, and `/health` for monitoring | Java, `/api/*`, `/health` |
| Certificate expiry analytics (D3.js) and a printable list | PHP, `index.php`, `report.php` |
| **Recertification planner** (supervisors): tick the tools due within 45 days, choose a technician and date, and it opens one certification work order per tool through the API | PHP, `plan.php` |
| **Daily certificate reminder**: CSV and summary per base; exit code 2 if a certificate expired while the tool is on a rig | Python, `ops-scripts/cert_reminder.py` |
| **Bulk import** of new tools from a supplier's CSV, checked row by row before sending, with an error file to fix and re-import | Python, `ops-scripts/import_tools.py` |

| | |
|---|---|
| ![Tool with an expired certificate](docs/screenshots/2-tool-expired.png) | ![Transfer between bases](docs/screenshots/3-transfer.png) |
| ![Work orders](docs/screenshots/4-work-orders.png) | ![PHP certificate analytics](docs/screenshots/5-analytics.png) |
| ![Transfer note PDF](docs/screenshots/6-transfer-note-pdf.png) | ![Readiness report PDF](docs/screenshots/7-readiness-report-pdf.png) |

## Architecture

```
Browser ──HTML forms──▶ Caddy ─┬─▶ Tomcat 10.1 ─▶ Spring DispatcherServlet
                               │     AuthInterceptor (signed TT_AUTH cookie, role check) · CsrfInterceptor · ApiKeyInterceptor
                               │       ├─ page controllers ─▶ JSP + JSTL          ├─ ApiController (/api/*) ─▶ JSON
                               │       ToolService · WorkOrderService · AuthService · ReportService (JasperReports)
                               │       DAOs (JdbcTemplate, HikariCP) ─▶ PostgreSQL (Neon) · MySQL 8 · H2
                               │
                               └─▶ PHP 8 (php-reports) ── reads TT_AUTH with the shared secret
                                       ├─ GET  /api/tools, /api/work-orders  ─▶ analytics, D3.js chart
                                       └─ POST /api/work-orders (X-API-Key)  ─▶ recertification planner

Python (ops-scripts) ── GET /api/tools ─▶ daily reminder CSV      ── POST /api/tools (X-API-Key) ─▶ bulk import
```

The app runs as several copies on Vercel, so nothing is kept in server memory between requests: the sign-in, the CSRF token and the one-time messages are signed or random cookies, and the data is in a shared PostgreSQL database.

| Package | Job |
|---|---|
| `config` | Spring set up in Java code: data source from environment variables (HikariCP pool), JSP views, interceptors, the daily demo reset |
| `model` | `Tool` (with the readiness check), `Transfer`, `WorkOrder`, `ToolEvent`, `AppUser`, `Role`, and the status enums with their allowed moves |
| `dao` | SQL only, with `JdbcTemplate`. Every value is a `?` parameter |
| `service` | Validation and rules. Every change that touches more than one table runs in one `@Transactional` method |
| `security` | PBKDF2 password hashing, the HMAC-signed sign-in cookie, `CurrentUser`, `@Allowed` |
| `web` | Controllers, sign-in/role, CSRF and API-key interceptors, JSON error handler, security headers, SVG charts, CSV export |

## Run it

### Quick demo on Windows (no database needed)

With JDK 17+, and the `tools` folder holding Maven 3.9, Tomcat 10.1 and PHP 8, double-click **`run-demo.bat`**. It runs all JUnit tests, builds the WAR and starts the Java app at <http://127.0.0.1:8081/tooltrack/> and the PHP module at <http://127.0.0.1:8092/>. Demo mode uses an in-memory H2 database loaded with the sample data.

### With MySQL

```sql
CREATE DATABASE tooltrack CHARACTER SET utf8mb4;
CREATE USER 'tooltrack'@'localhost' IDENTIFIED BY 'choose-a-password';
GRANT ALL ON tooltrack.* TO 'tooltrack'@'localhost';
```

```
mysql -u tooltrack -p tooltrack < database/schema.sql
mysql -u tooltrack -p tooltrack < database/seed.sql
cd java-app && mvn package
```

Set the environment for Tomcat (for example in `bin\setenv.bat`), copy `java-app/target/tooltrack.war` to `webapps` and start it:

```bat
set DB_URL=jdbc:mysql://localhost:3306/tooltrack
set DB_USER=tooltrack
set DB_PASSWORD=choose-a-password
set API_KEY=choose-a-long-random-key
set SESSION_SECRET=at-least-32-random-characters
set ANALYTICS_URL=http://localhost:8090/
```

The PHP module needs the same `API_KEY` and `SESSION_SECRET`, plus `TOOLTRACK_API_URL=http://localhost:8080/tooltrack/api`; start it with `php -S localhost:8090 -t php-reports/public`.

### Docker (used for the online demo)

```
docker build -t tooltrack .
docker run -p 10000:10000 -e API_KEY=choose-a-key -e SESSION_SECRET=at-least-32-random-characters tooltrack
```

One container runs Tomcat, PHP and Caddy on one port. With `DATABASE_URL` (a `postgres://` address, as Neon provides) it uses PostgreSQL; with `DEMO_RESET=daily` it reloads the sample data once a day. See [docs/runbook.md](docs/runbook.md) for deployment and operations.

### Python scripts

```
cd ops-scripts
python cert_reminder.py --api https://tooltrack-ashen.vercel.app/tooltrack/api --days 30 --csv due.csv
TOOLTRACK_API_KEY=... python import_tools.py samples/new_tools.csv --api http://localhost:8080/tooltrack/api --dry-run
```

Standard library only; `pip install -r requirements-dev.txt` for the tests.

## REST API

Reads are open. Writes need the `X-API-Key` header; a caller with the key is a trusted system that acts with supervisor rights, and the `actor` it sends is written to the history.

Reads are open. Writes (POST, PATCH) need the header `X-API-Key`.

| Method and path | Result |
|---|---|
| `GET /api/tools?status=AVAILABLE&base=1&category=Drilling&q=MWD` | 200, tools with `certDaysLeft`, `ready`, `openWorkOrders` |
| `GET /api/tools/{id}` · `GET /api/tools/{id}/history` | 200, or 404 |
| `POST /api/tools/{id}/dispatch` `{"rig":"Rig Kenari-A"}` | 200; 409 if the certificate has expired, work is open or a transfer is pending |
| `POST /api/tools/{id}/return` | 200, the post-job inspection work order that was opened |
| `POST /api/tools` `{"serialNo","toolType","category","baseCode","certDue","lastService"}` | 201 with `Location`; 400 with one message per bad field (used by the bulk import) |
| `POST /api/transfers` · `POST /api/transfers/{id}/approve\|ship\|receive\|cancel` | 201 with `Location`; 400 with one message per bad field; 409 for a move the workflow doesn't allow |
| `GET /api/work-orders?status=OPEN&page=1` | 200, one page of results with totals |
| `POST /api/work-orders` · `PATCH /api/work-orders/{id}/status` | 201 · 200; 400, 401, 404, 409 as above |
| `GET /api/summary` | 200, the dashboard figures |
| `GET /health` (no sign-in) | 200 `{"status":"UP","database":"UP"}`, or 503 if the database can't be reached |

Example error (409):

```json
{"error":"MWD-2215 can't go to a rig: its certificate expired on 2026-12-21"}
```

## Tests

| Suite | Command | What it checks |
|---|---|---|
| JUnit model and security tests (16) | `mvn test` | Workflow moves, readiness check, PBKDF2 hashing, signed-cookie tampering and expiry, Postgres address parsing, and one fixed token that the PHP tests also check |
| JUnit service tests (42) | `mvn test` | The real services and DAOs on a database loaded with `schema.sql` and `seed.sql`: dispatch rules, approvals and separation of duties, supervisor sign-off, sign-in lockout, bulk tool creation, the activity log, PDFs |
| Spring MockMvc tests (35) | `mvn test` | Pages and API through the full Spring MVC stack: sign-in redirect and cookie, 401/403 per role, role taken from the database not the cookie, CSRF, CSV injection, 201/400/404/409 |
| Same JUnit tests on MySQL 8 | `TEST_DB_URL=jdbc:mysql://... mvn test` | Runs in CI against a MySQL 8 service, so the SQL is checked on a real MySQL, not only H2 |
| PHPUnit (21) | `composer install && composer test` | Expiry buckets, the planner's choice of tools and form checks, API posts with the key, reading every page, the shared cookie format, HTML escaping |
| pytest (12) | `python -m pytest ops-scripts/tests` | Reminder exit codes and CSV, retries on an outage, import validation of every bad-row kind, dry run, the API having the final say |
| Smoke test (28) | `BASE=http://localhost:8080/tooltrack API_KEY=... bash scripts/smoke-test.sh` | The running container end to end: a full recertify → dispatch → return cycle, sign-in, role refusals, approval rule, PDFs, CSV, CSRF, XSS escaping, security headers |

Requirements and the tests that cover each one: [docs/requirements.md](docs/requirements.md).

## Security

- **Sign-in:** passwords stored only as PBKDF2-HMAC-SHA256 hashes (600,000 iterations, random salt). Same message for an unknown user and a wrong password. Five wrong passwords lock the account for 15 minutes. Every attempt is logged with its IP address.
- **Session:** an HMAC-SHA256-signed cookie (`HttpOnly`, `SameSite=Lax`, `Secure` over HTTPS, 8 hours). The role is re-read from the database on every request, so editing the cookie or deactivating an account takes effect at once.
- **Authorisation:** checked on the server for every request (`@Allowed`), and again in the services for workflow rules; the pages only hide buttons for convenience.
- **SQL injection:** every query uses `PreparedStatement` parameters through `JdbcTemplate`.
- **XSS:** JSP output goes through `<c:out>`, PHP output through `htmlspecialchars`.
- **CSRF:** double-submit cookie token on every form, in Java and in PHP.
- **CSV injection:** exported cells starting with `= + - @` are prefixed so Excel shows them as text.
- **Open redirect:** the login page only returns to paths inside the app.
- **API writes** need `X-API-Key`, compared in constant time. Secrets come from environment variables, never from the code.
- **Headers:** `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`.

## What I'd add next

- Company single sign-on (Microsoft Entra ID / SAML) instead of local passwords, with Spring Security.
- Barcode or RFID scanning of serial numbers when a tool is shipped or received.
- Email or Teams alerts from the daily reminder.
- A SQL Server profile, since the DAOs use standard SQL apart from `LIMIT`.
