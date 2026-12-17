import { defineConfig, devices } from '../../../frontend/node_modules/@playwright/test/index.js';

const baseURL = process.env.E2E_BASE_URL || 'http://localhost:5173';
const requestedChannel = process.env.E2E_BROWSER_CHANNEL;
const browserChannel = requestedChannel === 'bundled'
  ? undefined
  : (requestedChannel || (process.platform === 'win32' ? 'msedge' : undefined));

export default defineConfig({
  testDir: '.',
  timeout: 45_000,
  workers: 1,
  expect: {
    timeout: 8_000,
  },
  reporter: [
    ['list'],
    ['html', { outputFolder: '../reports/playwright-html', open: 'never' }],
  ],
  use: {
    baseURL,
    channel: browserChannel,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'mobile-390x844',
      use: {
        ...devices['Pixel 5'],
        viewport: { width: 390, height: 844 },
      },
    },
    {
      name: 'mobile-450x775',
      use: {
        ...devices['Pixel 5'],
        viewport: { width: 450, height: 775 },
      },
    },
  ],
});
