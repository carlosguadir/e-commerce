import { Alert, Box, Button, Stack, Typography } from '@mui/material';
import { errorMessage } from '../utils/errorMapper';

interface ErrorStateProps {
  error: unknown;
  onRetry?: () => void;
}

export default function ErrorState({ error, onRetry }: ErrorStateProps) {
  if (error == null) {
    return null;
  }

  return (
    <Alert severity="error">
      <Stack spacing={1}>
        <Typography>{errorMessage(error)}</Typography>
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
