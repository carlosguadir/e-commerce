import { expect, test } from '@playwright/test';
import { CartPage } from '../pages/CartPage';
import { ProductPage } from '../pages/ProductPage';
import { ProductsPage } from '../pages/ProductsPage';

test('opens a product, adds it to the cart and removes it', async ({ page }) => {
  const products = new ProductsPage(page);
  const product = new ProductPage(page);
  const cart = new CartPage(page);

  await products.goto();
  await products.search('Ceramic Coffee Mug');
  await products.openProduct('Ceramic Coffee Mug');

  await product.expectProduct('Ceramic Coffee Mug');
  await product.addToCart();
  await expect(page.getByRole('button', { name: 'View cart with 1 item' })).toBeVisible();

  await product.goToCart();
  await cart.expectItem('Ceramic Coffee Mug');
  await cart.expectTotal('$14.50');

  await cart.removeFirst();
  await cart.expectEmpty();
});
