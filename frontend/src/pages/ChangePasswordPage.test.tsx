import { fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import type { AuthState } from '../features/auth/authSlice';
import { renderWithProviders } from '../test/renderWithProviders';

const flaggedUser: Partial<AuthState> = {
  status: 'authenticated',
  accessToken: 'token',
  user: {
    id: 1,
    name: 'Ada Lovelace',
    email: 'ada@example.com',
    role: 'USER',
    mustChangePassword: true,
    privacyConsent: false,
  },
};

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

describe('ChangePasswordPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('redirects flagged users away from protected routes', async () => {
    renderWithProviders(<App />, { route: '/orders', auth: flaggedUser });

    expect(
      await screen.findByRole('heading', { name: 'Change password' }),
    ).toBeInTheDocument();
  });

  it('submits the new password and returns to login', async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const request = input instanceof Request ? input : null;
      const url =
        typeof input === 'string'
          ? input
          : input instanceof URL
            ? input.toString()
            : input.url;
      const method = init?.method ?? request?.method ?? 'GET';
      if (url.includes('/api/auth/change-password') && method === 'POST') {
        return new Response(null, { status: 204 });
      }
      return jsonResponse({}, 404);
    });
    vi.stubGlobal('fetch', fetchMock);

    renderWithProviders(<App />, {
      route: '/change-password',
      auth: flaggedUser,
    });

    fireEvent.change(await screen.findByLabelText('Current password'), {
      target: { value: 'Current12345!' },
    });
    fireEvent.change(screen.getByLabelText('New password'), {
      target: { value: 'BrandNew12345!' },
    });
    fireEvent.change(screen.getByLabelText('Confirm new password'), {
      target: { value: 'BrandNew12345!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Update password' }));

    expect(
      await screen.findByRole('heading', { name: 'Sign in' }),
    ).toBeInTheDocument();
    await waitFor(() => {
      const changeRequest = fetchMock.mock.calls.find(([input]) => {
        const url =
          typeof input === 'string'
            ? input
            : input instanceof URL
              ? input.toString()
              : input.url;
        return url.includes('/api/auth/change-password');
      });
      expect(changeRequest).toBeDefined();
      const [input, init] = changeRequest!;
      const method =
        init?.method ?? (input instanceof Request ? input.method : undefined);
      expect(method).toBe('POST');
    });
  });

  it('validates confirmation before calling the API', async () => {
    const fetchMock = vi.fn(async () => jsonResponse({}, 404));
    vi.stubGlobal('fetch', fetchMock);

    renderWithProviders(<App />, {
      route: '/change-password',
      auth: flaggedUser,
    });

    fireEvent.change(await screen.findByLabelText('Current password'), {
      target: { value: 'Current12345!' },
    });
    fireEvent.change(screen.getByLabelText('New password'), {
      target: { value: 'BrandNew12345!' },
    });
    fireEvent.change(screen.getByLabelText('Confirm new password'), {
      target: { value: 'Different12345!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Update password' }));

    expect(await screen.findByText('Passwords do not match')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });
});
