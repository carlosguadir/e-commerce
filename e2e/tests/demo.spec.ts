import { test } from '@playwright/test';
import { mkdirSync } from 'node:fs';
import path from 'node:path';
import { CartPage } from '../pages/CartPage';
import { LayoutPage } from '../pages/LayoutPage';
import { OrdersPage } from '../pages/OrdersPage';
import { ProductPage } from '../pages/ProductPage';
import { ProductsPage } from '../pages/ProductsPage';
import { RegisterPage } from '../pages/RegisterPage';
import { uniqueUser } from './support/users';

test('demo: register, search, checkout and review the order', async ({ page }) => {
  const demoDirectory = path.resolve(process.cwd(), '../docs/demo');
  mkdirSync(demoDirectory, { recursive: true });
  const shot = (name: string) =>
    page.screenshot({ path: path.join(demoDirectory, name), fullPage: true });

  const user = uniqueUser('demo');
  const register = new RegisterPage(page);
  const layout = new LayoutPage(page);
  const products = new ProductsPage(page);
  const product = new ProductPage(page);
  const cart = new CartPage(page);
  const orders = new OrdersPage(page);

  await register.goto();
  await shot('01-register.png');
  await register.register(user);
  await layout.expectSignedIn(user.name);

  await products.goto();
  await products.search('Ceramic Coffee Mug');
  await products.expectProduct('Ceramic Coffee Mug');
  await shot('02-products.png');

  await products.openProduct('Ceramic Coffee Mug');
  await product.expectProduct('Ceramic Coffee Mug');
  await shot('03-product.png');

  await product.addToCart();
  await product.goToCart();
  await cart.expectItem('Ceramic Coffee Mug');
  await cart.expectTotal('$14.50');
  await shot('04-cart.png');

  await cart.placeOrder();
  await orders.expectLoaded();
  await orders.expectOrder();
  await orders.expectItem('Ceramic Coffee Mug × 1');
  await orders.expectTotal('$14.50');
  await shot('05-orders.png');

  await orders.cancelLatest();
  await shot('06-order-cancelled.png');
});
