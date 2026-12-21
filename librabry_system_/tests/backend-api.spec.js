
import { test, expect } from '@playwright/test';

test('Backend health API should return UP', async ({ request }) => {

  const response = await request.get(
    'http://localhost:8080/actuator/health'
  );

  // Check HTTP response status.
  expect(response.status()).toBe(200);

  // Read the response data.
  const data = await response.json();

  // Check backend health.
  expect(data.status).toBe('UP');

});
