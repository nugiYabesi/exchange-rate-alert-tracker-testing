# Exchange Rate Alert Tracker — Final Examination Project

| | |
|---|---|
| **Student** | IYUKURI NUGI YABESI |
| **Student ID** | 27327 |
| **Course** | INSY 8322 Web Technology and Internet (AUCA) |
| **Deliverable** | Final Examination — Software Testing Report and Test Evidence |
| **Tested build** | `0.0.1-SNAPSHOT` (branch `main`, commit `3c5d102`) |

A full-stack Exchange Rate Alert Tracker built with **Spring Boot 3.2 (Java 17)**, **MongoDB**, and a **React + Vite** frontend. The application is covered by a complete software testing programme: unit, functional, administrative functional, security, integration, end-to-end system tests, coverage measurement, and regression testing.

- **Testing report (PDF):** [`Yabesi_27327_Software_Testing_Report_.pdf`](Yabesi_27327_Software_Testing_Report_.pdf)
- **Testing plan:** [`Testing Plan - Exchange Rate Alert Tracker - revised.md`](Testing%20Plan%20-%20Exchange%20Rate%20Alert%20Tracker%20-%20revised.md)
- **Evidence (screenshots and logs):** [`evidence/`](evidence)
- **Postman collection:** [`exchange-rate-alert-tracker-midterm.postman_collection.json`](exchange-rate-alert-tracker-midterm.postman_collection.json)

---

## 1. Project overview

The system lets subscribers register and sign in, track exchange rates for active currency pairs, create threshold alerts (`ABOVE` / `BELOW`), and receive email or SMS notifications when a rate crosses the target. Analysts, desks, currencies, alerts, and notification requests are stored as MongoDB documents. Administrators manage currency pairs.

Key capabilities:

- Session-based authentication with `USER` and `ADMIN` roles, profile updates, and password reset via OTP email.
- Currency-pair administration (create, deactivate, validate; active pairs seeded idempotently on startup).
- Rate alerts with ownership isolation, lifecycle states (`ACTIVE`, `PAUSED`, `TRIGGERED`, `NOTIFIED`), duplicate detection, expiry, and full CRUD.
- Scheduled exchange-rate polling for pairs with at least one active alert, persisted rate history, and the Rates view.
- Scheduled alert evaluation with strict threshold semantics (`>` for `ABOVE`, `<` for `BELOW`, equality never triggers).
- Notification dispatcher with email (SMTP) and SMS (Twilio) adapters, recorded delivery attempts, retry with exponential backoff, and user-scoped notification history.
- Dashboard summary, reporting endpoints, paging, and search/filter queries.

### Architecture

```
React + Vite (port 5173)
        │  /api proxy
        ▼
Spring Boot REST API (port 8081)
   ├── Controllers → Services → Spring Data MongoDB repositories → MongoDB Atlas
   ├── Scheduled rate polling job (Frankfurter API, configurable)
   ├── Scheduled alert evaluation job
   └── Background notification dispatcher (SMTP / Twilio)
```

See [`evidence/Software overview.png`](evidence/Software%20overview.png) for the annotated architecture screenshot.

---

## 2. Repository layout

```
src/main/java/...            Spring Boot backend source
src/main/resources/          application.properties
src/test/java/...            JUnit 5 + Mockito unit tests (6 test classes, 18 tests)
frontend/                    React + Vite frontend
scripts/                     Automated functional, admin, security, integration and regression scripts
evidence/                    Screenshots and execution logs referenced by the testing report
pom.xml                      Maven build
README.md                    This file
Testing Plan - ... revised.md
Yabesi_27327_Software_Testing_Report_.pdf
```

---

## 3. Getting started

### 3.1 Requirements

- **Java 17** and **Maven**
- **Node.js / npm** (Node v24.21.0, npm 11.7.0 used for the recorded run)
- **MongoDB Atlas** (or local MongoDB)
- **Chrome** (primary), Edge (limited compatibility check)
- **Docker** only if you run Testcontainers-based integration tests
- **Postman** (optional, for manual API exploration)

### 3.2 Configure the database

Create an empty database in MongoDB Atlas (collections are created on first write). Set the connection URI in the `MONGODB_URI` environment variable or in a local root `application.properties` (gitignored — never commit credentials).

PowerShell:

```powershell
$env:MONGODB_URI = "mongodb+srv://<username>:<password>@<cluster>/<database>?retryWrites=true&w=majority"
```

Or `application.properties` in the project root:

```properties
server.port=8081
spring.data.mongodb.uri=mongodb+srv://<username>:<password>@<cluster>/<database>?retryWrites=true&w=majority
```

### 3.3 Start the backend

From the project root:

```bash
mvn spring-boot:run
```

The API runs on `http://localhost:8081` (configured with `server.port=8081` in the local root `application.properties`).

### 3.4 Start the frontend

From the project root:

```bash
npm --prefix frontend install
npm --prefix frontend run dev
```

Open `http://localhost:5173`. The Vite development server proxies `/api` requests to the Spring Boot API at `http://localhost:8081`.

### 3.5 Optional demo account

For a local walkthrough, start the backend with `DEMO_DATA_ENABLED=true`. The one-time seed creates `demo.user@example.com` with password `DemoRate123!`, three EUR/USD rate samples, two `ACTIVE` alerts, one `TRIGGERED` alert, one `PAUSED` alert, and a `PENDING` notification request. The seed is disabled by default, skips itself if the demo email already exists, and should only be enabled against a development database.

```powershell
$env:DEMO_DATA_ENABLED = 'true'; mvn spring-boot:run
# afterwards
$env:DEMO_DATA_ENABLED = $null
```

### 3.6 Configure email and SMS

Password reset codes and alert emails use SMTP:

```powershell
$env:MAIL_HOST = "smtp.gmail.com"
$env:MAIL_PORT = "587"
$env:MAIL_USERNAME = "your-sender@gmail.com"
$env:MAIL_PASSWORD = "your-mail-provider-app-password"
$env:MAIL_FROM = "your-sender@gmail.com"
$env:MAIL_SMTP_AUTH = "true"
$env:MAIL_SMTP_STARTTLS = "true"
```

Use your provider's SMTP hostname and credentials. For Gmail, use an app password rather than your regular account password. Keep mail credentials out of source control. Reset codes expire after 10 minutes and allow up to five verification attempts.

SMS uses Twilio Programmable Messaging; configure `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM`. The request uses [Twilio's Messages resource](https://www.twilio.com/docs/messaging/api/message-resource). When SMTP/Twilio are unconfigured, delivery attempts are still recorded as `FAILED` and the alert remains `TRIGGERED` for retry.

---

## 4. Testing

Testing followed the plan in [`Testing Plan - Exchange Rate Alert Tracker - revised.md`](Testing%20Plan%20-%20Exchange%20Rate%20Alert%20Tracker%20-%20revised.md) and is documented in full in [`Yabesi_27327_Software_Testing_Report_.pdf`](Yabesi_27327_Software_Testing_Report_.pdf). The strategy combines white-box unit tests, black-box functional and administrative tests, security testing, integration tests, manual end-to-end system tests, and regression testing.

### 4.1 Test levels and inventory

| Level | Tool / location | Scope | Recorded result |
|---|---|---|---|
| **Unit** (white-box) | JUnit 5 + Mockito in `src/test/java` | Auth service, subscriber-code generation and backfill, OTP reset, currency service validation and seeding, currency controller authorization, rate-alert currency validation and ownership | **18/18 passed** |
| **Functional** (black-box) | `scripts/functional-test.mjs` | 39 API scenarios across auth, currencies, alerts, state transitions, queries, stats, paging, rates, notifications, dashboard, logout | **39/39 passed** |
| **Administrative functional** | `scripts/admin-test.mjs` | 4 admin currency-pair scenarios (create, duplicate rejection, deactivate, 401/403 enforcement) | **4/4 passed** |
| **Security** | `scripts/security-test.mjs` | Unauthenticated notification access control (`SEC-01`) | **FAILED — DEF-01 confirmed** |
| **Integration** | `scripts/integration-test.mjs` | 10 end-to-end integration scenarios / 11 assertions connecting controller → service → repository → MongoDB, polling job, evaluation job, dispatcher, Vite proxy, API contract | **10/10 passed (11/11 assertions)** |
| **System** (manual browser) | Chrome (Edge check) | 8 user workflows: register/sign in, create alert, edit/pause/filter/delete, trigger + notification, two-user isolation, logout/session, rates view, profile update | **8/8 passed** |
| **Regression** | `scripts/run-regression.ps1` | Re-execution of unit, functional, admin and integration suites after fixes | **71/71 passed** |

**Totals (from the report):** 80 unique test cases, **79 passed (98.75%)**; including regression re-executions, **150 of 151 executions passed (99.34%)**. One product defect was recorded (`DEF-01`, open) and one environmental incident (`INF-01`, transient Atlas outage) was closed.

### 4.2 Unit test classes

| Test class | Cases |
|---|---|
| `controller/CurrencyControllerTest` | 3 — unauthenticated 401, regular-user 403, admin create 201 |
| `service/AuthServiceTest` | 4 — unique subscriber codes, code backfill, OTP verification/password change, unknown-account reset |
| `service/CurrencyDataInitializerTest` | 2 — thirteen active pairs seeded once, deactivated pair stays inactive |
| `service/CurrencyServiceTest` | 3 — invalid codes, duplicate pairs, normalization/active save |
| `service/RateAlertCurrencyValidationTest` | 2 — reject unknown/inactive pair, accept active pair |
| `service/RateAlertOwnershipTest` | 4 — session-derived ownership, refuse cross-user read/delete, cascade notification delete, owned update scope |

### 4.3 How to run the tests

All automated API suites require the backend running on `http://localhost:8081` (and the frontend on `http://localhost:5173` for integration `IT-09`), with a dedicated test database.

**Unit tests**

```bash
mvn -B test
```

**Unit tests with JaCoCo coverage** (same command used for the report; HTML report at `target/site/jacoco/index.html`)

```bash
mvn -B org.jacoco:jacoco-maven-plugin:0.8.11:prepare-agent test org.jacoco:jacoco-maven-plugin:0.8.11:report
```

Coverage results (unit-test JVM only): **19.5% instruction (1,083/5,550)**, **13.9% branch (78/560)**, 21.6% line, 21.1% method across 41 classes.

**Functional suite**

```bash
node scripts/functional-test.mjs
```

**Administrative functional suite** (requires an `ADMIN` account in MongoDB; set the credentials for the run only)

```powershell
$env:ADMIN_EMAIL = "admin@example.com"
$env:ADMIN_PASSWORD = "your-admin-password"
node scripts/admin-test.mjs
```

To make an account an admin, change its `role` field to `ADMIN` in the `subscribers` collection and sign in again.

**Security suite** (waits up to ~130 seconds for a triggered notification to appear)

```bash
node scripts/security-test.mjs
```

**Integration suite** (backend and frontend both running)

```bash
node scripts/integration-test.mjs
```

**Full regression run** (PowerShell; runs unit, functional, admin, and integration suites and writes logs to `evidence/`)

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run-regression.ps1
```

The script requires the backend to be reachable and `ADMIN_EMAIL`/`ADMIN_PASSWORD` set. It writes `evidence\regression-unit.log`, `regression-functional.log`, `regression-admin.log`, and `regression-integration.log`.

**Manual system tests** — follow the 8 workflows `ST-01` to `ST-08` in Appendix G of the report using the live frontend.

**Postman** — import `exchange-rate-alert-tracker-midterm.postman_collection.json` for manual CRUD and query checks.

### 4.4 Known defect and observations

| ID | Severity / Priority | Status | Description |
|---|---|---|---|
| **DEF-01** | Medium / High | **Open** | `AlertNotificationController` `POST /api/alert-notifications/save` and `DELETE /api/alert-notifications/delete/{id}` perform no session or ownership check. Unauthenticated `GET /all` correctly returns 401, but unauthenticated `DELETE /delete/{id}` returns 200 and removes another user's notification (`SEC-01`). Fix: require a session, derive the subscriber from it, verify ownership, and return 401/403. |
| **INF-01** | Environmental | Closed | A transient MongoDB Atlas outage during the first functional run caused 13 passes / 26 failures (HTTP 500 on registration). Re-run with no code change passed 39/39. |
| **OBS-02/03** | Accepted limitation | — | Notification delivery records `FAILED` attempts in the recorded run because SMTP/Twilio were not configured; successful external delivery is not demonstrated. |
| **OBS-04** | Open process risk | — | HTTP only (no TLS), in-memory sessions, no rate limiting, and low unit coverage (19.5% instruction / 13.9% branch) because background services are not unit-tested. |

**Release recommendation (from the report):** suitable for demonstration and coursework, **not** for unconditional release until `DEF-01` is fixed and `SEC-01` re-run passes, successful email/SMS delivery is verified, and coverage is raised with a CI gate.

### 4.5 Evidence index (`evidence/`)

| Evidence file | What it shows |
|---|---|
| `unit-test-log.txt`, `Figure A.1).png`, `Figure A.4.png` | Maven unit-test run output (18 tests) |
| `Figure A.2.png` | Functional suite execution summary (39 passed) |
| `Figure A.3.png` | Administrative functional execution summary (4/4) |
| `A-E6 — Integration execution.png`, `integration-test-log.txt` | Integration scenarios and console output (10 scenarios / 11 assertions) |
| `A-E5 — Security test.png`, `sec01-log.txt` | Security test `SEC-01` console and `DEF-01` evidence (unauth GET 401 vs unauth DELETE 200) |
| `regression-console.txt` | Regression run console transcript |
| `B_jacoco-build.log`, `B-E6 — Buildreport generation log (optional, Figure B.6).png` | JaCoCo Maven build/report generation log |
| `Figure B.1.png`, `Figure B.2.png` | JaCoCo overall and per-class coverage reports |
| `AuthService Figure B.3.png`, `RateAlertService Figure B.3.png` | JaCoCo coverage detail for key service classes |
| `Backend startup log.png` | Backend startup/environment evidence |
| `Software overview.png` | Annotated software/architecture overview |
| `LoginAndregistration screen.png` | Registration/sign-in screen evidence |
| `Post-login dashboard as a normal user.png` | Dashboard as `USER` |
| `Post-login view as an admin.png` | Dashboard/currency-pair view as `ADMIN` |
| `admin-test-log.txt` | Administrative functional console log |

---

## 5. Backend behavior reference

### 5.1 Exchange rate polling

The backend polls distinct currency pairs with at least one `ACTIVE` alert and stores every valid response in MongoDB with its fetch timestamp. The default provider is the [Frankfurter v2 single-rate endpoint](https://api.frankfurter.dev/v2/rate), which publishes reference rates on its own schedule. Configure `RATES_API_URL` to use a compatible provider. Polling defaults to every 60 seconds, the HTTP timeout to 5 seconds, and history to the latest 100 samples per pair. Override these with `RATES_POLL_INTERVAL_MS`, `RATES_TIMEOUT_SECONDS`, and `RATES_HISTORY_LIMIT`.

Signed-in users can read active-pair rates from `GET /api/rates/{base}/{quote}/latest` and `GET /api/rates/{base}/{quote}/history`. The frontend Rates view uses these endpoints. Failed or invalid fetches are logged and leave the last stored rate untouched; one pair's failure does not stop polling other pairs.

### 5.2 Alert evaluation

The scheduled polling cycle evaluates each `ACTIVE` alert against its pair's latest persisted rate. `ABOVE` triggers only when the rate is greater than the target; `BELOW` triggers only when it is less. Equality does not trigger. A triggered alert stores the rate and timestamp, changes to `TRIGGERED`, and creates one idempotent `PENDING` notification request using its configured channel. The evaluation interval defaults to 60 seconds and can be set with `ALERT_EVALUATION_INTERVAL_MS`; it defaults to the rate polling interval when unset. Alerts are isolated during evaluation so one failure is logged without skipping other alerts.

### 5.3 Notification delivery

Triggered alerts are sent by a background dispatcher. Email uses the configured Spring SMTP settings (`MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM`). The notification body contains the pair, target, direction, triggering rate, and trigger time. SMS uses Twilio Programmable Messaging; configure `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM`.

Each notification request stores a history of `SENT` and `FAILED` attempts. Failed requests leave the alert `TRIGGERED` and retry up to three times after the initial attempt, with a default 60-second exponential backoff. Set `NOTIFICATION_MAX_RETRIES`, `NOTIFICATION_RETRY_DELAY_MS`, and `NOTIFICATION_DISPATCH_INTERVAL_MS` to change those defaults. A successful send changes the alert to `NOTIFIED`. Signed-in users can view their history through `GET /api/alert-notifications/mine`.

---

## 6. Database and domain model

The backend uses MongoDB Atlas and starts with an empty database; PostgreSQL data is not migrated. Domain relationships are represented as MongoDB document references.

### Entities

Currency, Desk, Analyst, Subscriber, RateAlert (with the enum AlertStatus), and AlertNotification.

- Subscriber codes are generated by the backend in the `SUB-<UUID>` format. On startup, existing subscribers without a code are backfilled. Account deletion requires confirmation, removes the subscriber's alerts and their linked notifications, invalidates the session, and returns the user to the sign-in page.
- The backend seeds the initial active currency pairs on startup: USD/RWF, EUR/RWF, EUR/USD, USD/JPY, GBP/USD, USD/CHF, AUD/USD, USD/CAD, NZD/USD, ZAR/NGN, ZAR/KES, ZAR/RWF, and KES/RWF. Seeding is idempotent and does not reactivate an existing inactive pair.
- Newly registered accounts receive the `USER` role. To grant currency-pair administration, change the selected subscriber's `role` field to `ADMIN` in the MongoDB `subscribers` collection, then sign out and back in. The currency-pair interface and write endpoints require that role. Deactivating a pair leaves existing alerts unchanged but prevents new or updated alerts from using it.

### API endpoints

| Part | Endpoints |
|---|---|
| A: CRUD | `POST /api/{path}/save`, `GET /api/{path}/all`, `GET /api/{path}/{id}`, `PUT /api/{path}/update/{id}`, `DELETE /api/{path}/delete/{id}` for currencies, desks, analysts, subscribers, and rate alerts |
| B: queries | `GET /api/subscribers/by-country`, `GET /api/rate-alerts/by-status`, `GET /api/rate-alerts/between` |
| C: queries | `GET /api/analysts/by-currency`, `GET /api/desks/free`, `GET /api/currencies/unused`, `GET /api/subscribers/of-analyst/{analystId}` |
| D: business rules | `POST /api/rate-alerts/save`, `PATCH /api/rate-alerts/{id}/status`, `PUT /api/analysts/{analystId}/currencies/{currencyId}`, `PATCH /api/analysts/{analystId}/desk` |
| E: notifications | `POST /api/alert-notifications/save`, `GET /api/alert-notifications/subscriber/{subscriberCode}`, `DELETE /api/alert-notifications/delete/{id}` |
| F: reports | `GET /api/rate-alerts/stats/by-status`, `PATCH /api/rate-alerts/cancel-day` |
| Bonus | `GET /api/dashboard/summary`, `GET /api/rate-alerts/page` |
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`, password-reset OTP endpoints |
| Rates | `GET /api/rates/{base}/{quote}/latest`, `GET /api/rates/{base}/{quote}/history` |

---

## 7. Configuration reference

| Variable | Default | Purpose |
|---|---|---|
| `MONGODB_URI` | — | MongoDB connection string (or `spring.data.mongodb.uri` in local `application.properties`) |
| `RATES_API_URL` | Frankfurter v2 | Compatible exchange-rate provider endpoint |
| `RATES_POLL_INTERVAL_MS` | `60000` | Rate polling interval |
| `RATES_TIMEOUT_SECONDS` | `5` | Provider HTTP timeout |
| `RATES_HISTORY_LIMIT` | `100` | Stored samples kept per pair |
| `ALERT_EVALUATION_INTERVAL_MS` | polling interval | Alert evaluation interval |
| `NOTIFICATION_MAX_RETRIES` | `3` | Retries after the initial failed attempt |
| `NOTIFICATION_RETRY_DELAY_MS` | `60000` | Base retry delay (exponential backoff) |
| `NOTIFICATION_DISPATCH_INTERVAL_MS` | `60000` | Dispatcher polling interval |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | — | SMTP configuration |
| `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM` | — | Twilio SMS configuration |
| `DEMO_DATA_ENABLED` | `false` | One-time demo seed for local walkthroughs |
