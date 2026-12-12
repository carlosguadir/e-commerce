import {
  fetchBaseQuery,
  type BaseQueryFn,
  type FetchArgs,
  type FetchBaseQueryError,
} from '@reduxjs/toolkit/query/react';
import type { RootState } from '../../app/store';
import { clearCredentials, setCredentials } from '../../features/auth/authSlice';
import type { AuthResponse } from './types';

function newCorrelationId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

const apiBaseUrl =
  typeof window !== 'undefined'
    ? new URL('/api', window.location.origin).toString()
    : '/api';

const rawBaseQuery = fetchBaseQuery({
  baseUrl: apiBaseUrl,
  credentials: 'include',
  prepareHeaders: (headers, { getState }) => {
    const token = (getState() as RootState).auth.accessToken;
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }
    headers.set('X-Correlation-Id', newCorrelationId());
    return headers;
  },
});

function isUnauthorized(error: FetchBaseQueryError | undefined): boolean {
  return Boolean(error && 'status' in error && error.status === 401);
}

function isAuthEndpoint(args: string | FetchArgs): boolean {
  const url = typeof args === 'string' ? args : args.url;
  return ['/auth/login', '/auth/register', '/auth/refresh'].some((path) => url.includes(path));
}

let refreshInFlight: Promise<boolean> | null = null;

export const baseQueryWithReauth: BaseQueryFn<
  string | FetchArgs,
  unknown,
  FetchBaseQueryError
> = async (args, api, extraOptions) => {
  let result = await rawBaseQuery(args, api, extraOptions);

  if (isUnauthorized(result.error) && !isAuthEndpoint(args)) {
    if (!refreshInFlight) {
      refreshInFlight = (async () => {
        const refreshResult = await rawBaseQuery(
          { url: '/auth/refresh', method: 'POST' },
          api,
          extraOptions,
        );
        if (refreshResult.data) {
          const auth = refreshResult.data as AuthResponse;
          api.dispatch(setCredentials({ accessToken: auth.accessToken, user: auth.user }));
          return true;
        }
        api.dispatch(clearCredentials());
        return false;
      })().finally(() => {
        refreshInFlight = null;
      });
    }

    const refreshed = await refreshInFlight;
    if (refreshed) {
      result = await rawBaseQuery(args, api, extraOptions);
    }
  }

  return result;
};
