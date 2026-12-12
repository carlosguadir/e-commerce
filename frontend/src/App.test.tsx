import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from './App';
import type { AuthState } from './features/auth/authSlice';
import { renderWithProviders } from './test/renderWithProviders';

const authenticated: Partial<AuthState> = {
  status: 'authenticated',
  accessToken: 'access-token',
  user: {
    id: 1,
    name: 'Ada Lovelace',
    email: 'ada@example.com',
    role: 'USER',
    mustChangePassword: false,
    privacyConsent: false,
  },
};

describe('App', () => {
  it('renders the application shell', async () => {
    renderWithProviders(<App />, { auth: authenticated });
    expect(
      await screen.findByRole('heading', { name: 'Blossom Shop' }),
    ).toBeInTheDocument();
  });
});
