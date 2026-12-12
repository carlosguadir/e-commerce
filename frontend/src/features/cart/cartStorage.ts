import type { CartItem, CartState } from './cartSlice';

const PREFIX = 'blossom.cart.v1';
export const ANONYMOUS_CART_KEY = `${PREFIX}.anonymous`;

export function cartKeyFor(userId?: number | null): string {
  return userId ? `${PREFIX}.user.${userId}` : ANONYMOUS_CART_KEY;
}

function isCartItem(value: unknown): value is CartItem {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const item = value as Record<string, unknown>;
  return (
    typeof item.productId === 'number' &&
    typeof item.name === 'string' &&
    typeof item.price === 'number' &&
    typeof item.currency === 'string' &&
    typeof item.quantity === 'number'
  );
}

export function loadCart(key: string): CartState {
  try {
    const raw = localStorage.getItem(key);
    if (!raw) {
      return { items: [] };
    }
    const parsed = JSON.parse(raw) as unknown;
    if (typeof parsed !== 'object' || parsed === null) {
      return { items: [] };
    }
    const items = (parsed as { items?: unknown }).items;
    if (!Array.isArray(items)) {
      return { items: [] };
    }
    return { items: items.filter(isCartItem) };
  } catch {
    return { items: [] };
  }
}

export function saveCart(key: string, cart: CartState): void {
  try {
    localStorage.setItem(key, JSON.stringify(cart));
  } catch {
    // Storage can be unavailable in private mode; the in-memory cart still works.
  }
}

export function mergeCarts(primary: CartState, secondary: CartState): CartState {
  const merged = new Map<number, CartItem>();
  primary.items.forEach((item) => merged.set(item.productId, { ...item }));
  secondary.items.forEach((item) => {
    const existing = merged.get(item.productId);
    if (!existing) {
      merged.set(item.productId, { ...item });
      return;
    }
    const maximum = Math.min(99, existing.stock ?? 99);
    existing.quantity = Math.min(existing.quantity + item.quantity, maximum);
    existing.name = item.name;
    existing.price = item.price;
    existing.currency = item.currency;
    existing.imageUrl = item.imageUrl;
    existing.stock = item.stock;
  });
  return { items: [...merged.values()] };
}
