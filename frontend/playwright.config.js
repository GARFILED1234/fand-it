import { defineConfig } from '@playwright/test'
export default defineConfig({
  testDir: 'e2e',
  workers: 1,
  timeout: 90000,
  use: { baseURL: 'http://127.0.0.1:5174', channel: process.env.BROWSER_CHANNEL || 'msedge' },
  webServer: [
    {
      command:
        'java -jar "' +
        (process.env.FANDIT_TEST_JAR || '../backend/target/fandit-api-0.1.0.jar') +
        '" --spring.profiles.active=demo --server.port=18080',
      url: 'http://127.0.0.1:18080/api/health',
      timeout: 60000,
    },
    {
      command: 'node node_modules/vite/bin/vite.js --port 5174',
      env: { API_TARGET: 'http://127.0.0.1:18080' },
      url: 'http://127.0.0.1:5174',
    },
  ],
})
