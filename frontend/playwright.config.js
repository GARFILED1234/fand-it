import { defineConfig } from '@playwright/test'
import { randomUUID } from 'node:crypto'

// Playwright workers inherit the same temporary demo password as the test server.
process.env.FANDIT_E2E_ADMIN ||= randomUUID()
const jar = process.env.FANDIT_TEST_JAR || '../backend/target/fandit-api-0.1.0.jar'
const preview = jar.includes('board-preview')
const apiPort = Number(process.env.E2E_API_PORT || 18080)
const webPort = Number(process.env.E2E_WEB_PORT || 5174)
export default defineConfig({
  testDir: 'e2e',
  expect: { timeout: 10000 },
  workers: 1,
  timeout: 90000,
  use: {
    actionTimeout: 12000,
    baseURL: `http://127.0.0.1:${webPort}`,
    channel: process.env.BROWSER_CHANNEL || 'msedge',
  },
  webServer: [
    {
      command: `java -jar "${jar}" --spring.profiles.active=demo --server.port=${apiPort}`,
      env: {
        FANDIT_AI_DEEPSEEK_ENABLED: 'false',
        FANDIT_DEMO_ADMIN_PASSWORD: process.env.FANDIT_E2E_ADMIN,
      },
      url: `http://127.0.0.1:${apiPort}/api/health`,
      timeout: 60000,
    },
    {
      command: `node node_modules/vite/bin/vite.js --port ${webPort}`,
      env: { VITE_BOARD_PREVIEW: preview ? '1' : '0', API_TARGET: `http://127.0.0.1:${apiPort}` },
      url: `http://127.0.0.1:${webPort}`,
    },
  ],
})
