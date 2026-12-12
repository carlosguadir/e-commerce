import { expect, type Page } from '@playwright/test';
import type { TestUser } from '../tests/support/users';

export class RegisterPage {
  constructor(private readonly page: Page) {}

  async goto(): Promise<void> {
    await this.page.goto('/register');
    await expect(
      this.page.getByRole('heading', { name: 'Create account' }),
    ).toBeVisible();
  }

  form() {
    return this.page.getByTestId('register-form');
  }

  async register(user: TestUser): Promise<void> {
    const form = this.form();
    await form.getByLabel('Name').fill(user.name);
    await form.getByLabel('Email').fill(user.email);
    await form.getByLabel('Password', { exact: true }).fill(user.password);
    await form.getByLabel('Confirm password').fill(user.password);
    await form.getByLabel('I accept the privacy policy').check();
    await form.getByRole('button', { name: 'Create account' }).click();
  }
}
