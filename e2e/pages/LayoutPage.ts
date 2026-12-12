import { expect, type Page } from '@playwright/test';

export class LayoutPage {
  constructor(protected readonly page: Page) {}

  async expectSignedIn(name: string): Promise<void> {
    await expect(this.page.getByRole('button', { name: 'Logout' })).toBeVisible();
    await expect(this.page.getByText(name, { exact: true })).toBeVisible();
  }

  async expectSignedOut(): Promise<void> {
    const banner = this.page.getByRole('banner');
    await expect(banner.getByRole('button', { name: 'Sign in' })).toBeVisible();
    await expect(banner.getByRole('button', { name: 'Register' })).toBeVisible();
  }

  async logout(): Promise<void> {
    await this.page.getByRole('button', { name: 'Logout' }).click();
    await expect(this.page.getByRole('heading', { name: 'Sign in' })).toBeVisible();
  }
}
