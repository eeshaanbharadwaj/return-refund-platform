# Node.js Tooling Demo

**CAP-19 Return & Refund Platform** — where Node.js supports the frontend lifecycle.


---

## 1. What Node.js does

Node.js is the development and build runtime for the React frontend. It runs npm scripts, resolves packages, starts Vite, executes Vitest, runs ESLint, and creates the production assets. It is not the business API; that responsibility belongs to the Spring Boot services.

```mermaid
flowchart LR
  P[package.json scripts] --> I[npm install]
  I --> D[Vite dev server]
  I --> T[Vitest tests]
  I --> L[ESLint]
  I --> B[Vite production build]
  B --> N[Nginx container]
```

## 2. Key project files

| File | Responsibility |
|---|---|
| `frontend/package.json` | Dependencies and npm commands |
| `frontend/vite.config.ts` | Vite and React configuration |
| `frontend/tsconfig*.json` | TypeScript compiler settings |
| `frontend/eslint.config.js` | JavaScript/TypeScript lint rules |
| `frontend/Dockerfile` | Build assets and package them for Nginx |

## 3. Toolchain walkthrough

```bash
cd frontend
npm install
npm run dev            # Local development
npm run lint
npm test
npm run build
```

The production container does not run a Node.js server. Node.js completes the build stage, while Nginx serves the generated static files.

### Development versus production

During development, Vite serves source modules directly and provides fast refresh after a file changes. The production build resolves dependencies, type-checks the project, and emits optimized static assets. The Docker multi-stage build keeps development dependencies out of the final Nginx image.

### Responsibility boundary

| Development stage | Production stage |
|---|---|
| Node.js runs npm scripts | Nginx serves generated files |
| Vite serves modules and HMR | Browser downloads static assets |
| Vitest and ESLint run checks | Container contains only runtime assets |
| TypeScript is checked during build | Spring Boot provides the business API |

During the demonstration, show one source edit through Vite fast refresh, run the test and lint checks, and finish with `npm run build` to prove that the deployable bundle can be produced without the development server.

## 4. Key takeaway

Node.js is the frontend engineering toolchain in this project. Keeping it in the build stage produces a smaller, simpler production container and makes the distinction between development convenience and runtime responsibility clear.
