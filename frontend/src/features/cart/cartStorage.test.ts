import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  ANONYMOUS_CART_KEY,
  cartKeyFor,
  loadCart,
  mergeCarts,
  saveCart,
} from './cartStorage';

const item = {
  productId: 1,
  name: 'Wireless Headphones',
  price: 10,
  currency: 'USD',
  stock: 5,
  quantity: 1,
};

describe('cartStorage', () => {
  beforeEach(() => {
    localStorage.clear();
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('uses separate keys for anonymous and authenticated carts', () => {
    expect(cartKeyFor(null)).toBe(ANONYMOUS_CART_KEY);
    expect(cartKeyFor(42)).toBe('blossom.cart.v1.user.42');
  });

  it('round-trips a cart through storage', () => {
    saveCart(cartKeyFor(7), { items: [item] });
    expect(loadCart(cartKeyFor(7)).items).toEqual([item]);
  });

  it('ignores malformed storage', () => {
    localStorage.setItem(cartKeyFor(7), '{not-json');
    expect(loadCart(cartKeyFor(7)).items).toEqual([]);
  });

  it('merges quantities and respects stock limits', () => {
    const merged = mergeCarts(
      { items: [{ ...item, quantity: 4 }] },
      { items: [{ ...item, quantity: 4 }] },
    );
    expect(merged.items).toHaveLength(1);
    expect(merged.items[0].quantity).toBe(5);
  });
});
