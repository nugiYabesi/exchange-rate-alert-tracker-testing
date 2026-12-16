# Software Testing Plan

## Exchange Rate Alert Tracker

| Plan detail | Value |
|---|---|
| Student | IYUKURI NUGI YABESI |
| Student ID | 27327 |
| Course | INSY 8322 Web Technology and Internet (AUCA) |
| Software | Exchange Rate Alert Tracker |
| Planned build | 0.0.1-SNAPSHOT (record the tested commit/build before execution) |
| Plan prepared | Date omitted as requested |
| Execution period | 24 November–1 December 2026 |
| Plan status | Test execution planned for today; results and evidence to be entered during class |

## 1. Purpose and objectives

This plan defines how the Exchange Rate Alert Tracker will be tested before its overall testing report is prepared. Testing will provide evidence that the implemented features work against their requirements, that connected components exchange data correctly, and that errors do not expose another user's information or lose alerts.

Testing can find defects and provide evidence about quality; it cannot prove that the software is completely defect-free. Expected results will be written before execution. Actual results, evidence, and defects will be recorded accurately.

## 2. Software and scope

The system is a React/Vite frontend with a Java 17, Spring Boot 3.2 backend and MongoDB persistence. It supports subscriber accounts, currency pairs, rate alerts, scheduled exchange-rate retrieval and alert evaluation, email/SMS notification requests and attempts, notification history, and a user dashboard.

### In scope

- Registration, login, session handling, profile contact details, and authenticated access.
- Currency-pair validation and active/inactive pair behavior.
- Alert creation, validation, editing, pausing, resuming, triggering, ownership, and deletion.
- Scheduled retrieval for pairs with active alerts; valid-rate storage; timestamp and history behavior; invalid responses, timeout, rate-limit, and provider errors.
- Alert evaluation for `ABOVE` and `BELOW`, including strict boundary behavior, non-active statuses, and per-alert failure handling.
- Notification content and routing, SMTP email and Twilio SMS adapters, recorded `SENT`/`FAILED` attempts, retry limits/delay, and keeping a failed alert `TRIGGERED`.
- Dashboard rates, alert summaries, notification history, empty states, ordering, and cross-user data isolation.
- Relevant API status codes and frontend behavior in a supported browser.

### Out of scope

- Proving that the external reference-rate provider represents a live trading price or is continuously available.
- Testing against real customer email addresses or phone numbers. Use a mail sink/mock and Twilio test configuration or a controlled test recipient.
- Production-scale load, penetration testing, disaster recovery certification, and provider SLA verification. These may be added if time, access, and instructor-approved targets are available.
- Changes to requirements or implementation during execution without recording the change and selecting affected regression tests.

## 3. Test strategy

Testing will progress from components to the whole system. White-box and black-box describe design techniques, not test levels; both may be used at multiple levels.

| Level / activity | Purpose and planned approach |
|---|---|
| Unit | Test service methods in isolation with Mockito/JUnit: input validation, threshold comparisons, retry calculations, ownership checks, and error branches. Use statement/branch or condition coverage where useful. |
| Functional | Exercise observable API and UI behavior against requirements. Use equivalence partitioning, boundary-value analysis, decision tables, and state-transition tests. |
| Integration | Connect the Spring services, MongoDB test database, HTTP provider stub, and mail/SMS test adapters. Verify data formats, status updates, persistence, and error propagation. |
| Overall system | Run end-to-end scenarios through the browser and API using separate test accounts and realistic data. Verify the complete retrieve â†’ store â†’ evaluate â†’ notify â†’ history/dashboard flow. |
| Regression and retesting | Retest each fixed failure, then rerun related/high-risk tests for shared alert, rate, notification, authentication, and dashboard paths. Retesting checks a specific fix; regression testing checks for side effects. |

No test results are claimed in this plan. Execute the automated suite and the manual scenarios during the scheduled class session, then record actual outcomes and evidence. This document describes planned tests and expected results only.

## 4. Environment, tools, and data

### Environment

- Java 17 and Maven for the backend; record the exact runtime and build/commit used.
- Node.js/npm and the Vite development server for the frontend; record exact versions.
- A dedicated MongoDB test database, separate from production and the real demo database. Do not drop or reset a shared database.
- Backend at `http://localhost:8080`; frontend at `http://localhost:5173` unless the test setup records different ports.
- Current Chrome or Edge; record browser version and operating system in the execution record.
- JUnit 5, Mockito, Maven, browser developer tools, and Postman. Use a controlled HTTP stub for rate-provider responses and a mail sink/mock for email. Use Twilio test credentials or a controlled sandbox for SMS.

The project uses `MONGODB_URI` to select the database. Set it in the test terminal to the dedicated test database. Never place database, SMTP, or Twilio secrets in this plan, screenshots, source control, or evidence filenames. Keep `DEMO_DATA_ENABLED` off unless intentionally seeding the dedicated test database.

### Test accounts and data

Create separate test-only accounts for User A, User B, and an administrator. Include a subscriber with no phone number and one with a valid test phone number. Store credentials only in an approved local secret store; record account roles, not passwords, in evidence.

Use active pairs such as `EUR/USD` and `USD/JPY`. Stub the provider so threshold tests are deterministic. Example rate `1.1000`:

| Test value | Expected comparison |
|---|---|
| `ABOVE`, target `1.0999` | Trigger (`1.1000 > 1.0999`) |
| `ABOVE`, target `1.1000` | Remain active (equality does not trigger) |
| `ABOVE`, target `1.1001` | Remain active |
| `BELOW`, target `1.1001` | Trigger (`1.1000 < 1.1001`) |
| `BELOW`, target `1.1000` | Remain active (equality does not trigger) |
| `BELOW`, target `1.0999` | Remain active |

Also prepare API responses with a valid positive rate, missing rate, zero, negative value, malformed body, HTTP error, HTTP 429, and timeout. Prepare alerts in `ACTIVE`, `PAUSED`, `TRIGGERED`, `NOTIFIED`, and deleted states. Prepare notification attempts that succeed, fail once then succeed, and fail until the retry limit.

## 5. Entry and exit criteria

### Entry criteria

- Instructor has reviewed/accepted this plan and confirmed the actual first testing class date.
- A testable build is available and its build/commit is recorded.
- The test database is isolated and reachable; test users and data are prepared.
- Rate provider, SMTP, and SMS dependencies are stubbed/sandboxed; no real recipients are used without explicit coordination.
- Test cases have expected results, and evidence/defect records are ready.

### Exit criteria

- Every planned high-priority case has a recorded result (`PASS`, `FAIL`, `BLOCKED`, or `NOT RUN`).
- All critical/high-priority failures are fixed and retested, or explicitly documented as unresolved and accepted by the instructor/project owner.
- There are no unresolved critical defects in authentication, ownership/privacy, rate persistence, evaluation, or notification delivery without a documented workaround/decision.
- Failed cases reference defect IDs; evidence is labeled and linked to test IDs.
- The test summary reports counts for all four statuses and uses the denominator in the pass-rate calculation: `PASS Ã· (PASS + FAIL) Ã— 100`. `BLOCKED` and `NOT RUN` are reported separately.
- Known limitations, blocked dependencies, and any deviations from this plan are included in the final testing report.

## 6. Test schedule: 24 November–1 December 2026

The test period runs from **24 November through 1 December 2026**. Execute the following groups on their assigned dates, subject to class availability. Section 7 contains the detailed preconditions, actions, and expected results for each test. Record actual outcomes and evidence on the day of execution. No result is pre-filled.

| Date | Planned tests and activities | Test IDs / deliverable |
|---|---|---|
| 24 November 2026 | Confirm build and isolated test environment; prepare test users and data; run the automated suite and record its actual output; test registration, login/session security, alert ownership, and valid/invalid alert creation. | Baseline run, AUTH-01, OWN-01, ALERT-01 |
| 25 November 2026 | Test SMS phone-number validation for creating and editing alerts; verify alert form/API validation and saved alert state. | ALERT-02; evidence and defects |
| 26 November 2026 | Test polling only for pairs with active alerts; valid-rate persistence and history; rejection of missing, malformed, zero, and negative rates; provider errors, rate limits, timeout handling, and pair-level isolation. | RATE-01, RATE-02, RATE-03, RATE-04 |
| 27 November 2026 | Test scheduled evaluation for ABOVE/BELOW thresholds and equality boundaries; verify paused/triggered/deleted alerts are skipped and one alert failure does not stop others. | EVAL-01, EVAL-02, EVAL-03, EVAL-04 |
| 30 November 2026 | Test email and SMS content/routing, successful and failed attempt records, retry behavior, notification ordering, and user-specific history access. | NOTIF-01, NOTIF-02, NOTIF-03, HIST-01, HIST-02 |
| 1 December 2026 | Test dashboard rates/alerts, user isolation, empty states; retest fixed defects and perform related regression; complete traceability, evidence references, and execution summary. | DASH-01, DASH-02, EMPTY-01, REG-01; closeout |

If a dependency or class time prevents execution on the assigned date, record the case as `BLOCKED` or `NOT RUN`, explain why, and note the revised date. Do not record an unexecuted case as passed.

## 7. Planned test cases

The 21 scenarios below are planned for today and have not been marked with results. For each case, enter the actual result, final status (`PASS`, `FAIL`, `BLOCKED`, or `NOT RUN`), defect ID if applicable, and evidence after execution. Evidence placeholder: `[Attach screenshot/log for <Test ID>]`.

Execution record to complete for each case: | Test ID | Actual result | Status | Evidence | Defect ID |
|---|---|---|---|---|
| <Test ID> | [Fill after execution] | NOT RUN | [Attach screenshot/log] | [None or ID] |

| Test ID | Requirement / area | Preconditions / test data | Numbered actions | Expected result |
|---|---|---|---|---|
| AUTH-01 | Sign-in/session | User A does not yet exist; protected API route is available. | 1. Register User A with valid data. 2. Sign in with the correct password. 3. Call a protected endpoint with the token. 4. Try an incorrect password. 5. Sign out and reuse the old token. | Registration and valid sign-in succeed; invalid credentials are rejected; signed-out/invalid tokens cannot access protected data. |
| OWN-01 | Alert ownership | User A and User B exist; active currency pair is configured. | 1. Sign in as User A and create an alert. 2. Save its ID. 3. Sign in as User B. 4. Try to read, update, and delete User A's alert ID. | User A can access their alert; User B cannot read or change it and receives an authorization/not-found response. |
| ALERT-01 | Valid/invalid alert creation | Active pair `EUR/USD`; User A signed in. | 1. Create a valid `ABOVE` alert with positive target and `EMAIL`. 2. Try an unknown/inactive pair. 3. Try an invalid direction. 4. Try zero/negative target. 5. Try unsupported channel. | Valid alert is saved as `ACTIVE`; each invalid input is rejected with a useful error and creates no alert. |
| ALERT-02 | SMS phone validation | One account has no phone; a second has a valid test phone. | 1. Create an SMS alert with no phone. 2. Add a phone and create it again. 3. Remove the phone. 4. Edit the existing SMS alert. | SMS create/edit is rejected without a phone and accepted when a phone is present; no invalid alert is saved. |
| RATE-01 | Active-pair polling | Pair A has an `ACTIVE` alert; Pair B has only a `PAUSED` alert; provider is stubbed. | 1. Configure provider stub to record requested URLs. 2. Run one polling cycle. 3. Inspect provider requests and stored rates. | A rate is requested for Pair A only; Pair B has no provider request or new rate. |
| RATE-02 | Rate persistence/history | Active alert for `EUR/USD`; stub returns `1.1000`. | 1. Run a polling cycle. 2. Read latest endpoint. 3. Read history endpoint. 4. Compare pair, value, and time with the stored record. | Pair, positive value, and timestamp are persisted; latest is newest and history respects its configured limit. |
| RATE-03 | Invalid provider data | Active alert and prior valid rate exist for a pair. | 1. Stub missing rate. 2. Repeat with malformed body, zero, and negative rate. 3. Read latest/history after each response. | Each response is treated as a failed fetch; no invalid rate is stored and the prior valid rate remains. |
| RATE-04 | Provider failures/isolation | Previous rate exists for Pair A; Pair B has a valid active alert; provider stub controls responses. | 1. Return timeout for A and valid rate for B. 2. Repeat with HTTP error and HTTP 429 for A. 3. Inspect logs, rates, and alert states. | Failure includes pair/time in logs; A's prior rate is unchanged and A is not evaluated that cycle; B is processed. |
| EVAL-01 | `ABOVE` comparison | Stored rate `1.1000`; three active `ABOVE` alerts use targets `1.0999`, `1.1000`, and `1.1001`. | 1. Run evaluation with the controlled rate. 2. Inspect each alert status, trigger rate, and time. | Only target `1.0999` triggers; equality and higher target remain `ACTIVE`. |
| EVAL-02 | `BELOW` comparison | Stored rate `1.1000`; three active `BELOW` alerts use targets `1.1001`, `1.1000`, and `1.0999`. | 1. Run evaluation with the controlled rate. 2. Inspect each alert status, trigger rate, and time. | Only target `1.1001` triggers; equality and lower target remain `ACTIVE`. |
| EVAL-03 | Ineligible alert states | Same pair/rate has `PAUSED`, `TRIGGERED`, `NOTIFIED`, and deleted alerts. | 1. Set rate so every target would otherwise meet its condition. 2. Run the scheduled evaluation cycle. 3. Inspect statuses and notification requests. | No ineligible alert is evaluated or newly notified. |
| EVAL-04 | One-alert failure | Two active alerts share a pair; one can be forced to fail during persistence/request creation. | 1. Stub the first alert's save/request operation to throw. 2. Run evaluation. 3. Inspect logs and second alert. | Failure is logged with alert/pair/time; processing continues for the remaining alert. |
| NOTIF-01 | Email success/content | Triggered email alert; mock SMTP captures outgoing message. | 1. Trigger the alert with controlled rate. 2. Wait for dispatcher. 3. Inspect captured message and persisted notification/attempt. | Message includes pair, target, direction, triggering rate, and time; attempt is `SENT` with timestamp; alert moves to `NOTIFIED`. |
| NOTIF-02 | Email failure/retry | Triggered email alert; mock SMTP can fail then succeed, or fail consistently. | 1. Force first delivery to fail. 2. Verify status, attempt, alert state, and retry time. 3. Allow retry to succeed. 4. Repeat with consistent failure to the configured limit. | Every attempt is recorded `FAILED` or `SENT` with timestamp; retries respect count/delay; alert stays `TRIGGERED` while failing; exhausted requests stop retrying and remain visible as failed. |
| NOTIF-03 | SMS success/failure | Triggered SMS alert; Twilio test credentials/sandbox and controlled test number. | 1. Configure successful provider response and dispatch. 2. Verify recipient/body and attempt record. 3. Return provider rejection and inspect retry behavior. | Correct destination/body are submitted; every result is recorded; failures retry and do not lose the triggered alert. |
| HIST-01 | Notification ordering/content | User A has notifications with distinct timestamps/statuses and attempt records. | 1. Sign in as User A. 2. Open notification history. 3. Compare visible order and fields with stored data. | Only User A's records appear, newest first, with channel, status, time, and attempt count. |
| HIST-02 | Notification endpoint isolation | User A and User B exist with different notification history. | 1. Call `/all`, `/mine`, and `/subscriber/{code}` without a token. 2. Sign in as User B and request User A's subscriber code. 3. Call `/all` as User B. | Unauthenticated requests are denied; User B cannot retrieve User A's history; `/all` returns only the caller's history. |
| DASH-01 | Dashboard rates/alerts | User A has active and triggered alerts for stored-rate pairs plus a paused alert. | 1. Sign in as User A. 2. Open dashboard. 3. Compare alert list and pair-rate rows with database records. | Active/triggered alerts are shown; paused alerts are excluded; latest stored rate/time appears once per tracked pair. |
| DASH-02 | Dashboard/history isolation | User A and User B have different alerts and notifications. | 1. Sign in as User A and record dashboard/history items. 2. Sign out. 3. Sign in as User B and compare. | Each account sees only its own alerts and notification history. |
| EMPTY-01 | Empty states | New test account has no alerts, stored rates, or notifications. | 1. Sign in. 2. Open dashboard. 3. Open notification history. | Clear empty-state messages appear; no blank table, misleading error, or other user's data appears. |
| REG-01 | Regression | Updated build is available after a defect fix. | 1. Run relevant existing currency, authentication, alert ownership/validation tests. 2. Rerun the failed test. 3. Run related high-risk rate/notification/dashboard cases. | Previously passing behavior remains passing; new failures are recorded separately from the original defect. |

## 8. Defect, evidence, and reporting procedure

For each failure, first confirm expected versus actual behavior and attempt reproduction. Create a unique defect ID and record the build, environment, test ID, preconditions, test data (without secrets), numbered steps, expected result, actual result, severity, priority, assignee/status, and evidence reference. After a correction, rerun the original failed test, then select related regression cases.

Label screenshots/logs with test ID, date, and sequence, for example `RATE-04_<execution-date>_01.png`. Redact passwords, tokens, database URIs, email app passwords, phone numbers, and other unnecessary personal information. Store evidence in the instructor-approved project location and link it from the execution worksheet.

Use the workbook's execution records and traceability matrix to connect each requirement to test IDs, level, status, and defect IDs. Do not write `PASS` before evidence is captured. Mark unavailable provider access as `BLOCKED`, not `PASS` or `FAIL`.

## 9. Requirement traceability

| Requirement group | Planned coverage |
|---|---|
| Authentication / ownership | AUTH-01, OWN-01, HIST-02, DASH-02 |
| Currency and alert validation | ALERT-01, ALERT-02 |
| REQ-4.1â€“4.6: rate retrieval/history/failure behavior | RATE-01â€“RATE-04, DASH-01 |
| REQ-5.1â€“5.6: scheduled evaluation/trigger/isolation | EVAL-01â€“EVAL-04 |
| REQ-6.1â€“6.6: delivery/content/attempts/retries/channel validation | ALERT-02, NOTIF-01â€“NOTIF-03, HIST-01 |
| REQ-7.1â€“7.4: dashboard/history/privacy/empty states | HIST-01â€“HIST-02, DASH-01â€“DASH-02, EMPTY-01 |

## 10. Test execution summary template

Fill this summary after the class tests. No pass/fail totals are pre-filled.

| Planned | Passed | Failed | Blocked | Not run | Pass rate |
|---:|---:|---:|---:|---:|---:|
| 21 |  |  |  |  |  |

Pass rate = `Passed Ã· (Passed + Failed) Ã— 100`. Report blocked and not-run cases separately. Include build/commit, actual execution dates when tests are performed, open defects by severity, limitations, and evidence/defect locations in the final software testing report.






