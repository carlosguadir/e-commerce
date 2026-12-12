import { configureStore } from '@reduxjs/toolkit';
import { render } from '@testing-library/react';
import type { ReactElement } from 'react';
import { Provider } from 'react-redux';
import { MemoryRouter } from 'react-router-dom';
import { authApi } from '../features/auth/authApi';
import authReducer, {
  initialAuthState,
  type AuthState,
} from '../features/auth/authSlice';
import cartReducer, {
  initialCartState,
  type CartState,
} from '../features/cart/cartSlice';
import { ordersApi } from '../features/orders/ordersApi';
import { productsApi } from '../features/products/productsApi';

export function createTestStore(
  auth?: Partial<AuthState>,
  cart?: Partial<CartState>,
) {
  return configureStore({
    reducer: {
      auth: authReducer,
      cart: cartReducer,
      [authApi.reducerPath]: authApi.reducer,
      [productsApi.reducerPath]: productsApi.reducer,
      [ordersApi.reducerPath]: ordersApi.reducer,
    },
    middleware: (getDefaultMiddleware) =>
      getDefaultMiddleware()
        .concat(authApi.middleware)
        .concat(productsApi.middleware)
        .concat(ordersApi.middleware),
    preloadedState: {
      auth: { ...initialAuthState, ...auth },
      cart: { ...initialCartState, ...cart },
    },
  });
}

interface RenderOptions {
  route?: string;
  auth?: Partial<AuthState>;
  cart?: Partial<CartState>;
}

export function renderWithProviders(
  ui: ReactElement,
  options: RenderOptions = {},
) {
  const store = createTestStore(options.auth, options.cart);
  return {
    store,
    ...render(
      <Provider store={store}>
        <MemoryRouter initialEntries={[options.route ?? '/']}>
          {ui}
        </MemoryRouter>
      </Provider>,
    ),
  };
}
