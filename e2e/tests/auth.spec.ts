import { test } from '@playwright/test';
import { LayoutPage } from '../pages/LayoutPage';
import { LoginPage } from '../pages/LoginPage';
import { RegisterPage } from '../pages/RegisterPage';
import { uniqueUser } from './support/users';

test('registers, logs out and signs back in', async ({ page }) => {
  const user = uniqueUser('auth');
  const layout = new LayoutPage(page);
  const register = new RegisterPage(page);
  const login = new LoginPage(page);

  await register.goto();
  await register.register(user);
  await layout.expectSignedIn(user.name);

  await layout.logout(user.name);
  await layout.expectSignedOut();

  await login.goto();
  await login.login(user.email, user.password);
  await layout.expectSignedIn(user.name);

  await layout.logout(user.name);
  await layout.expectSignedOut();
});
