import { fireEvent, screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import LoginPage from '../../pages/LoginPage';
import { renderWithProviders } from '../../test/renderWithProviders';

describe('LoginForm', () => {
  it('shows validation messages before calling the API', async () => {
    renderWithProviders(<LoginPage />, {
      route: '/login',
      auth: { status: 'unauthenticated' },
    });

    const form = screen.getByTestId('login-form');
    fireEvent.click(within(form).getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Email is required')).toBeInTheDocument();
    expect(await screen.findByText('Password is required')).toBeInTheDocument();
  });
});
