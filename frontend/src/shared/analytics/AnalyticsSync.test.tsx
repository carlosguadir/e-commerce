import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { User } from '../../shared/api/types';
import { renderWithProviders } from '../../test/renderWithProviders';
import AnalyticsSync from './AnalyticsSync';
import { disableAnalytics, enableAnalytics } from './analytics';

vi.mock('./analytics', () => ({
  enableAnalytics: vi.fn(),
  disableAnalytics: vi.fn(),
}));

const user: User = {
  id: 7,
  name: 'Ada Lovelace',
  email: 'ada@example.com',
  role: 'USER',
  mustChangePassword: false,
  privacyConsent: true,
};

describe('AnalyticsSync', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('enables analytics for a consented authenticated user', () => {
    renderWithProviders(<AnalyticsSync />, {
      auth: { status: 'authenticated', accessToken: 'token', user },
    });

    expect(enableAnalytics).toHaveBeenCalledWith(7);
    expect(disableAnalytics).not.toHaveBeenCalled();
  });

  it('disables analytics when consent is withdrawn', () => {
    renderWithProviders(<AnalyticsSync />, {
      auth: {
        status: 'authenticated',
        accessToken: 'token',
        user: { ...user, privacyConsent: false },
      },
    });

    expect(disableAnalytics).toHaveBeenCalled();
    expect(enableAnalytics).not.toHaveBeenCalled();
  });

  it('disables analytics for anonymous visitors', () => {
    renderWithProviders(<AnalyticsSync />, {
      auth: { status: 'unauthenticated' },
    });

    expect(disableAnalytics).toHaveBeenCalled();
    expect(enableAnalytics).not.toHaveBeenCalled();
  });
});
