import { Container, Stack, Typography } from '@mui/material';

export default function App() {
  return (
    <Container maxWidth="md" sx={{ py: 8 }}>
      <Stack spacing={2}>
        <Typography component="h1" variant="h3">
          Blossom Shop
        </Typography>
        <Typography color="text.secondary">
          Frontend shell is running.
        </Typography>
      </Stack>
    </Container>
  );
}
