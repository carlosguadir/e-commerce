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
import { productsApi } from '../features/products/productsApi';

export function createTestStore(auth?: Partial<AuthState>) {
  return configureStore({
    reducer: {
      auth: authReducer,
      [authApi.reducerPath]: authApi.reducer,
      [productsApi.reducerPath]: productsApi.reducer,
    },
    middleware: (getDefaultMiddleware) =>
      getDefaultMiddleware()
        .concat(authApi.middleware)
        .concat(productsApi.middleware),
    preloadedState: {
      auth: { ...initialAuthState, ...auth },
    },
  });
}

interface RenderOptions {
  route?: string;
  auth?: Partial<AuthState>;
}

export function renderWithProviders(
  ui: ReactElement,
  options: RenderOptions = {},
) {
  const store = createTestStore(options.auth);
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
