import { test } from '@playwright/test';
import { CartPage } from '../pages/CartPage';
import { LayoutPage } from '../pages/LayoutPage';
import { OrdersPage } from '../pages/OrdersPage';
import { ProductPage } from '../pages/ProductPage';
import { ProductsPage } from '../pages/ProductsPage';
import { RegisterPage } from '../pages/RegisterPage';
import { uniqueUser } from './support/users';

test('checks out to an order and cancels it from the history', async ({ page }) => {
  const user = uniqueUser('checkout');
  const register = new RegisterPage(page);
  const layout = new LayoutPage(page);
  const products = new ProductsPage(page);
  const product = new ProductPage(page);
  const cart = new CartPage(page);
  const orders = new OrdersPage(page);

  await register.goto();
  await register.register(user);
  await layout.expectSignedIn(user.name);

  await products.goto();
  await products.search('Ceramic Coffee Mug');
  await products.openProduct('Ceramic Coffee Mug');
  await product.addToCart();
  await product.goToCart();

  await cart.placeOrder();
  await orders.expectLoaded();
  await orders.expectOrder();
  await orders.expectItem('Ceramic Coffee Mug × 1');
  await orders.expectTotal('$14.50');

  await orders.cancelLatest();
});
