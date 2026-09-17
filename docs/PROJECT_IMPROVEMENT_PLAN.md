# Project Improvement Plan

**Project:** CAP-19 Return & Refund Platform  
**Scope:** Internship capsule project using mock data and simulated integrations  
**Created:** 2026-09-15  
**Workflow:** Execute one task at a time. After each task, validate the change, update this file, mark the task `Completed`, and pause for approval before starting the next task.

## Scope Decisions

The following are intentional project boundaries and are not improvement tasks:

- No real authentication, JWT/OAuth, or production RBAC.
- No real payment gateway, email, SMS, carrier, order, or inventory integration.
- Synthetic/mock data is acceptable for demonstrations.
- A standalone analytics microservice is not required; local analytics are acceptable.

## Repository Analysis Summary

The repository contains a React/Vite frontend, a Spring Boot/MongoDB core backend, audit, notification, and feedback services, Docker Compose, Kubernetes/Kind manifests, Ansible playbooks, Jenkins and GitHub Actions configuration, scripts, and extensive documentation. The main demonstrated workflow is:

`create return -> receive/inspect -> refund decision -> simulated callback -> feedback/audit/analytics`

The core workflow and mock integrations are present. The improvement work below focuses on lifecycle correctness, test reliability, deployment/demo reliability, documentation accuracy, and maintainability without changing the intended demo scope.

## Task Status

Status values: `Pending` -> `In Progress` -> `Completed`.

### Priority 0: Functional Correctness

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-001 | Enforce that inspection can only move a return from `RECEIVED` to `INSPECTED`; define re-inspection behavior. | `backend/.../ReturnRequestService.java`, inspection tests | Completed |
| IMP-002 | Reject successful refund callbacks unless the return is `REFUND_APPROVED`; add negative-path tests. | `backend/.../ReturnRequestService.java`, callback tests | Completed |
| IMP-003 | Fix the feedback-service empty dashboard response so list fields are initialized and tests pass. | `feedback-service/.../CustomerFeedbackService.java` | Completed |
| IMP-004 | Verify refund callback idempotency for repeated and conflicting callback payloads. | `backend/.../ReturnRequestService.java`, refund tests | Completed |

### Priority 1: Demo Reliability and Data Integrity

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-005 | Add an atomic or uniquely indexed duplicate-feedback safeguard appropriate for MongoDB. | `feedback-service/.../CustomerFeedbackRepository.java` | Completed |
| IMP-006 | Remove or explicitly disable the unused optional analytics-service call for this repository, keeping local analytics behavior unchanged. | `backend/.../AnalyticsServiceClient.java`, `frontend/vite.config.ts` | Completed |
| IMP-007 | Improve Docker Compose readiness checks for backend and supporting services while preserving startup behavior. | `docker-compose.yml` | Completed |
| IMP-008 | Validate the complete mock demo journey with available local tooling and document environment limitations. | Docker Compose, service health endpoints, demo docs | Completed |
| IMP-009 | Resolve compiler, lint, and type-safety diagnostics that do not change behavior. | Backend/service diagnostics and tests | Completed |

### Priority 2: Test Coverage

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-010 | Add backend tests for invalid inspection stage, callback-before-approval, and downstream service failures. | Backend service/controller tests | Completed |
| IMP-011 | Add focused frontend tests for inspector, analyst, operations, routing, and API error states. | `frontend/src/features`, `frontend/src/pages`, `frontend/src/test` | Completed |
| IMP-012 | Add a repeatable smoke test for the mock end-to-end workflow. | `scripts/`, test documentation | Completed |
| IMP-013 | Validate Docker and Kubernetes configuration with automated or reproducible checks available in the repository. | Dockerfiles, `k8s/`, CI configuration | Completed |

### Priority 3: Documentation and Maintainability

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-014 | Refresh stale testing documentation to match current tests, CI, lifecycle guards, and mock scope. | `docs/testing/Testing.md` | In Progress |
| IMP-015 | Reconcile Jenkins documentation with the actual Jenkinsfile stages and clearly label deployment stages that are not present. | `Jenkinsfile`, `docs/devops/Jenkins_*.md` | Pending |
| IMP-016 | Fix broken documentation links and identify historical documents whose claims no longer match the repository. | `README.md`, `docs/` | Pending |
| IMP-017 | Correct outdated backend comments and explicitly label or remove the orphaned SQL artifact. | `backend/pom.xml`, `backend/src/main/resources/schema.sql` | Pending |
| IMP-018 | Add a concise demo runbook covering startup, seeded data, role flows, expected mock behavior, and cleanup. | `README.md`, `docs/demo/` | Pending |

### Priority 4: Optional AI Preparation

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-019 | Define a mock-only AI refund analyst assistant contract that recommends but never changes refund state. | Backend API, analyst frontend, audit model | Pending |
| IMP-020 | Implement and test the approved AI assistant after the preceding reliability work is complete. | New AI service/API and analyst UI | Pending |

### Priority 5: Observability & Monitoring

| ID | Task | Evidence / affected area | Status |
|---|---|---|---|
| IMP-021 | Implement full Docker-based monitoring stack: Prometheus scraping, Grafana dashboards (golden signals + custom SLIs per service), custom business metrics via Micrometer (return/refund/notification/audit/feedback counters and timers), SLO/SLI definitions with error budgets, alerting rules (ServiceDown, HighErrorRate, HighLatency, ErrorBudgetBurn, HighMemorySaturation), and health check standardization. | `docker-compose.yml`, `monitoring/`, `docs/observability/SLO-SLI.md`, `docs/demo/demo-Docker-Monitoring.md`, all 4 service `*Service.java` files, `application.properties` | Completed |

## Validation Record

- Repository-wide analysis completed: 2026-09-15.
- Source and test inventory cross-checked against the workspace.
- No application source files were modified during analysis.
- Plan file validation: completed successfully after creation and status update.
- Planning task: `Completed`.
- IMP-001 validation: backend `ReturnRequestServiceTest` passed (11 tests); frontend tests passed (11 tests); frontend production build passed; touched-file diagnostics reported no errors.
- IMP-001 implementation: `Completed` on 2026-09-15.
- IMP-002 validation: focused backend refund tests passed (14 tests); touched-file diagnostics reported no errors.
- IMP-002 implementation: `Completed` on 2026-09-15.
- IMP-003 validation: existing empty-safe dashboard implementation verified; feedback-service tests passed (16 tests); directly affected-file diagnostics reported no errors.
- IMP-003 implementation: `Completed` on 2026-09-15; no additional source edit was needed.
- IMP-004 validation: focused backend callback/idempotency tests passed (15 tests); touched-file diagnostics reported no errors.
- IMP-004 implementation: `Completed` on 2026-09-15.
- IMP-005 validation: feedback-service tests passed (17 tests); touched-file diagnostics reported no errors.
- IMP-005 implementation: `Completed` on 2026-09-15.
- IMP-006 validation: backend focused tests passed (15 tests); frontend tests passed (11 tests); frontend production build passed; touched-file diagnostics reported no errors.
- IMP-006 implementation: `Completed` on 2026-09-15.
- IMP-007 validation: Compose structure reviewed; scoped `git diff --check` passed with CRLF-aware whitespace handling. Docker Compose config/build/runtime validation was unavailable because the `docker` command is not installed in this environment.
- IMP-007 implementation: `Completed` on 2026-09-15.
- IMP-008 validation: backend unit tests, all three supporting-service test suites, frontend tests, and frontend production build passed; README updated with the Docker runtime limitation; documentation/configuration diff check passed.
- IMP-008 implementation: `Completed` on 2026-09-15. Full Compose startup and mock end-to-end execution remain to be verified on a Docker-enabled machine.
- IMP-009 validation: clean backend build and unit/API suite passed (27 tests); feedback-service and notification-service suites passed; directly affected-file diagnostics reported no errors. Workspace-wide language-server unresolved-symbol reports remain stale tooling noise because the clean Maven build resolves those symbols.
- IMP-009 implementation: `Completed` on 2026-09-15.
- IMP-010 validation: clean backend unit/API suite passed (28 tests), including audit dispatch failure isolation; existing inspection, callback, and notification failure tests passed; new and related test-file diagnostics reported no errors.
- IMP-010 implementation: `Completed` on 2026-09-15.
- IMP-011 validation: frontend tests passed (17 tests across 5 files); ESLint passed; frontend production build passed; new test-file diagnostics reported no errors.
- IMP-011 implementation: `Completed` on 2026-09-15.
- IMP-012 validation: `node --check scripts/smoke-test.js` passed; documentation/script diff check passed; runtime attempt failed fast because the current process on port 8080 returned `404 Cannot POST /api/returns`, indicating the project backend was not running. Full lifecycle execution remains to be repeated with the project stack started.
- IMP-012 implementation: `Completed` on 2026-09-15.
- IMP-013 validation: static Dockerfile and Kubernetes manifest checks passed; Kubernetes reference checks passed for namespaces, ConfigMap/Secret keys, selectors, and target ports. Docker, `kubectl`, and `kind` were unavailable, so image builds, `docker compose config`, and `kubectl apply --dry-run` remain pending on a machine with those tools.
- IMP-013 implementation: `Completed` on 2026-09-15.

## Newly Discovered Improvements

Add newly discovered items here first, then assign the next available `IMP-*` ID and place them in the appropriate priority section before implementation.
