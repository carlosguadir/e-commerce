import { expect, type Page } from '@playwright/test';

export class OrdersPage {
  constructor(private readonly page: Page) {}

  async expectLoaded(): Promise<void> {
    await expect(this.page).toHaveURL(/\/orders$/);
    await expect(this.page.getByRole('heading', { name: 'Orders' })).toBeVisible();
  }

  async expectOrder(): Promise<void> {
    await expect(
      this.page.getByRole('heading', { name: /Order #\d+/ }),
    ).toBeVisible();
  }

  async expectItem(text: string): Promise<void> {
    await expect(this.page.getByText(text)).toBeVisible();
  }

  async expectTotal(amount: string): Promise<void> {
    await expect(this.page.getByText(`Total: ${amount}`)).toBeVisible();
  }

  async cancelLatest(): Promise<void> {
    await this.page.getByRole('button', { name: 'Cancel order' }).first().click();
    await expect(this.page.getByText('CANCELLED', { exact: true })).toBeVisible();
  }
}
