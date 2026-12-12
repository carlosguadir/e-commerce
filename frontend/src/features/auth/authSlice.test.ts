import { describe, expect, it } from 'vitest';
import authReducer, {
  clearCredentials,
  initialAuthState,
  setCredentials,
  startBootstrap,
} from './authSlice';

const user = {
  id: 1,
  name: 'Ada Lovelace',
  email: 'ada@example.com',
  role: 'USER' as const,
  mustChangePassword: false,
    privacyConsent: false,
};

describe('authSlice', () => {
  it('marks the session as bootstrapping', () => {
    const state = authReducer(initialAuthState, startBootstrap());
    expect(state.status).toBe('bootstrapping');
  });

  it('stores credentials in memory', () => {
    const state = authReducer(
      initialAuthState,
      setCredentials({ accessToken: 'token', user }),
    );
    expect(state.status).toBe('authenticated');
    expect(state.accessToken).toBe('token');
    expect(state.user).toEqual(user);
  });

  it('clears credentials', () => {
    const authenticated = authReducer(
      initialAuthState,
      setCredentials({ accessToken: 'token', user }),
    );
    const state = authReducer(authenticated, clearCredentials());
    expect(state.status).toBe('unauthenticated');
    expect(state.accessToken).toBeNull();
    expect(state.user).toBeNull();
  });
});
