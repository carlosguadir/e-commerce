import { act, render, screen } from '@testing-library/react';
import { createRef, type ErrorInfo } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import ErrorBoundary from './ErrorBoundary';

describe('ErrorBoundary', () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders the fallback once an error has been captured', () => {
    const boundary = createRef<ErrorBoundary>();
    render(
      <ErrorBoundary ref={boundary}>
        <div>Healthy content</div>
      </ErrorBoundary>,
    );
    expect(screen.getByText('Healthy content')).toBeInTheDocument();

    act(() => boundary.current!.setState({ hasError: true }));

    expect(
      screen.getByRole('heading', { name: 'Something went wrong' }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole('button', { name: 'Reload page' }),
    ).toBeInTheDocument();
  });

  it('derives error state and logs the captured error', () => {
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => undefined);
    expect(ErrorBoundary.getDerivedStateFromError()).toEqual({ hasError: true });

    const boundary = createRef<ErrorBoundary>();
    render(
      <ErrorBoundary ref={boundary}>
        <div>Healthy content</div>
      </ErrorBoundary>,
    );
    boundary.current!.componentDidCatch(new Error('boom'), {
      componentStack: 'stack',
    } as ErrorInfo);

    expect(errorSpy).toHaveBeenCalled();
  });
});
