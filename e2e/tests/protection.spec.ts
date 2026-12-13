import { expect, test } from '@playwright/test';
import { LoginPage } from '../pages/LoginPage';
import { uniqueUser } from './support/users';

test('protects routes and reports validation and API errors', async ({ page }) => {
  await page.goto('/orders');
  await expect(page).toHaveURL(/\/login\?returnTo=/);
  await expect(page.getByRole('heading', { name: 'Sign in' })).toBeVisible();

  const loginForm = page.getByTestId('login-form');
  await loginForm.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByText('Email is required')).toBeVisible();
  await expect(page.getByText('Password is required')).toBeVisible();

  await page.goto('/register');
  const registerForm = page.getByTestId('register-form');
  await registerForm.getByLabel('Name').fill('A');
  await registerForm.getByLabel('Email').fill('not-an-email');
  await registerForm.getByLabel('Password', { exact: true }).fill('short');
  await registerForm.getByLabel('Confirm password').fill('different');
  await registerForm.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByText('Name must be at least 2 characters')).toBeVisible();
  await expect(page.getByText('Enter a valid email')).toBeVisible();
  await expect(
    page.getByText('Password must be at least 10 characters'),
  ).toBeVisible();
  await expect(page.getByText('Passwords do not match')).toBeVisible();

  const missing = uniqueUser('missing');
  const login = new LoginPage(page);
  await login.goto();
  await login.login(missing.email, missing.password);
  await expect(page.getByText('Invalid email or password')).toBeVisible();
  await expect(page.getByText(/Reference:/)).toHaveCount(0);
});
