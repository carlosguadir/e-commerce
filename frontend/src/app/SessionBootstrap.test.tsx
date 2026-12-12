import { render, screen } from '@testing-library/react';
import { Provider } from 'react-redux';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { createTestStore } from '../test/renderWithProviders';
import SessionBootstrap from './SessionBootstrap';

const authResponse = {
  accessToken: 'access-token',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: {
    id: 1,
    name: 'Ada Lovelace',
    email: 'ada@example.com',
    role: 'USER',
    mustChangePassword: false,
    privacyConsent: false,
  },
};

function renderBootstrap(store = createTestStore()) {
  render(
    <Provider store={store}>
      <SessionBootstrap>
        <div>app content</div>
      </SessionBootstrap>
    </Provider>,
  );
  return store;
}

describe('SessionBootstrap', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('restores the session from the refresh cookie', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(JSON.stringify(authResponse), {
          status: 200,
          headers: { 'Content-Type': 'application/json' },
        }),
      ),
    );
    const store = renderBootstrap();

    expect(screen.getByText('Restoring session…')).toBeInTheDocument();
    expect(await screen.findByText('app content')).toBeInTheDocument();
    expect(store.getState().auth.status).toBe('authenticated');
    expect(store.getState().auth.accessToken).toBe('access-token');
  });

  it('falls back to unauthenticated when refresh fails', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            title: 'Invalid refresh token',
            status: 401,
            code: 'INVALID_REFRESH_TOKEN',
            correlationId: 'ref-12345678',
          }),
          {
            status: 401,
            headers: { 'Content-Type': 'application/problem+json' },
          },
        ),
      ),
    );
    const store = renderBootstrap();

    expect(await screen.findByText('app content')).toBeInTheDocument();
    expect(store.getState().auth.status).toBe('unauthenticated');
  });
});
