import { expect, type APIRequestContext } from '@playwright/test';
import type { TestUser } from './users';

export function bearer(token: string): { Authorization: string } {
  return { Authorization: `Bearer ${token}` };
}

export async function registerUser(
  request: APIRequestContext,
  user: TestUser,
): Promise<string> {
  const response = await request.post('/api/auth/register', {
    data: {
      name: user.name,
      email: user.email,
      password: user.password,
      acceptedPrivacyPolicy: true,
    },
  });
  expect(response.status(), await response.text()).toBe(201);
  return (await response.json()).accessToken as string;
}

export async function loginUser(
  request: APIRequestContext,
  email: string,
  password: string,
): Promise<string> {
  const response = await request.post('/api/auth/login', {
    data: { email, password },
  });
  expect(response.status(), await response.text()).toBe(200);
  return (await response.json()).accessToken as string;
}

export async function firstProduct(
  request: APIRequestContext,
): Promise<{ id: number; name: string; price: number; currency: string }> {
  const response = await request.get('/api/products');
  expect(response.status()).toBe(200);
  const body = await response.json();
  return body.items[0];
}
