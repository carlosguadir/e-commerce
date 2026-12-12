import { screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { AuthState } from '../features/auth/authSlice';
import { renderWithProviders } from '../test/renderWithProviders';
import OrdersPage from './OrdersPage';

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

describe('OrdersPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('renders order history from the API', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({
          items: [
            {
              id: 7,
              status: 'CREATED',
              total: 25.5,
              currency: 'USD',
              createdAt: '2026-01-01T12:00:00Z',
              items: [
                {
                  productId: 1,
                  productName: 'Wireless Headphones',
                  quantity: 1,
                  unitPrice: 20,
                  subtotal: 20,
                },
                {
                  productId: 2,
                  productName: 'Spring Book',
                  quantity: 1,
                  unitPrice: 5.5,
                  subtotal: 5.5,
                },
              ],
            },
          ],
          page: 0,
          size: 10,
          totalElements: 1,
          totalPages: 1,
        }),
      ),
    );

    renderWithProviders(<OrdersPage />, {
      route: '/orders',
      auth: authenticated,
    });

    expect(await screen.findByText('Order #7')).toBeInTheDocument();
    expect(screen.getByText('Wireless Headphones × 1')).toBeInTheDocument();
    expect(screen.getByText('Total: $25.50')).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Cancel order' }),
    ).toBeInTheDocument();
  });
});
