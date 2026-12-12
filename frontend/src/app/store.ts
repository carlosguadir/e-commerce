import { configureStore } from '@reduxjs/toolkit';
import { authApi } from '../features/auth/authApi';
import authReducer from '../features/auth/authSlice';
import cartReducer, { hydrateCart } from '../features/cart/cartSlice';
import {
  cartKeyFor,
  loadCart,
  mergeCarts,
  saveCart,
} from '../features/cart/cartStorage';
import { ordersApi } from '../features/orders/ordersApi';
import { productsApi } from '../features/products/productsApi';

export const store = configureStore({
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
});

let currentCartKey = cartKeyFor(null);
store.dispatch(hydrateCart(loadCart(currentCartKey)));
let lastCart = store.getState().cart;

store.subscribe(() => {
  const state = store.getState();
  const nextCartKey = cartKeyFor(state.auth.user?.id);

  if (nextCartKey !== currentCartKey) {
    saveCart(currentCartKey, state.cart);
    if (currentCartKey === cartKeyFor(null)) {
      const merged = mergeCarts(loadCart(nextCartKey), state.cart);
      saveCart(nextCartKey, merged);
      saveCart(cartKeyFor(null), { items: [] });
      currentCartKey = nextCartKey;
      lastCart = merged;
      store.dispatch(hydrateCart(merged));
    } else {
      currentCartKey = nextCartKey;
      const restored = loadCart(nextCartKey);
      lastCart = restored;
      store.dispatch(hydrateCart(restored));
    }
    return;
  }

  if (state.cart !== lastCart) {
    lastCart = state.cart;
    saveCart(currentCartKey, state.cart);
  }
});

export type RootState = ReturnType<typeof store.getState>;
export type AppDispatch = typeof store.dispatch;
