import { fireEvent, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import type { AuthState } from '../features/auth/authSlice';
import { renderWithProviders } from '../test/renderWithProviders';

const item = {
  productId: 1,
  name: 'Wireless Headphones',
  price: 10,
  currency: 'USD',
  stock: 5,
  quantity: 2,
};

const authenticated: Partial<AuthState> = {
  status: 'authenticated',
  accessToken: 'token',
  user: {
    id: 1,
    name: 'Ada Lovelace',
    email: 'ada@example.com',
    role: 'USER',
    mustChangePassword: false,
    privacyConsent: false,
  },
};

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

const createdOrder = {
  id: 9,
  status: 'CREATED',
  total: 20,
  currency: 'USD',
  createdAt: '2026-01-01T12:00:00Z',
  items: [
    {
      productId: 1,
      productName: 'Wireless Headphones',
      quantity: 2,
      unitPrice: 10,
      subtotal: 20,
    },
  ],
};

describe('CartPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('shows the empty state', async () => {
    renderWithProviders(<App />, {
      route: '/cart',
      auth: { status: 'unauthenticated' },
      cart: { items: [] },
    });

    expect(
      await screen.findByText('Your cart is empty.'),
    ).toBeInTheDocument();
  });

  it('shows items and total, and redirects anonymous checkout to login', async () => {
    renderWithProviders(<App />, {
      route: '/cart',
      auth: { status: 'unauthenticated' },
      cart: { items: [item] },
    });

    expect(
      await screen.findByText('Wireless Headphones'),
    ).toBeInTheDocument();
    expect(screen.getByText('$20.00')).toBeInTheDocument();
    expect(screen.getByText('Total: $20.00')).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole('button', { name: 'Sign in to checkout' }),
    );

    expect(
      await screen.findByRole('heading', { name: 'Sign in' }),
    ).toBeInTheDocument();
  });

  it('places an idempotent order and clears the cart', async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url =
        typeof input === 'string'
          ? input
          : input instanceof URL
            ? input.toString()
            : input.url;
      if (url.includes('/api/orders/me')) {
        return jsonResponse({
          items: [createdOrder],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
        });
      }
      if (url.includes('/api/orders')) {
        return jsonResponse(createdOrder, 201);
      }
      return jsonResponse({}, 404);
    });
    vi.stubGlobal('fetch', fetchMock);

    const { store } = renderWithProviders(<App />, {
      route: '/cart',
      auth: authenticated,
      cart: { items: [item] },
    });

    fireEvent.click(await screen.findByRole('button', { name: 'Place order' }));

    expect(await screen.findByText('Order #9')).toBeInTheDocument();
    expect(store.getState().cart.items).toHaveLength(0);

    const post = fetchMock.mock.calls
      .map(([input]) => input as Request)
      .find(
        (request) =>
          request?.method === 'POST' &&
          request.url.endsWith('/api/orders'),
      );
    expect(post?.headers.get('Idempotency-Key')).toMatch(
      /^[0-9a-f-]{36}$/,
    );
  });
});
