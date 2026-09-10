# Project Code Quality Plan

**Date:** 2026-09-10
**Scope:** Full repository analysis (backend microservices, frontend, infrastructure, CI/CD, documentation) prior to a 3-step code quality improvement initiative: (1) Exception Handling, (2) Naming Conventions, (3) Code Comments & Documentation.

> This document reflects the **actual** state of the repository as inspected via source-code reading, grep searches, and structural analysis. No assumptions were made about technologies or modules not present in the codebase.

---

## 1. Actual Project Structure

The workspace root (`capsule-project/`) contains a **legacy/inactive** top-level layout (`.github/`, empty `docs/`) plus the **active source of truth** in the `eeshaan-bharadwaj/` subfolder. All analysis and changes in this initiative target `eeshaan-bharadwaj/`.

```
eeshaan-bharadwaj/
├── backend/                    # Spring Boot "Return & Refund" core service (Java 17)
├── audit-service/              # Spring Boot microservice - audit trail logging
├── feedback-service/           # Spring Boot microservice - customer feedback
├── notification-service/       # Spring Boot microservice - notification dispatch
├── frontend/                   # React 19 + TypeScript + Vite SPA
├── docker-compose.yml          # Local multi-service orchestration (Mongo + 4 services + frontend)
├── k8s/                        # Kubernetes manifests (configmaps, deployments, services, hpa, metrics-server)
├── .github/workflows/ci.yml    # GitHub Actions CI (backend tests, Mongo integration tests, frontend lint/test/build)
├── docs/                       # Existing project documentation (architecture, BRD/FRD, roadmap, test plans)
└── scripts/complete-refund.js  # Standalone utility script
```

Each backend microservice follows an identical Spring Boot layered package structure:
`config/ · controller/ · dto/ · exception/ · model/ · repository/ · service/`

The frontend follows a **feature-based** structure: `features/<domain>/{components,hooks,services,types,data}` plus shared `components/`, `context/`, `config/`, `hooks/`, `lib/`, `pages/`.

---

## 2. Technology Stack (verified from source)

| Layer | Technology | Evidence |
|---|---|---|
| Backend services (4x) | Spring Boot 3.3.4, Java 17 | `pom.xml` in each service |
| Persistence | MongoDB only (no SQL/JPA/H2 in active use) | `spring-boot-starter-data-mongodb` in all 4 `pom.xml`; `backend/schema.sql` is a **stale/orphaned artifact** from a prior JPA/H2 design, not wired into the app |
| Inter-service HTTP | Spring `RestClient` (backend -> notification/audit/analytics), Spring `RestTemplate` (feedback-service -> backend) | `MicroserviceIntegrationConfig.java`, `RestTemplateConfig.java` |
| API docs | springdoc-openapi | `OpenApiConfig.java` in each service |
| Backend testing | JUnit 5 + Mockito + Spring Boot Test, via Maven Surefire | `pom.xml`, `src/test/java` in each service |
| Frontend | React 19, TypeScript, Vite 8 | `frontend/package.json` |
| Frontend testing | Vitest + React Testing Library + jsdom | `frontend/package.json`, `vite.config.ts`, `src/test/setup.ts` |
| Frontend lint | ESLint (flat config) + typescript-eslint | `eslint.config.js` |
| Containerization | Docker (multi-stage), Docker Compose | `Dockerfile` x5, `docker-compose.yml` |
| Orchestration | Kubernetes manifests (Deployments, Services, ConfigMap, HPA, metrics-server) | `k8s/` |
| CI/CD | GitHub Actions (`ci.yml`) - backend unit tests (matrix), Mongo-backed integration tests, frontend lint/test/build | `.github/workflows/ci.yml` |

**No SQL database, no message broker/queue, no Resilience4j/Spring Retry, no centralized logging/tracing stack, and no Secrets manifest exist in the repository** - confirmed by dependency and file inspection. These will not be invented.

---

## 3. Modules Summary

| Module | Responsibility | Notable integration points |
|---|---|---|
| `backend` (Return & Refund) | Core return lifecycle: create, inspect, decide refund, status updates, refund callback (idempotent), operations analytics | Calls `notification-service`, `audit-service`, external `analytics` service (via shared `RestClient`) |
| `audit-service` | Records and serves audit log entries | Falls back to in-memory store if MongoDB unavailable |
| `feedback-service` | Customer feedback on completed returns | Calls `backend` via `RestTemplate` (`ReturnServiceClient`) to validate refund completion |
| `notification-service` | Templated notification generation & storage (simulated dispatch, no real channel integration) | Called by `backend` (fire-and-forget async) |
| `frontend` | Role-based dashboards (Customer, Analyst, Inspector, Operations) + Feedback module | Calls all 4 backend services directly via `fetch` |

---

## 4. Existing Standards Observed

- **Java**: PascalCase classes, camelCase methods/fields, UPPER_SNAKE_CASE constants, lowercase packages - largely consistent across all 4 services.
- **Exception pattern**: Each service has its own `GlobalExceptionHandler` (`@RestControllerAdvice`) mapping custom exceptions to structured JSON error body (`timestamp`, `status`, `error`, `message`). Pattern is duplicated per-service (no shared library), with **inconsistent implementations** (see Section 6).
- **DTOs**: `...Request` / `...Response` suffix convention consistently followed.
- **Frontend**: PascalCase components/types, camelCase functions/hooks (`use` prefix), UPPER_SNAKE_CASE constants - **no violations found**; this is the most consistent area of the codebase.
- **Comments**: Several files contain accurate, defect-referencing comments (e.g., DEF-002, DEF-004, DEF-005 fixes) that are genuinely useful. Others are stale (e.g., `pom.xml`/`schema.sql` header comments referencing JPA/H2 that no longer apply) or missing entirely around business-critical logic (refund decision state transitions, idempotency key reuse, template rendering rules).

---

## 5. Validation Commands (actual, verified from config)

| Target | Command | Source |
|---|---|---|
| Backend unit tests (per service) | `mvn -B test -Dtest='!*IntegrationTest' -DfailIfNoTests=false` (backend) / `mvn -B test -DfailIfNoTests=false` (audit/feedback/notification) | `ci.yml` |
| Backend integration tests (Mongo) | `mvn -B test -Dtest='*IntegrationTest'` against live Mongo (`SPRING_DATA_MONGODB_URI`) | `ci.yml` |
| Frontend tests | `npm run test` (Vitest) | `package.json`, `ci.yml` |
| Frontend lint | `npm run lint` (ESLint) | `package.json`, `ci.yml` |
| Frontend build | `npm run build` (`tsc -b && vite build`) | `package.json`, `ci.yml` |

These are the only validation commands that exist in the repository. They will be executed locally after each step where applicable, and actual results (pass/fail/output) will be recorded - no results will be claimed without execution.

---

## 6. Key Risks & Affected Areas (from analysis)

### Exception Handling (Step 1)
- `backend/ReturnRequestService.dispatchNotification()`: **empty catch** (`catch (Exception ignored) {}`) - true swallow, needs at minimum a log statement.
- All 4 `GlobalExceptionHandler`s' generic `catch(Exception.class)` return `ex.getMessage()` directly in the HTTP response body - **potential internal-detail leakage** (Mongo driver messages, etc.). Needs a generic, safe message with server-side detail logging.
- `feedback-service.ReturnServiceClient.getReturnRequest()` wraps all failures (404, 5xx, timeout) into one generic `RuntimeException`, later caught as bare `Exception` in `CustomerFeedbackService`, collapsing a genuine "not found" into a 503 "service unavailable" - a **behavioral inconsistency** to address carefully (must not change other successful behavior/contracts).
- `feedback-service.RestTemplateConfig`: no connect/read timeout configured (unbounded) - inconsistent with `backend`'s configured 1500ms/2500ms timeouts.
- Frontend: several silent `.catch(() => [])` / `.catch(() => undefined)` swallows (`useCustomerDashboard.ts`, `operationsService.ts`) with no logging; `feedbackService.ts` has unguarded `response.json()` on error paths (can throw a raw `SyntaxError` instead of a friendly message); `FeedbackForm.tsx` has a misleading catch comment assuming any error means "no feedback yet."
- Duplicate/inconsistent log levels for logically-equivalent failures (WARN vs DEBUG) in `ReturnAuditTrailService`.

### Naming Conventions (Step 2)
- Frontend: **no violations found** - will be documented as such, no changes needed there.
- Backend: mostly compliant; minor issues are FQCN-inline usage instead of imports (style, not naming) and a class name (`MicroserviceIntegrationConfig`) broader than its single-bean responsibility - will evaluate whether renaming is safe (used only via Spring bean injection, not by name) with full reference search before any change.
- Infra/config: **inconsistent env var wiring** (`feedback-service` doesn't consume `RETURN_SERVICE_URL` despite it being injected in `docker-compose.yml`/K8s ConfigMap), mixed K8s label schemes (`app` vs `app.kubernetes.io/part-of` vs `k8s-app`), inconsistent resource naming (`backend`/`frontend`/`mongodb` vs `<name>-service` suffix pattern for other 3). **Renaming K8s resource names or env vars carries deployment-compatibility risk** - will only be addressed if a safe, non-breaking path exists, per the "preserve deployment compatibility" rule.
- Cross-service enum naming drift: `NotificationType` vs `ActionType` use different vocabulary for the same real-world events. Renaming enum constants requires checking all usages across the owning service only (enums are not shared/serialized cross-service as typed contracts) - will assess safety before touching.

### Code Comments (Step 3)
- Stale/misleading: `backend/pom.xml` header (references JPA/H2, not applicable), `backend/schema.sql` header (implies active use, file is orphaned), `docs/README.md` (describes a retired Express+H2 architecture).
- Missing: refund-decision state-transition rationale, idempotency key reuse semantics, remote-then-local audit write ordering, analytics remote/local fallback contract, notification template dual-path override inconsistency, client-side-only role gating security caveat.
- Leftover low-value comments: `//API Testing`, `//Integration Testing`, `//Unit Testing` markers with excess blank padding in backend test files.

---

## 7. Three-Step Plan

### Step 1 - Exception Handling
1. Fix the one true empty/swallowed catch (`dispatchNotification`) - add logging, no behavior change.
2. Sanitize all 4 `GlobalExceptionHandler.handleGeneral()` methods to avoid leaking `ex.getMessage()` for unexpected exceptions to API clients, while preserving full detail in server logs.
3. Review `feedback-service` client/service exception wrapping for safe improvement (e.g., distinguishing 404 vs. transport failure) **without changing the current external HTTP status contract** unless it is itself a defect fix already documented in the codebase (DEF-005) - will confirm exact current behavior before any change.
4. Add timeout configuration to `feedback-service.RestTemplateConfig` for consistency (currently unbounded) - additive, non-breaking.
5. Address frontend silent swallows by adding minimal, non-behavior-changing logging (e.g., `console.warn`) and fixing the misleading catch comment in `FeedbackForm.tsx` to accurately describe actual failure modes; guard `response.json()` parsing in `feedbackService.ts`.
6. Add/update focused unit tests for each behavior-preserving fix.
7. Run backend Maven tests and frontend Vitest/lint/build; record actual results.
8. Produce `docs/ExceptionHandling.md`, review git diff, stop for approval.

### Step 2 - Naming Conventions
1. Confirm frontend requires no changes (already compliant).
2. Address backend style inconsistencies (FQCN-inline -> imports) - non-breaking, internal-only.
3. Evaluate and, only if safe, correct minor backend naming precision issues after full reference search.
4. Document (but do not blindly rename) infra/config naming inconsistencies that carry deployment-compatibility risk; only apply changes that are provably non-breaking (verified via grep across all manifests/configs before any rename).
5. Run applicable validations; record actual results.
6. Produce `docs/NamingConventions.md`, review git diff, stop for approval.

### Step 3 - Code Comments
1. Correct stale/misleading comments (`pom.xml`, `schema.sql`, `docs/README.md` if in scope).
2. Add missing comments for business-critical/complex logic identified above.
3. Remove low-value leftover marker comments in test files.
4. Run applicable validations; record actual results.
5. Produce `docs/CodeComments.md`, review git diff, stop for approval.

### After Step 3
Produce `docs/ProjectCodeQualitySummary.md` consolidating all modified files, build/test evidence, compatibility impact, security observations, and remaining technical debt.

---

## 8. Guardrails
- No functional/business logic changes; only exception-handling safety, naming clarity, and comment accuracy.
- No renaming of anything without a full cross-file reference search first.
- No changes to public API contracts, DB fields, environment variable names actually consumed by running code, or K8s/Docker resource names unless proven safe and non-breaking.
- Each step stops for explicit approval before proceeding to the next.
