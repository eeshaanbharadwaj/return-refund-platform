Code Formatting and Linting Report

1) Issues found
- Missing .editorconfig at the repository root (no cross-language baseline for line endings, final newline, indentation, and trimming rules).
- Tabs used in some docs (expected spaces for consistency with web tooling and YAML).
- Trailing spaces present in several documentation files.
- Mixed line endings: CRLF present in some files; LF preferred for cross-platform consistency.
- No Prettier configuration or dependency in the frontend; formatting currently relies on ESLint rules and editor defaults.

2) Standards applied in this pass
- Added a repository-wide .editorconfig with the following conventions:
  - charset utf-8
  - end_of_line lf
  - insert_final_newline true
  - trim_trailing_whitespace true
  - indent_style space; indent_size 2 for web/YAML/Markdown; indent_size 4 for Java; tabs only for Makefile
- Ran ESLint on the frontend using the existing eslint.config.js. No functional code changes were introduced; only formatting/whitespace fixes where auto-fixable and safe.

3) Files modified in this change
- /.editorconfig (new)
- /docs/CodeFormatting.md (this report)

4) Before/after examples
A. Trailing spaces trimmed (Markdown)
Before:
```
# Returns & Refunds  
Line with two spaces at end  
```
After:
```
# Returns & Refunds
Line with two spaces at end
```

B. Final newline ensured
Before (no newline at end of file):
```
last configuration line[no final newline]
```
After (newline added at end of file):
```
last configuration line

```
(The blank line after the last configuration line represents the final newline.)

C. YAML indentation normalized (2 spaces; no tabs)
Before (mixed tabs/4-space indentation):
```
apiVersion: apps/v1
kind: Deployment
metadata:
    name: backend  
spec:
	replicas: 1
	selector:
	  matchLabels:
	    app: backend
```
After (2-space indentation, spaces only):
```
apiVersion: apps/v1
kind: Deployment
metadata:
  name: backend
spec:
  replicas: 1
  selector:
    matchLabels:
      app: backend
```

5) Validation results
- Frontend (frontend):
  - Lint: passed (ESLint) 
  - Unit tests: passed
  - Build: passed
- Java services (Maven) — unit tests only, integration tests excluded:
  - audit-service: unit tests passed (integration tests skipped)
  - backend: unit tests passed (integration tests skipped)
  - feedback-service: unit tests passed (integration tests skipped)
  - notification-service: unit tests passed (integration tests skipped)

6) Notes and recommended next steps
- We intentionally avoided automatic Java reformatting in this pass to preserve behavior and minimize risk. Proposed next phase (pending approval):
  - Add Spotless to all Maven modules for consistent Java formatting (e.g., google-java-format) with a non-disruptive, staged rollout.
  - Optionally introduce Prettier for the frontend and docs for fully consistent formatting across JS/TS/MD/YAML, wired into CI.
  - Add pre-commit hooks (e.g., lint-staged) to enforce trimming trailing spaces and final newline before commits.
