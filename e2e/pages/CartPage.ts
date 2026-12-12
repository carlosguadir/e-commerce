import { expect, type Page } from '@playwright/test';

export class CartPage {
  constructor(private readonly page: Page) {}

  async expectItem(name: string): Promise<void> {
    await expect(
      this.page.getByRole('heading', { name, exact: true }),
    ).toBeVisible();
  }

  async expectTotal(amount: string): Promise<void> {
    await expect(this.page.getByText(`Total: ${amount}`)).toBeVisible();
  }

  async expectEmpty(): Promise<void> {
    await expect(this.page.getByText('Your cart is empty.')).toBeVisible();
  }

  async removeFirst(): Promise<void> {
    await this.page.getByRole('button', { name: 'Remove' }).first().click();
  }

  async placeOrder(): Promise<void> {
    await this.page.getByRole('button', { name: 'Place order' }).click();
  }
}
