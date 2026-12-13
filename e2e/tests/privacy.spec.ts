import { expect, test } from '@playwright/test';
import { bearer, registerUser } from './support/api';
import { uniqueUser } from './support/users';

test('shows the placeholder privacy policy from the register form', async ({ page }) => {
  await page.goto('/register');
  await page.getByRole('link', { name: 'privacy policy' }).click();

  await expect(page).toHaveURL(/\/privacy-policy$/);
  await expect(page.getByRole('heading', { name: 'Privacy Policy' })).toBeVisible();
});

test('stores, revokes and restores privacy consent', async ({ request }) => {
  const user = uniqueUser('privacy');
  const token = await registerUser(request, user);
  const headers = bearer(token);

  const registered = await request.get('/api/auth/me', { headers });
  expect((await registered.json()).privacyConsent).toBe(true);

  const revoked = await request.put('/api/auth/privacy-consent', {
    headers,
    data: { accepted: false },
  });
  expect(revoked.status()).toBe(200);
  expect((await revoked.json()).privacyConsent).toBe(false);

  const afterRevoke = await request.get('/api/auth/me', { headers });
  expect((await afterRevoke.json()).privacyConsent).toBe(false);

  const restored = await request.put('/api/auth/privacy-consent', {
    headers,
    data: { accepted: true },
  });
  expect(restored.status()).toBe(200);
  expect((await restored.json()).privacyConsent).toBe(true);
});
