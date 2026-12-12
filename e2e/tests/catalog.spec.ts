import { test } from '@playwright/test';
import { ProductsPage } from '../pages/ProductsPage';

test('filters the catalog and keeps filters in the URL', async ({ page }) => {
  const products = new ProductsPage(page);
  await products.goto();

  await products.search('Keyboard');
  await products.expectProduct('Mechanical Keyboard');
  await products.expectProductCount(1);

  await products.clearFilters();
  await products.selectCategory('books');
  await products.setPriceRange('40', '60');

  await products.expectProduct('Clean Code');
  await products.expectNoProduct('The Pragmatic Programmer');
  await products.expectProductCount(3);

  await products.selectSort('Price high to low', '-price');
  await products.expectProduct('Design Patterns');
});
