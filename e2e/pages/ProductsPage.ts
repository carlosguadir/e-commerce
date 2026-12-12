import { expect, type Page } from '@playwright/test';

export class ProductsPage {
  constructor(private readonly page: Page) {}

  async goto(): Promise<void> {
    await this.page.goto('/products');
    await expect(this.page.getByRole('heading', { name: 'Products' })).toBeVisible();
  }

  async search(term: string): Promise<void> {
    await this.page.getByLabel('Search products').fill(term);
    await expect.poll(() => this.param('name')).toBe(term);
  }

  async clearFilters(): Promise<void> {
    await this.page.getByRole('button', { name: 'Clear', exact: true }).click();
    await expect(this.page).toHaveURL(/\/products$/);
  }

  async selectCategory(category: string): Promise<void> {
    await this.page.getByRole('combobox', { name: 'Category' }).click();
    await this.page.getByRole('option', { name: category, exact: true }).click();
    await expect.poll(() => this.param('category')).toBe(category);
  }

  async setPriceRange(min: string, max: string): Promise<void> {
    await this.page.getByLabel('Min price').fill(min);
    await this.page.getByLabel('Max price').fill(max);
    await expect.poll(() => this.param('minPrice')).toBe(min);
    await expect.poll(() => this.param('maxPrice')).toBe(max);
  }

  async selectSort(label: string, value: string): Promise<void> {
    await this.page.getByRole('combobox', { name: 'Sort' }).click();
    await this.page.getByRole('option', { name: label, exact: true }).click();
    await expect.poll(() => this.param('sort')).toBe(value);
  }

  private param(name: string): string | null {
    return new URL(this.page.url()).searchParams.get(name);
  }

  async expectProduct(name: string): Promise<void> {
    await expect(
      this.page.getByRole('heading', { name, exact: true }),
    ).toBeVisible();
  }

  async expectNoProduct(name: string): Promise<void> {
    await expect(
      this.page.getByRole('heading', { name, exact: true }),
    ).toHaveCount(0);
  }

  async openProduct(name: string): Promise<void> {
    await this.page.getByRole('heading', { name, exact: true }).click();
  }

  async expectProductCount(count: number): Promise<void> {
    await expect(this.page.getByText(`${count} products`, { exact: true })).toBeVisible();
  }
}
