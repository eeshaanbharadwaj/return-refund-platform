# JavaScript and TypeScript Demo

**CAP-19 Return & Refund Platform** — how browser behavior is typed, tested, and delivered.


---

## 1. Role of JavaScript and TypeScript

JavaScript powers the interactive frontend. TypeScript adds compile-time contracts for API payloads, component props, workflow state, and chart data. React renders the current state into HTML and sends user actions to the Spring services.

```mermaid
sequenceDiagram
  participant U as User
  participant R as React UI
  participant S as API service
  participant DB as MongoDB
  U->>R: Submit return form
  R->>R: Validate typed form state
  R->>S: POST return request
  S->>DB: Save document
  DB-->>S: Persisted return
  S-->>R: JSON response
  R-->>U: Updated workflow view
```

The browser owns presentation state; the Spring services remain the source of truth for business state. This boundary prevents a page refresh or local UI assumption from becoming the official return status.

## 2. Development workflow

| Command | Purpose |
|---|---|
| `npm run dev` | Start Vite with fast reload |
| `npm run build` | Run TypeScript build and bundle assets |
| `npm run lint` | Check JavaScript/TypeScript quality rules |
| `npm test` | Run Vitest tests once |
| `npm run test:watch` | Re-run tests during development |

The source uses ES modules and React components. API calls are kept in frontend service modules so screens remain focused on presentation and user interaction.

### State and error handling

A screen typically moves through loading, success, and error states. A successful API response updates the visible workflow stage; a failed request keeps the user’s input available and shows an actionable error instead of silently changing the page. TypeScript interfaces help ensure the rendered fields match the JSON returned by the services.

### Typical interaction states

```mermaid
stateDiagram-v2
  [*] --> Idle
  Idle --> Loading: submit action
  Loading --> Success: 2xx response
  Loading --> Error: network or 4xx/5xx response
  Error --> Idle: correct and retry
  Success --> Idle: continue workflow
```

## 3. Live interaction path

1. Start MongoDB and the backend service.
2. Run `npm run dev` from `frontend`.
3. Open the Vite URL in a browser.
4. Select a role and submit a workflow action.
5. Confirm the returned status and dashboard data are rendered without a page reload.

## 4. Key takeaway

JavaScript provides interaction, TypeScript provides early feedback, React provides structured rendering, and automated tests protect the behavior as the UI evolves. The result is a client that is responsive without duplicating backend business rules.
