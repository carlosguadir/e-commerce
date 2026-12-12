import { createSlice, type PayloadAction } from '@reduxjs/toolkit';

export interface CartItem {
  productId: number;
  name: string;
  price: number;
  currency: string;
  imageUrl?: string;
  stock?: number;
  quantity: number;
}

export interface CartState {
  items: CartItem[];
}

export const initialCartState: CartState = {
  items: [],
};

const cartSlice = createSlice({
  name: 'cart',
  initialState: initialCartState,
  reducers: {
    hydrateCart(state, action: PayloadAction<CartState>) {
      state.items = action.payload.items;
    },
    addItem(
      state,
      action: PayloadAction<Omit<CartItem, 'quantity'> & { quantity?: number }>,
    ) {
      const quantity = action.payload.quantity ?? 1;
      const existing = state.items.find(
        (item) => item.productId === action.payload.productId,
      );
      const maximum = Math.min(99, action.payload.stock ?? 99);
      if (existing) {
        existing.name = action.payload.name;
        existing.price = action.payload.price;
        existing.currency = action.payload.currency;
        existing.imageUrl = action.payload.imageUrl;
        existing.stock = action.payload.stock;
        existing.quantity = Math.min(existing.quantity + quantity, maximum);
      } else {
        state.items.push({
          ...action.payload,
          quantity: Math.min(quantity, maximum),
        });
      }
    },
    updateQuantity(
      state,
      action: PayloadAction<{ productId: number; quantity: number }>,
    ) {
      const item = state.items.find(
        (candidate) => candidate.productId === action.payload.productId,
      );
      if (!item) {
        return;
      }
      const maximum = Math.min(99, item.stock ?? 99);
      item.quantity = Math.max(1, Math.min(action.payload.quantity, maximum));
    },
    removeItem(state, action: PayloadAction<number>) {
      state.items = state.items.filter(
        (item) => item.productId !== action.payload,
      );
    },
    clearCart(state) {
      state.items = [];
    },
  },
});

export const {
  hydrateCart,
  addItem,
  updateQuantity,
  removeItem,
  clearCart,
} = cartSlice.actions;

export const selectCartCount = (state: { cart: CartState }) =>
  state.cart.items.reduce((total, item) => total + item.quantity, 0);

export const selectCartTotal = (state: { cart: CartState }) =>
  state.cart.items.reduce(
    (total, item) => total + item.price * item.quantity,
    0,
  );

export default cartSlice.reducer;
