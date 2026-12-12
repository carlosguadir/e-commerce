import { expect, test } from '@playwright/test';

test('echoes correlation ids and the SPA sends one on every call', async ({
  page,
  request,
}) => {
  const apiResponse = await request.get('/api/products', {
    headers: { 'X-Correlation-Id': 'corr-e2e-1234' },
  });
  expect(apiResponse.headers()['x-correlation-id']).toBe('corr-e2e-1234');

  const frontendRequest = page.waitForRequest(
    (candidate) =>
      candidate.url().includes('/api/products?') &&
      /^[0-9a-f-]{36}$/.test(candidate.headers()['x-correlation-id'] ?? ''),
  );
  const frontendResponse = page.waitForResponse((candidate) =>
    candidate.url().includes('/api/products?'),
  );

  await page.goto('/products');

  const sent = await frontendRequest;
  const received = await frontendResponse;
  expect(received.headers()['x-correlation-id']).toBe(
    sent.headers()['x-correlation-id'],
  );
});
