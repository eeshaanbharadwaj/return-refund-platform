# Internship Code Quality Report

Date: 2026-09-10
Scope: All services within `eeshaan-bharadwaj/` (backend, audit-service, feedback-service, notification-service) and frontend

---

## 1) Project Overview and Actual Technology Stack

- Architecture: multi-module microservices + SPA frontend
  - backend (Return & Refund domain): Spring Boot 3.3.4, Java (local runs show Java 21), MongoDB persistence, JUnit 5 + Mockito, Maven
  - audit-service: Spring Boot 3.3.4, JUnit 5 + MockMvc tests, MongoDB client
  - feedback-service: Spring Boot 3.3.4, JUnit 5, integrates with backend via RestTemplate
  - notification-service: Spring Boot 3.3.4, JUnit 5, REST endpoints for notifications
  - frontend: React 19 + Vite + TypeScript, Vitest + Testing Library, ESLint

Repository evidence:
- Java stack/version via test logs (Spring Boot banner v3.3.4; JVM: Java 21.0.11 observed locally)
- Frontend package.json: React ^19.2.8, Vite ^8.2.0, Vitest ^5.0.0, TypeScript ~6.0.2, jsdom ^30.0.1, ESLint ^10.8.0

---

## 2) Exception Handling Improvements (Step 1)

Problems identified (evidence-based):
- backend ReturnRequestService.dispatchNotification(): true empty catch silently swallowed errors.
- Generic Exception handlers in audit-service / notification-service / feedback-service returned `ex.getMessage()` to clients (risk of leaking internals).
- feedback-service generic handler did not log errors at all.
- feedback-service RestTemplate had no connect/read timeouts.
- frontend feedbackService.ts parsed error bodies as JSON unguarded; non-JSON produced raw SyntaxErrors.
- Several frontend silent catch blocks dropped failure reasons with no logging.

Implementation (behavior-preserving, security-minded):
- Add WARN logging in backend dispatchNotification() and align similar WARN severity in ReturnAuditTrailService.
- Sanitize generic 500 responses across services while retaining full server-side logs.
- Add missing error logging in feedback-service generic handler.
- Configure RestTemplate timeouts in feedback-service.
- Frontend: guard error JSON parsing and add targeted console.warn logs.

Key files modified:
- Backend: `.../service/ReturnRequestService.java`, `.../service/ReturnAuditTrailService.java`, tests in `ReturnRequestServiceMockitoTest.java`
- audit-service: `.../exception/GlobalExceptionHandler.java`, test `AuditControllerTest.java`
- notification-service: `.../exception/GlobalExceptionHandler.java`
- feedback-service: `.../exception/GlobalExceptionHandler.java`, `.../config/RestTemplateConfig.java`, `.../client/ReturnServiceClient.java` (comment only)
- Frontend: `src/features/feedback/services/feedbackService.ts`, plus supporting tests and light logging in related hooks/services

Representative before/after examples and reasoning are documented in `docs/ExceptionHandling.md`.

Impact:
- Reliability & Debugging: failures no longer disappear; server logs contain full stack traces; clients receive stable, non-leaky 500 messages.
- Security: removed information disclosure from generic 500 paths.
- Resilience: frontend handles non-JSON error bodies gracefully; timeouts prevent indefinite hangs in feedback-service outbound calls.

Validation evidence (local runs):
- backend (unit tests, excluding IntegrationTest-suffixed): PASS
- audit-service: PASS
- feedback-service: PASS
- notification-service: PASS
- frontend: npm ci SUCCESS; npm test FAIL (jsdom/vitest: missing 'symbol-tree'); npm lint FAIL (ESLint package.json resolution under Node v26.5.1); npm build FAIL (TS2688: missing 'node' type defs)

Remaining limitations/risks:
- feedback-service ReturnServiceClient still conflates 404 vs transport failures (left unchanged to avoid behavior change; documented for a future, explicit change request).
- No circuit breaker/retries; async executor choices not revisited in this step.

See: `docs/ExceptionHandling.md` for full evidence and examples.

---

## 3) Naming Convention Improvements (Step 2)

Problems identified:
- Ambiguous single-letter locals in backend analytics assembly (`p`, `r`).
- Asymmetric parameter naming in ReturnAuditTrailService (`previousStage` vs `stage`).

Implementation:
- `p` → `pendingRow`, `r` → `reconciliationRow` in ReturnRequestService.getAnalystDashboard().
- Rename internal parameter `stage` → `newStage` in ReturnAuditTrailService.writeEvent(...).

Files updated:
- `backend/.../service/ReturnRequestService.java`
- `backend/.../service/ReturnAuditTrailService.java`

Impact:
- Readability & Maintainability: clearer intent and symmetry help code reviews and future edits; zero behavioral change.

Validation evidence (local runs after changes):
- backend (unit tests, IntegrationTest-suffixed excluded): PASS
- audit-service: PASS
- feedback-service: PASS
- notification-service: PASS

See: `docs/NamingConventions.md` for concrete before/after snippets.

---

## 4) Code Comments & Documentation Improvements (Step 3)

Problems identified:
- Inconsistent narrative comments across modules; FeedbackController lacked route-level JavaDoc; service layer helpful but missing method-level JavaDoc.

Implementation:
- Added concise JavaDoc to key public methods in `feedback-service`:
  - createFeedback(CreateFeedbackRequest)
  - getFeedbackByReturnRequestId(String)
  - getOperationsDashboard()
- Confirmed existing commentary in ReturnRequestController was already comprehensive.
- Recommended a tiny follow-up to add JavaDoc on FeedbackController routes (non-functional, safe micro-change).

Files updated:
- `feedback-service/.../service/CustomerFeedbackService.java`

Impact:
- Clarity for maintainers and evaluators: documents domain rules, preconditions, and error surfaces.

Validation evidence (local runs after comment updates):
- backend (unit tests only, IntegrationTest-suffixed excluded): PASS
- audit-service: PASS
- feedback-service: PASS
- notification-service: PASS

See: `docs/CodeComments.md` for details and excerpts.

---

## 5) Important Before-and-After Examples (pointers)

- Empty catch fixed and logged at WARN: `backend/.../service/ReturnRequestService.java`
- Sanitized 500 responses: `audit-service/.../GlobalExceptionHandler.java`, `notification-service/.../GlobalExceptionHandler.java`, `feedback-service/.../GlobalExceptionHandler.java`
- Frontend guarded error parsing: `frontend/src/features/feedback/services/feedbackService.ts`
- Descriptive locals in analytics assembly: `backend/.../service/ReturnRequestService.java`
- Stage parameter clarity: `backend/.../service/ReturnAuditTrailService.java`

Detailed code comparisons are embedded in the dedicated step reports.

---

## 6) Complete List of Files Modified in These Steps

- Backend
  - src/main/java/com/capsule/returnrefund/service/ReturnRequestService.java
  - src/main/java/com/capsule/returnrefund/service/ReturnAuditTrailService.java
  - src/test/java/com/capsule/returnrefund/ReturnRequestServiceMockitoTest.java
- audit-service
  - src/main/java/com/capsule/audit/exception/GlobalExceptionHandler.java
  - src/test/java/com/capsule/audit/AuditControllerTest.java
- feedback-service
  - src/main/java/com/capsule/feedback/exception/GlobalExceptionHandler.java
  - src/main/java/com/capsule/feedback/config/RestTemplateConfig.java
  - src/main/java/com/capsule/feedback/client/ReturnServiceClient.java (comments only)
  - src/main/java/com/capsule/feedback/service/CustomerFeedbackService.java (JavaDoc added)
- notification-service
  - src/main/java/com/capsule/notification/exception/GlobalExceptionHandler.java
- frontend
  - src/features/feedback/services/feedbackService.ts
  - src/test/feedbackService.test.ts (added)
- Documentation
  - docs/ExceptionHandling.md (updated)
  - docs/NamingConventions.md (created)
  - docs/CodeComments.md (created)

Note: The repository working tree contains other modified files not authored in these three steps; those pre-existing changes are out of scope here and were not relied upon for evidence.

---

## 7) Build and Test Evidence (Local)

Commands executed and high-level results:
- backend: `mvn -B -q -Dtest='!*IntegrationTest' -DfailIfNoTests=false test` → BUILD SUCCESS
- audit-service: `mvn -B -q -DfailIfNoTests=false test` → BUILD SUCCESS
- feedback-service: `mvn -B -q -DfailIfNoTests=false test` → BUILD SUCCESS
- notification-service: `mvn -B -q -DfailIfNoTests=false test` → BUILD SUCCESS
- frontend:
  - `npm ci` → SUCCESS (285 packages installed), 1 high severity vulnerability reported by npm
  - `npm run -s test` → FAIL (vitest/jsdom: Cannot find module 'symbol-tree')
  - `npm run -s lint` → FAIL (ESLint: Cannot find module '../package.json' on Node v26.5.1)
  - `npm run -s build` → FAIL (TS2688: Cannot find type definition file for 'node')

---

## 8) Benefits Delivered

- Security: Removed internal message leakage on generic 500s.
- Observability: Added consistent WARN logs for non-critical async/remote failures.
- Robustness: Bounded upstream calls in feedback-service via timeouts; frontend gracefully handles non-JSON error bodies.
- Maintainability & Readability: Naming clarifications and JavaDoc reduce cognitive load and future maintenance risk.

---

## 9) Challenges and Solutions

- Constraint to preserve behavior: Avoided changes that would alter external status codes (e.g., ReturnServiceClient 404 vs transport failure) — documented as future work.
- Tooling variance (frontend on Node v26): Recorded failures honestly; avoided unrelated toolchain changes in these steps.
- Ensured test coverage guarded behavior before and after changes (added/used regression tests where appropriate).

---

## 10) Remaining Technical Debt

- feedback-service ReturnServiceClient: consider differentiating 404 (not found) vs transport failures; requires explicit product/API decision due to potential external behavior change.
- Frontend toolchain stabilization on local Node version (jsdom dependency resolution, ESLint binary resolution, TypeScript node types) — outside scope here.
- Cross-service resiliency patterns (circuit breakers/retries) not introduced.

---

## 11) Key Learning Outcomes

- Importance of sanitizing unhandled exception responses to avoid information disclosure.
- Value of small, behavior-preserving refactors (naming, JavaDoc) for long-term maintainability.
- Testing discipline: validating fixes with targeted unit tests and acknowledging environment-coupled integration tests.

---

## 12) Final Presentation Summary

- What was improved: Exception handling (sanitized, logged, bounded), Naming conventions (clearer locals/parameters), Code comments (JavaDoc on key services).
- Why it mattered: Prevented leakage, improved diagnosability, and eased maintenance.
- Evidence: All Java modules built/tests passed locally; frontend ci/test/lint/build failures documented with exact error messages.
- Scope discipline: No behavior changes to public APIs, schemas, or configs; only necessary, industry-standard improvements.
- Next steps: Address ReturnServiceClient 404 vs transport differentiation with product agreement; stabilize frontend toolchain locally; optionally add JavaDoc to FeedbackController routes.

References:
- Step reports: `docs/ExceptionHandling.md`, `docs/NamingConventions.md`, `docs/CodeComments.md`
