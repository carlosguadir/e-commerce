import { Stack, Typography } from '@mui/material';

export default function OrdersPage() {
  return (
    <Stack spacing={2}>
      <Typography component="h1" variant="h4">
        Orders
      </Typography>
      <Typography color="text.secondary">
        Order history will appear here in a later increment.
      </Typography>
    </Stack>
  );
}
