import { Stack, Typography } from '@mui/material';

export default function NotFoundPage() {
  return (
    <Stack spacing={2}>
      <Typography component="h1" variant="h4">
        Page not found
      </Typography>
      <Typography color="text.secondary">
        The page you are looking for does not exist.
      </Typography>
    </Stack>
  );
}
