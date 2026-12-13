import { useEffect } from 'react';
import { useAppSelector } from '../../app/hooks';
import { disableAnalytics, enableAnalytics } from './analytics';

/**
 * Keeps the analytics SDK in sync with the session and privacy consent.
 * Users without consent (and anonymous visitors) never initialize Mixpanel.
 */
export default function AnalyticsSync() {
  const status = useAppSelector((state) => state.auth.status);
  const userId = useAppSelector((state) => state.auth.user?.id);
  const privacyConsent = useAppSelector(
    (state) => state.auth.user?.privacyConsent,
  );

  useEffect(() => {
    if (status === 'authenticated' && userId != null && privacyConsent) {
      enableAnalytics(userId);
    } else {
      disableAnalytics();
    }
  }, [status, userId, privacyConsent]);

  return null;
}
