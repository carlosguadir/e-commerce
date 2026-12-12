import { useEffect, useRef, type ReactNode } from 'react';
import { useRefreshMutation } from '../features/auth/authApi';
import {
  clearCredentials,
  setCredentials,
  startBootstrap,
} from '../features/auth/authSlice';
import PageLoader from '../shared/components/PageLoader';
import { useAppDispatch, useAppSelector } from './hooks';

export default function SessionBootstrap({ children }: { children: ReactNode }) {
  const dispatch = useAppDispatch();
  const status = useAppSelector((state) => state.auth.status);
  const [refresh] = useRefreshMutation();
  const started = useRef(false);

  useEffect(() => {
    if (started.current || status !== 'idle') {
      return;
    }
    started.current = true;
    dispatch(startBootstrap());
    refresh()
      .unwrap()
      .then((auth) =>
        dispatch(
          setCredentials({ accessToken: auth.accessToken, user: auth.user }),
        ),
      )
      .catch(() => dispatch(clearCredentials()));
  }, [dispatch, refresh, status]);

  if (status === 'idle' || status === 'bootstrapping') {
    return <PageLoader label="Restoring session…" />;
  }
  return <>{children}</>;
}
