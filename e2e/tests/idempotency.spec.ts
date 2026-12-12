import { expect, test } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { bearer, firstProduct, registerUser } from './support/api';
import { uniqueUser } from './support/users';

test('the same idempotency key produces a single order', async ({ request }) => {
  const user = uniqueUser('idempotency');
  const token = await registerUser(request, user);
  const headers = bearer(token);
  const product = await firstProduct(request);
  const key = randomUUID();
  const body = { items: [{ productId: product.id, quantity: 1 }] };

  const first = await request.post('/api/orders', {
    headers: { ...headers, 'Idempotency-Key': key },
    data: body,
  });
  expect(first.status()).toBe(201);
  const firstOrder = await first.json();

  const replay = await request.post('/api/orders', {
    headers: { ...headers, 'Idempotency-Key': key },
    data: body,
  });
  expect(replay.status()).toBe(200);
  expect(replay.headers()['idempotent-replayed']).toBe('true');
  expect((await replay.json()).id).toBe(firstOrder.id);

  const conflict = await request.post('/api/orders', {
    headers: { ...headers, 'Idempotency-Key': key },
    data: { items: [{ productId: product.id, quantity: 2 }] },
  });
  expect(conflict.status()).toBe(422);
  expect((await conflict.json()).code).toBe('IDEMPOTENCY_CONFLICT');

  const history = await request.get('/api/orders/me', { headers });
  expect(history.status()).toBe(200);
  expect((await history.json()).totalElements).toBe(1);

  const cancel = await request.post(`/api/orders/${firstOrder.id}/cancel`, {
    headers,
  });
  expect(cancel.status()).toBe(200);
  expect((await cancel.json()).status).toBe('CANCELLED');
});
