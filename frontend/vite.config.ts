/// <reference types="vitest/config" />
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      '/api/returns': 'http://localhost:8080',
      '/api/analytics': 'http://localhost:8083',
      '/api/audit-logs': 'http://localhost:8082',
      '/api/notifications': 'http://localhost:8081',
      '/api/feedback': 'http://localhost:8084',
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: true,
  },
})
