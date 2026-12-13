import mixpanel from 'mixpanel-browser';
import type { AnalyticsEvent } from './events';

function isConfigured(): boolean {
  const token = import.meta.env.VITE_MIXPANEL_TOKEN;
  return (
    import.meta.env.VITE_ANALYTICS_ENABLED === 'true' &&
    typeof token === 'string' &&
    token.length > 0
  );
}

const state = {
  initialized: false,
  consentGranted: false,
};

/**
 * Starts the SDK only after the signed-in user granted privacy consent.
 * Call this from a single place that observes auth/consent state.
 */
export function enableAnalytics(userId: number): void {
  if (!isConfigured() || state.consentGranted) {
    return;
  }
  if (!state.initialized) {
    mixpanel.init(import.meta.env.VITE_MIXPANEL_TOKEN as string, {
      track_pageview: false,
      persistence: 'localStorage',
      ignore_dnt: false,
      batch_requests: false,
    });
    state.initialized = true;
  }
  mixpanel.opt_in_tracking();
  mixpanel.identify(String(userId));
  state.consentGranted = true;
}

/** Stops tracking and clears the local distinct id when consent is withdrawn. */
export function disableAnalytics(): void {
  if (!state.consentGranted) {
    return;
  }
  state.consentGranted = false;
  if (state.initialized) {
    mixpanel.opt_out_tracking();
    mixpanel.reset();
  }
}

/** No-op unless analytics is configured and the user granted consent. */
export function track(event: AnalyticsEvent): void {
  if (!state.initialized || !state.consentGranted || !isConfigured()) {
    return;
  }
  mixpanel.track(event.name, event.properties);
}
