# HTML, CSS, and Frontend Framework Demo

**CAP-19 Return & Refund Platform** — how the browser UI is structured, styled, and served.


---

## 1. Frontend stack

The frontend is a React application written in TypeScript and bundled with Vite.

| Layer | Technology | Purpose |
|---|---|---|
| Markup | HTML5 / JSX | Semantic page structure and reusable components |
| Styling | CSS and Tailwind CSS 4 | Layout, responsive states, and visual design |
| Framework | React 19 | Component rendering and user interaction |
| Tooling | Vite | Development server and production bundling |
| Runtime | Nginx | Serves the production static bundle |

```mermaid
flowchart LR
  B[Browser] --> R[React components]
  R --> T[TypeScript]
  T --> V[Vite build]
  V --> N[Nginx static server]
  R --> API[REST APIs]
```

**Key point:** React and TypeScript define the application experience; Vite builds it; Nginx serves the production result. HTML and CSS remain the visible foundation underneath the framework.

## 2. UI structure

The application presents role-based views for the return lifecycle. Components own their markup and behavior; shared styles keep spacing, colors, forms, tables, and dashboards consistent.

```text
frontend/src/
├── components/       # Reusable UI elements
├── pages/             # Role and workflow screens
├── services/          # API clients
├── types/             # Shared TypeScript contracts
└── App.tsx            # Application routing and composition
```

Responsive layouts use CSS grid/flex patterns so customer, inspector, analyst, and operations screens remain usable on smaller viewports.

### How to read a screen

Most screens follow the same pattern: a page heading identifies the current role, forms collect validated input, tables show workflow records, and status badges make the current return stage visible. Semantic HTML elements, labels, keyboard focus states, and responsive spacing help the same interface work across desktop and mobile layouts.

### Component responsibilities

| Layer | Example responsibility |
|---|---|
| Page | Compose a complete role workflow |
| Component | Render a reusable form, table, card, or status badge |
| Service | Send and receive REST data |
| Type | Describe the shape of API and UI data |
| CSS/Tailwind | Control layout, spacing, colors, and responsive behavior |

## 3. UI walkthrough

1. Open the customer role and create a return request.
2. Resize the browser to demonstrate responsive layout behavior.
3. Open the inspector or analyst role and show the updated workflow stage.
4. Open the operations view and point out tables, KPIs, and status indicators.

## 4. Build and delivery

```bash
cd frontend
npm install
npm run dev       # Development server on Vite's default port
npm run build     # Type-check and create the production bundle
npm run lint      # Validate frontend source
```

For deployment, the Dockerfile builds the Vite bundle and copies it into an Nginx image. The browser then calls the backend service through the configured API routes.

### Key takeaway

The framework accelerates development, but the design remains understandable: semantic HTML gives structure, CSS gives presentation, React manages interaction, and the API supplies business data.
