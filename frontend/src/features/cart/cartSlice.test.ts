import { describe, expect, it } from 'vitest';
import cartReducer, {
  addItem,
  clearCart,
  hydrateCart,
  initialCartState,
  removeItem,
  updateQuantity,
} from './cartSlice';

const item = {
  productId: 1,
  name: 'Wireless Headphones',
  price: 129.99,
  currency: 'USD',
  stock: 5,
};

describe('cartSlice', () => {
  it('adds an item and merges duplicate products', () => {
    const once = cartReducer(initialCartState, addItem(item));
    const twice = cartReducer(once, addItem({ ...item, quantity: 2 }));

    expect(twice.items).toHaveLength(1);
    expect(twice.items[0].quantity).toBe(3);
  });

  it('clamps quantity to available stock', () => {
    const state = cartReducer(
      initialCartState,
      addItem({ ...item, quantity: 10 }),
    );
    expect(state.items[0].quantity).toBe(5);
  });

  it('updates quantity within bounds', () => {
    const state = cartReducer(initialCartState, addItem(item));
    const increased = cartReducer(
      state,
      updateQuantity({ productId: 1, quantity: 99 }),
    );
    expect(increased.items[0].quantity).toBe(5);

    const decreased = cartReducer(
      increased,
      updateQuantity({ productId: 1, quantity: 0 }),
    );
    expect(decreased.items[0].quantity).toBe(1);
  });

  it('removes items and clears the cart', () => {
    const state = cartReducer(initialCartState, addItem(item));
    expect(cartReducer(state, removeItem(1)).items).toHaveLength(0);
    expect(cartReducer(state, clearCart()).items).toHaveLength(0);
  });

  it('hydrates from a persisted cart', () => {
    const state = cartReducer(
      initialCartState,
      hydrateCart({ items: [{ ...item, quantity: 2 }] }),
    );
    expect(state.items[0].quantity).toBe(2);
  });
});
