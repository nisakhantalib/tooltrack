# ToolTrack: oilfield tool readiness tracker

[![CI](https://github.com/nisakhantalib/tooltrack/actions/workflows/ci.yml/badge.svg)](https://github.com/nisakhantalib/tooltrack/actions/workflows/ci.yml)

A full-stack web app for an oilfield services company that keeps serialised downhole tools (MWD tools, mud motors, drilling jars, wireline tools, pumps) moving between supply bases and rigs. It answers one question for the operations team: **which tools can go to a rig today, and what is stopping the rest?**

- **Java (Spring Framework on Apache Tomcat):** Spring MVC controllers with JSP/JSTL server-side templates (no JavaScript on the main pages), a REST API, Spring JdbcTemplate with MySQL, and PDF documents built with JasperReports.
- **PHP module:** certificate-expiry analytics that reads the Java REST API, with a D3.js chart and a printable list.
- **Tests:** 51 JUnit tests, 12 PHPUnit tests and a 19-step end-to-end smoke test. GitHub Actions runs all three on every push; the smoke test runs against the Docker image.

Personal portfolio project. Every tool, base, rig, serial number and person in the sample data is fictional.

![Fleet readiness dashboard](docs/screenshots/1-dashboard.png)

## The problem it models

A tool can only go to a rig when it is at a base, its inspection or load-test certificate is valid, it has no open maintenance work, and it isn't waiting to be shipped elsewhere. In practice that information sits in different places (a certificate list, a maintenance log, transfer emails), so a tool with an expired certificate can be sent out by mistake, or a good tool sits idle because nobody knows it is ready.

ToolTrack keeps the tool, its certificate, its work orders and its transfers in one place and applies those rules in code:

| Rule | Where it is enforced |
|---|---|
| A tool with an expired certificate can't be sent to a rig | `ToolService.dispatch` (409 in the API, a red box on the page) |
| A tool coming back from a rig goes into maintenance and gets a post-job inspection work order, due in 3 days | `ToolService.returnFromJob` |
| Work orders move Open → In progress → Done (or Cancelled); Open → Done is refused | `WorkOrderStatus.nextAllowed` |
| Finishing a certification work order renews the certificate for 12 months | `WorkOrderService.changeStatus` |
| When the last open work order closes, the tool is available again | `WorkOrderService.changeStatus` |
| Only available tools can be transferred; a shipped transfer can only be received | `ToolService.requestTransfer`, `TransferStatus` |
| Every change is written to the tool's history with who did it | `EventDao`, shown on each tool's page |

## What it does

| Page or feature | Where |
|---|---|
| Fleet readiness: % of tools ready, counts by status, tools per base (stacked bars), items needing attention, maintenance completed per month, recent activity | Java, `/` |
| Tool list with filters (status, base, category, search) and certificate flags | Java, `/tools` |
| Tool page: send to a rig, return, transfer, raise a work order, history timeline | Java, `/tools/view?id=…` |
| Transfers between bases: request → shipped → received, late shipments flagged | Java, `/transfers` |
| Work orders with paging, a validated form (errors shown next to each field) and the workflow | Java, `/work-orders` |
| **Transfer note PDF** (route, tool, sign-off boxes) and **fleet readiness report PDF** (grouped by base), built with JasperReports | Java, `/transfers/note.pdf`, `/reports/readiness.pdf` |
| REST API (JSON) for other systems | Java, `/api/*` |
| Certificate expiry analytics: expiry buckets, certificates due per month (D3.js), status per base | PHP, `index.php` |
| Printable certificate expiry list for the next 30, 60, 90 or 180 days | PHP, `report.php` |

| | |
|---|---|
| ![Tool with an expired certificate](docs/screenshots/2-tool-expired.png) | ![Transfer between bases](docs/screenshots/3-transfer.png) |
| ![Work orders](docs/screenshots/4-work-orders.png) | ![PHP certificate analytics](docs/screenshots/5-analytics.png) |
| ![Transfer note PDF](docs/screenshots/6-transfer-note-pdf.png) | ![Readiness report PDF](docs/screenshots/7-readiness-report-pdf.png) |

## Architecture

```
Browser ──HTML forms──▶ Tomcat 10.1 ─▶ Spring DispatcherServlet
                                          ├─ Dashboard / Tool / Transfer / WorkOrder / Report controllers ─▶ JSP + JSTL
other systems ──JSON──▶                   └─ ApiController (/api/*) ─▶ JSON (Jackson)
                                                  │
                              ToolService · WorkOrderService · DashboardService · ReportService (JasperReports)
                                                  │   ← the rules above live here, used by pages and API alike
                              BaseDao · ToolDao · TransferDao · WorkOrderDao · EventDao (JdbcTemplate)
                                                  │
                                         MySQL 8 (or H2 in demo mode)

Browser ──▶ PHP 8 (php-reports) ──HTTP GET /api/tools──▶ Java REST API
                 │
       CertificateReport (buckets, due per month, due list) ─▶ HTML + D3.js chart
```

| Package | Job |
|---|---|
| `config` | Spring set up in Java code: `AppConfig` (data source from environment variables, JdbcTemplate, transactions), `WebConfig` (JSP views, JSON, interceptors), `WebAppInitializer` (starts Spring in Tomcat), `DemoData` (loads the sample data into H2 for the online demo) |
| `model` | `Tool` (with the readiness check), `Transfer`, `WorkOrder`, `ToolEvent`, `Base`, and the status enums with their allowed moves |
| `dao` | SQL only, with `JdbcTemplate`. Every value is a `?` parameter |
| `service` | Validation and rules. Every change that touches more than one table runs in one `@Transactional` method |
| `web` | Controllers, JSON error handler, API-key and CSRF interceptors, security headers filter, server-side SVG charts |

Database tables: `base`, `tool`, `transfer`, `work_order`, `tool_event` (see `database/schema.sql`). Sample data uses dates relative to today (`DATE_ADD(CURDATE(), INTERVAL n DAY)`), so there are always certificates about to expire when you try it.

## Run it

### Quick demo on Windows (no database needed)

With JDK 17+, and the `tools` folder holding Maven 3.9, Tomcat 10.1 and PHP 8, double-click **`run-demo.bat`**. It runs all JUnit tests, builds the WAR and starts:

- Java app: <http://127.0.0.1:8081/tooltrack/>
- PHP analytics: <http://127.0.0.1:8092/>

Demo mode uses an in-memory H2 database (MySQL mode) loaded with the sample data, so every restart starts fresh.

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

Set the environment for Tomcat (for example in `bin\setenv.bat`), copy `java-app/target/tooltrack.war` to Tomcat's `webapps` and start it:

```bat
set DB_URL=jdbc:mysql://localhost:3306/tooltrack
set DB_USER=tooltrack
set DB_PASSWORD=choose-a-password
set API_KEY=choose-a-long-random-key
set ANALYTICS_URL=http://localhost:8090/
```

PHP module:

```
cd php-reports
set TOOLTRACK_API_URL=http://localhost:8080/tooltrack/api
php -S localhost:8090 -t public
```

### Docker (used for the online demo)

```
docker build -t tooltrack .
docker run -p 10000:10000 -e API_KEY=choose-a-key tooltrack
```

One container runs Tomcat, PHP and Caddy; Caddy serves `/tooltrack/` from Tomcat and `/analytics/` from PHP on a single port.

## REST API

Reads are open. Writes (POST, PATCH) need the header `X-API-Key`.

| Method and path | Result |
|---|---|
| `GET /api/tools?status=AVAILABLE&base=1&category=Drilling&q=MWD` | 200, tools with `certDaysLeft`, `ready`, `openWorkOrders` |
| `GET /api/tools/{id}` · `GET /api/tools/{id}/history` | 200, or 404 |
| `POST /api/tools/{id}/dispatch` `{"rig":"Rig Kenari-A"}` | 200; 409 if the certificate has expired, work is open or a transfer is pending |
| `POST /api/tools/{id}/return` | 200, the post-job inspection work order that was opened |
| `POST /api/transfers` · `POST /api/transfers/{id}/ship\|receive\|cancel` | 201 with `Location`; 400 with one message per bad field; 409 for a move the workflow doesn't allow |
| `GET /api/work-orders?status=OPEN&page=1` | 200, one page of results with totals |
| `POST /api/work-orders` · `PATCH /api/work-orders/{id}/status` | 201 · 200; 400, 401, 404, 409 as above |
| `GET /api/summary` | 200, the dashboard figures |

Example error (409):

```json
{"error":"MWD-2215 can't go to a rig: its certificate expired on 2026-12-21"}
```

## Tests

| Suite | Command | What it checks |
|---|---|---|
| JUnit model tests (6) | `mvn test` | Workflow moves, certificate day counting, the readiness check |
| JUnit service tests (26) | `mvn test` | The real services and DAOs on H2 loaded with `schema.sql` and `seed.sql`: dispatch rules, return creates an inspection, transfer lifecycle, certification renews the certificate, tool released when the last work order closes, validation, dashboard counts, PDFs start with `%PDF` |
| Spring MockMvc tests (19) | `mvn test` | API and pages through the full Spring MVC stack: 201 + Location, 400, 401, 404, 409, CSRF 403, Post/Redirect/Get, PDF downloads |
| PHPUnit (12) | `composer install && composer test` | Expiry buckets and edges, due per month, due list grouping and sorting, API client errors, HTML escaping |
| Smoke test (19) | `BASE=http://localhost:8080/tooltrack API_KEY=... bash scripts/smoke-test.sh` | The running app end to end, including a full recertify → dispatch → return cycle, both PDFs, CSRF, XSS escaping and security headers |

## Security

- **SQL injection:** every query uses `PreparedStatement` parameters through `JdbcTemplate`.
- **XSS:** JSP output goes through `<c:out>` and PHP output through `htmlspecialchars`; the charts escape their labels.
- **CSRF:** a random token per session; a form POST without it gets 403.
- **API writes** need `X-API-Key`, compared in constant time.
- **Headers:** `Content-Security-Policy`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`; the session cookie is `HttpOnly`.
- **Secrets** come from environment variables, never from the code.

## What I'd add next

- Sign-in and roles with Spring Security (coordinator, technician, base manager), replacing the hand-written CSRF check.
- A connection pool (HikariCP) instead of `DriverManagerDataSource`.
- Barcode or RFID scanning of serial numbers when a tool is shipped or received.
- Email alerts 30 days before a certificate expires.
