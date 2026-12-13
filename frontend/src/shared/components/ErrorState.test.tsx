import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import ErrorState from './ErrorState';

describe('ErrorState', () => {
  it('renders nothing when there is no error', () => {
    render(<ErrorState error={null} />);

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(screen.queryByText('Something went wrong')).not.toBeInTheDocument();
  });

  it('renders the problem detail without the correlation reference', () => {
    render(
      <ErrorState
        error={{
          data: {
            status: 401,
            title: 'Invalid credentials',
            detail: 'Invalid email or password',
            code: 'INVALID_CREDENTIALS',
            correlationId: 'corr-12345678',
          },
        }}
      />,
    );

    expect(screen.getByText('Invalid email or password')).toBeInTheDocument();
    expect(screen.queryByText('corr-12345678')).not.toBeInTheDocument();
    expect(screen.queryByText(/Reference/)).not.toBeInTheDocument();
  });
});
