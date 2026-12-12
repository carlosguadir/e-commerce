import { expect, test } from '@playwright/test';
import { bearer, registerUser } from './support/api';
import { uniqueUser } from './support/users';

test('a USER cannot perform ADMIN product operations', async ({ request }) => {
  const user = uniqueUser('rbac');
  const token = await registerUser(request, user);
  const headers = bearer(token);

  const create = await request.post('/api/products', {
    headers,
    data: {
      name: 'Forbidden Product',
      description: 'A user must not be able to create products.',
      price: '10.00',
      category: 'sports',
      stock: 1,
      type: 'PHYSICAL',
      weightKg: '0.50',
      active: true,
    },
  });
  expect(create.status()).toBe(403);
  expect((await create.json()).code).toBe('FORBIDDEN');

  const includeInactive = await request.get('/api/products?includeInactive=true', {
    headers,
  });
  expect(includeInactive.status()).toBe(403);
  expect((await includeInactive.json()).code).toBe('FORBIDDEN');
});
