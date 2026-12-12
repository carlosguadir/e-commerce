import { expect, type Page } from '@playwright/test';

export class ProductPage {
  constructor(private readonly page: Page) {}

  async expectProduct(name: string): Promise<void> {
    await expect(
      this.page.getByRole('heading', { name, exact: true }),
    ).toBeVisible();
  }

  async addToCart(): Promise<void> {
    await this.page.getByRole('button', { name: 'Add to cart' }).click();
    await expect(
      this.page.getByRole('button', { name: 'Added to cart' }),
    ).toBeVisible();
  }

  async goToCart(): Promise<void> {
    await this.page.getByRole('button', { name: 'Go to cart' }).click();
    await expect(this.page.getByRole('heading', { name: 'Cart' })).toBeVisible();
  }
}
