import { Alert, Box, Button, Stack, Typography } from '@mui/material';
import { useState } from 'react';
import { errorMessage, errorReference } from '../utils/errorMapper';

interface ErrorStateProps {
  error: unknown;
  onRetry?: () => void;
}

export default function ErrorState({ error, onRetry }: ErrorStateProps) {
  const [copied, setCopied] = useState(false);
  if (error == null) {
    return null;
  }
  const message = errorMessage(error);
  const reference = errorReference(error);

  const copyReference = async () => {
    if (!reference) {
      return;
    }
    try {
      await navigator.clipboard.writeText(reference);
      setCopied(true);
    } catch {
      // Clipboard access can be denied; the reference is still visible.
    }
  };

  return (
    <Alert severity="error">
      <Stack spacing={1}>
        <Typography>{message}</Typography>
        {reference && (
          <Box>
            <Typography variant="body2" component="span">
              Reference: <code>{reference}</code>
            </Typography>
            <Button size="small" onClick={copyReference}>
              {copied ? 'Copied' : 'Copy'}
            </Button>
          </Box>
        )}
        {onRetry && (
          <Box>
            <Button size="small" onClick={onRetry}>
              Retry
            </Button>
          </Box>
        )}
      </Stack>
    </Alert>
  );
}
