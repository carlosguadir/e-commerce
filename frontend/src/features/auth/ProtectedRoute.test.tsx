import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from '../../App';
import { renderWithProviders } from '../../test/renderWithProviders';

const user = {
  id: 1,
  name: 'Ada Lovelace',
  email: 'ada@example.com',
  role: 'USER' as const,
  mustChangePassword: false,
    privacyConsent: false,
};

describe('ProtectedRoute', () => {
  it('redirects unauthenticated users to login', async () => {
    renderWithProviders(<App />, {
      route: '/orders',
      auth: { status: 'unauthenticated' },
    });

    expect(
      await screen.findByRole('heading', { name: 'Sign in' }),
    ).toBeInTheDocument();
  });

  it('renders protected content for authenticated users', async () => {
    renderWithProviders(<App />, {
      route: '/orders',
      auth: { status: 'authenticated', accessToken: 'token', user },
    });

    expect(
      await screen.findByRole('heading', { name: 'Orders' }),
    ).toBeInTheDocument();
  });
});
