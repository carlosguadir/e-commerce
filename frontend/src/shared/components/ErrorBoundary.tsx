import { Alert, Box, Button, Stack, Typography } from '@mui/material';
import { Component, type ErrorInfo, type ReactNode } from 'react';

interface ErrorBoundaryProps {
  children: ReactNode;
}

interface ErrorBoundaryState {
  hasError: boolean;
}

export default class ErrorBoundary extends Component<
  ErrorBoundaryProps,
  ErrorBoundaryState
> {
  state: ErrorBoundaryState = { hasError: false };

  static getDerivedStateFromError(): ErrorBoundaryState {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo): void {
    console.error('Unhandled UI error', error, info);
  }

  render(): ReactNode {
    if (this.state.hasError) {
      return (
        <Box sx={{ p: 4, maxWidth: 640, mx: 'auto' }}>
          <Alert severity="error">
            <Stack spacing={2} alignItems="flex-start">
              <Typography component="h1" variant="h5">
                Something went wrong
              </Typography>
              <Typography>
                The page could not be rendered. Reload to try again.
              </Typography>
              <Button
                variant="contained"
                onClick={() => window.location.reload()}
              >
                Reload page
              </Button>
            </Stack>
          </Alert>
        </Box>
      );
    }
    return this.props.children;
  }
}
