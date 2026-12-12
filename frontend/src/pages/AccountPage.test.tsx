import { fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from '../App';
import type { AuthState } from '../features/auth/authSlice';
import { renderWithProviders } from '../test/renderWithProviders';

const user = {
  id: 1,
  name: 'Ada Lovelace',
  email: 'ada@example.com',
  role: 'USER' as const,
  mustChangePassword: false,
  privacyConsent: true,
};

const authenticated: Partial<AuthState> = {
  status: 'authenticated',
  accessToken: 'token',
  user,
};

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

describe('AccountPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('revokes privacy consent and refreshes the status', async () => {
    const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const request = input instanceof Request ? input : null;
      const url =
        typeof input === 'string'
          ? input
          : input instanceof URL
            ? input.toString()
            : input.url;
      const method = init?.method ?? request?.method ?? 'GET';
      if (url.includes('/api/auth/privacy-consent') && method === 'PUT') {
        return jsonResponse({ ...user, privacyConsent: false });
      }
      return jsonResponse({}, 404);
    });
    vi.stubGlobal('fetch', fetchMock);

    renderWithProviders(<App />, { route: '/account', auth: authenticated });

    expect(
      await screen.findByRole('heading', { name: 'Account' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Accepted')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Revoke consent' }));

    expect(await screen.findByText('Not accepted')).toBeInTheDocument();
    await waitFor(() => {
      const consentRequest = fetchMock.mock.calls.find(([input]) => {
        const url =
          typeof input === 'string'
            ? input
            : input instanceof URL
              ? input.toString()
              : input.url;
        return url.includes('/api/auth/privacy-consent');
      });
      expect(consentRequest).toBeDefined();
      const [input, init] = consentRequest!;
      const method =
        init?.method ?? (input instanceof Request ? input.method : undefined);
      expect(method).toBe('PUT');
    });
  });
});
