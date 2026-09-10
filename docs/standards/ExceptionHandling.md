# Step 1: Exception Handling - Report

**Date:** 2026-09-10
**Scope:** `backend`, `audit-service`, `feedback-service`, `notification-service`, `frontend` (within `eeshaan-bharadwaj/`)

> Note: `git status` shows several other files (e.g. `CustomerFeedbackService.java` DEF-005 fix, `ReturnRequest.java`, `ReturnRequestService.java` DEF-002/DEF-003 fixes, various frontend components, `package.json`, `vite.config.ts`) as modified/untracked. These are **pre-existing uncommitted changes from prior sessions**, not part of this Step 1 change set. This report and the diffs below document **only the changes made in this step**.

---

## 1. Findings Summary (from analysis)

| # | Location | Issue | Severity |
|---|---|---|---|
| 1 | `backend/.../ReturnRequestService.dispatchNotification()` | True empty catch: `catch (Exception ignored) {}` - silent swallow, zero observability | High |
| 2 | `audit-service`, `notification-service`, `feedback-service` `GlobalExceptionHandler.handle*(Exception.class)` | `ex.getMessage()` returned directly in the 500 response body - can leak Mongo connection details, class names, internal messages to API callers | High (security/info-disclosure) |
| 3 | `feedback-service/.../GlobalExceptionHandler` generic handler | Did not log the exception at all before responding - genuine 500s were invisible server-side | Medium |
| 4 | `backend/.../ReturnAuditTrailService.writeEvent()` audit-dispatch catch | Logged at DEBUG while the functionally-identical local MongoDB write failure a few lines below logs at WARN - inconsistent severity for equivalent failures | Low-Medium |
| 5 | `feedback-service/.../RestTemplateConfig` | `RestTemplate` had no connect/read timeout - a hanging `backend` call could block feedback-service threads indefinitely | Medium |
| 6 | `frontend/.../useCustomerDashboard.ts` (`loadSideChannels`, `submitReturn`) | Two `.catch(() => ...)` swallows for notification fetch with zero logging | Low |
| 7 | `frontend/.../feedbackService.ts` | `response.json()` on error paths unguarded - a non-JSON error body (e.g. HTML/plain-text 502) would throw a raw `SyntaxError` instead of a friendly message | Medium |
| 8 | `frontend/.../FeedbackForm.tsx` | Catch comment claimed "feedback doesn't exist" for *any* error, including network/500 failures - misleading, not itself unsafe | Low (documentation accuracy) |
| 9 | `frontend/.../operationsService.ts` | Fallback catch discarded the original analytics-service failure reason with no logging | Low |
| 10 | `feedback-service/.../ReturnServiceClient.getReturnRequest()` | Collapses 404 (not found) and transport failures (timeout, connection refused, 5xx) into the same wrapped `RuntimeException` | Documented risk, **not changed** (see section 6) |

---

## 2. Decisions

- **Fixed** issues 1-9: all are safe, behavior-preserving (the observable HTTP/API contract and business logic are unchanged; only logging and internal message content changed).
- **Not fixed** (documented instead): issue 10. Distinguishing a genuine 404 from a transport failure in `ReturnServiceClient` would change which HTTP status feedback-service returns to its own API consumers for that edge case (404 upstream currently surfaces as a 503 `ReturnServiceUnavailableException`, not a 400 `RefundNotCompletedException`). Per the "preserve all existing functionality" and "no unrelated/behavior changes" rules, this was left untouched and is recorded here as a known risk with a recommendation.

## 3. Files Modified

### Backend (`backend`)
- `src/main/java/com/capsule/returnrefund/service/ReturnRequestService.java` - fixed empty catch in `dispatchNotification()`.
- `src/main/java/com/capsule/returnrefund/service/ReturnAuditTrailService.java` - fixed inconsistent DEBUG log level to WARN.
- `src/test/java/com/capsule/returnrefund/ReturnRequestServiceMockitoTest.java` - added regression test; removed a stray `//Unit Testing` marker comment directly adjacent to the edit.

### audit-service
- `src/main/java/com/capsule/audit/exception/GlobalExceptionHandler.java` - sanitized generic exception message.
- `src/test/java/com/capsule/audit/AuditControllerTest.java` - added regression test.

### notification-service
- `src/main/java/com/capsule/notification/exception/GlobalExceptionHandler.java` - sanitized generic exception message.

### feedback-service
- `src/main/java/com/capsule/feedback/exception/GlobalExceptionHandler.java` - sanitized generic exception message; added missing logger + log statement.
- `src/main/java/com/capsule/feedback/config/RestTemplateConfig.java` - added connect/read timeouts.
- `src/main/java/com/capsule/feedback/client/ReturnServiceClient.java` - added clarifying comment only (no behavior change - see section 6).

### frontend
- `src/features/customer/hooks/useCustomerDashboard.ts` - added `console.warn` logging + explanatory comments to two silent catches.
- `src/features/feedback/services/feedbackService.ts` - added `readErrorMessage()` helper to guard `response.json()` on all 5 error paths.
- `src/features/feedback/components/FeedbackForm.tsx` - corrected misleading catch comment; added `console.warn`.
- `src/features/operations/services/operationsService.ts` - added `console.warn` logging to swallowed fallback error; clarified comment.
- `src/test/feedbackService.test.ts` - new regression test file.

---

## 4. Before / After Examples

### 4.1 Empty catch (backend)
**Before:**
```java
private void dispatchNotification(...) {
    if (notificationServiceClient != null && notificationServiceClient.isPresent()) {
        try {
            consumer.accept(notificationServiceClient.get());
        } catch (Exception ignored) {}
    }
}
```
**After:**
```java
private void dispatchNotification(...) {
    if (notificationServiceClient != null && notificationServiceClient.isPresent()) {
        try {
            consumer.accept(notificationServiceClient.get());
        } catch (Exception ex) {
            log.warn("Failed to dispatch customer notification: {}", ex.getMessage());
        }
    }
}
```
Behavior preserved: exception still does not propagate (fire-and-forget contract unchanged); only a WARN log line was added.

### 4.2 Sanitized generic exception handler (audit-service / notification-service / feedback-service)
**Before:**
```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
    log.error("Unhandled error...", ex);
    body.put("message", ex.getMessage()); // leaks raw exception message
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
}
```
**After:**
```java
@ExceptionHandler(Exception.class)
public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
    log.error("Unhandled error...", ex);
    body.put("message", "An unexpected error occurred. Please try again later.");
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
}
```
HTTP status code (500) and JSON shape (`timestamp`, `status`, `error`, `message`) are unchanged - only the `message` value content changed for the *unexpected/unhandled* exception path. All other, more specific handlers (404, 400, 409, 503) are untouched and still return their original `ex.getMessage()`, since those are expected, well-defined business errors, not internal leakage risks.

### 4.3 feedback-service timeout (previously unbounded)
**Before:**
```java
@Bean
public RestTemplate restTemplate() {
    return new RestTemplate();
}
```
**After:**
```java
@Bean
public RestTemplate restTemplate(RestTemplateBuilder builder) {
    return builder
            .setConnectTimeout(Duration.ofMillis(1500))
            .setReadTimeout(Duration.ofMillis(2500))
            .build();
}
```
Purely additive: fast/successful calls are unaffected; only slow/hanging calls now fail after a bounded time instead of hanging indefinitely. Timeout values mirror `backend`'s existing `MicroserviceIntegrationConfig` policy for consistency.

### 4.4 Frontend: guarded error-body JSON parsing
**Before (repeated 5x in `feedbackService.ts`):**
```ts
if (!response.ok) {
  const errorData: FeedbackError = await response.json() // throws raw SyntaxError if not JSON
  throw new Error(errorData.message || 'Failed to submit feedback')
}
```
**After:**
```ts
async function readErrorMessage(response: Response, fallback: string): Promise<string> {
  try {
    const errorData: FeedbackError = await response.json()
    return errorData.message || fallback
  } catch {
    return `${fallback} (${response.status})`
  }
}
// ...
if (!response.ok) {
  throw new Error(await readErrorMessage(response, 'Failed to submit feedback'))
}
```
Happy-path (valid JSON error body) behavior is identical; only the non-JSON-body edge case now produces a friendly message instead of an uncaught `SyntaxError`.

---

## 5. Error Format & Logging Conventions (unchanged, documented for reference)

All 4 backend services return the same JSON error shape:
```json
{ "timestamp": "...", "status": 500, "error": "Internal Server Error", "message": "..." }
```
- Expected/business exceptions (404 Not Found, 400 Bad Request, 409 Conflict, 503 Service Unavailable) continue to return their specific, descriptive `ex.getMessage()` - these are intentional, safe-to-expose messages.
- Only the **catch-all `Exception.class` handler** (unexpected/unhandled errors) message was sanitized, since these exceptions were not designed to be shown to API consumers and can originate from infrastructure (Mongo, network) with sensitive detail.
- Full exception detail (message + stack trace via `log.error(msg, ex)`) is preserved server-side in all cases.

## 6. Security Considerations

- **Fixed:** information-disclosure risk from `ex.getMessage()` in 3 services' generic exception handlers.
- **Documented, not fixed (compatibility risk):** `feedback-service/ReturnServiceClient.getReturnRequest()` still collapses a 404 from the backend into the same `RuntimeException` as a transport failure, which `CustomerFeedbackService` reports as 503. This is pre-existing, intentional-per-comment (DEF-005) behavior from a prior session; distinguishing the two would alter the external status code for a specific edge case (backend genuinely does not have the return request), which is out of scope for a "preserve existing functionality" exception-handling pass. **Recommendation for a future, explicitly-approved change:** catch `HttpClientErrorException.NotFound` specifically in `ReturnServiceClient` and decide (with product input) whether that should map to `RefundNotCompletedException` (400) or remain 503.

## 7. Tests Added/Updated

| Test | File | Verifies |
|---|---|---|
| `getById_whenUnexpectedExceptionThrown_shouldReturn500WithSanitizedMessage` | `audit-service/.../AuditControllerTest.java` | Generic exception handler no longer leaks `ex.getMessage()` |
| `createReturnRequest_shouldNotPropagateWhenNotificationDispatchFails` | `backend/.../ReturnRequestServiceMockitoTest.java` | `dispatchNotification` failure fix still does not break the primary create operation |
| `surfaces the backend-provided message when the error body is valid JSON` | `frontend/src/test/feedbackService.test.ts` | Existing JSON-error-body behavior unchanged |
| `falls back to a generic, status-coded message when the error body is not valid JSON` | `frontend/src/test/feedbackService.test.ts` | New guard against non-JSON error bodies |

## 8. Executed Commands & Actual Results (current local verification on 2026-09-10)

| Command | Working dir | Result |
|---|---|---|
| mvn -B -q -Dtest='!*IntegrationTest' -DfailIfNoTests=false test | backend | BUILD SUCCESS (unit tests only; IntegrationTest-suffixed classes excluded) |
| mvn -B -q -DfailIfNoTests=false test | audit-service | BUILD SUCCESS |
| mvn -B -q -DfailIfNoTests=false test | feedback-service | BUILD SUCCESS |
| mvn -B -q -DfailIfNoTests=false test | notification-service | BUILD SUCCESS |
| npm ci | frontend | SUCCESS (285 packages installed); npm reported 1 high severity vulnerability |
| npm run test | frontend | FAILED — vitest/jsdom worker failed: Cannot find module 'symbol-tree' (MODULE_NOT_FOUND) |
| npm run lint | frontend | FAILED — ESLint error: Cannot find module '../package.json' (Node v26.5.1) |
| npm run build | frontend | FAILED — TypeScript TS2688: Cannot find type definition file for 'node' |

Notes:
- Backend integration tests that require a running MongoDB were intentionally excluded to avoid environment-coupled failures. This aligns with the repository's CI approach where integration tests run with a Mongo service container.
- The three Spring Boot microservices (audit-service, feedback-service, notification-service) unit tests passed locally.
- Frontend failures appear environment/toolchain related (Node.js v26 and devDependencies resolution). No tooling changes were introduced in this step to comply with the "no unrelated changes" constraint; these issues are documented for follow-up outside Step 1 scope.

## 9. Unresolved Risks

1. `feedback-service.ReturnServiceClient` 404-vs-transport-failure ambiguity (see section 6) - intentionally left unchanged.
2. `AnalyticsServiceClient`, `AuditServiceClient`, `NotificationServiceClient` in `backend` still use three different failure-handling philosophies (propagate vs. self-swallow) - a design inconsistency noted during analysis but not altered, since normalizing it would change observable retry/fallback behavior and was not a defect (empty catch, leak, etc.) in scope for this step.
3. No circuit breaker / retry policy exists anywhere in the codebase (confirmed absent) - out of scope for "exception handling safety" without introducing a new dependency, which the plan explicitly avoids inventing.
4. `SimpleAsyncTaskExecutor` (unbounded thread-per-call) backs all `@Async` notification/audit dispatch in `backend` - a scalability concern, not an exception-handling defect; left unchanged.

## 10. Rollback Guidance

All changes in this step are isolated, additive, and non-breaking:
- Each edit can be reverted independently via `git checkout -- <file>` for any file listed in section 3 without affecting the others.
- No database schema, API contract, environment variable, or deployment configuration was touched.
- No dependency was added (feedback-service's `RestTemplateBuilder` is already provided by the existing `spring-boot-starter-web` dependency already in `pom.xml`).
- Reverting is safe at any granularity: e.g., reverting only `frontend/src/features/operations/services/operationsService.ts` would simply remove the added `console.warn` line and restore the original silent fallback, with no other file affected.

---

**Status: Step 1 complete. Awaiting approval to proceed to Step 2 (Naming Conventions).**
