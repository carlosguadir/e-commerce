import { Button, Paper, Stack, Typography } from '@mui/material';
import { useNavigate } from 'react-router-dom';
import { useAppSelector } from '../app/hooks';

export default function HomePage() {
  const { status, user } = useAppSelector((state) => state.auth);
  const navigate = useNavigate();

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h3">
        Blossom Shop
      </Typography>
      <Typography color="text.secondary">
        Frontend and authentication are running.
      </Typography>
      <Button
        variant="outlined"
        sx={{ alignSelf: 'flex-start' }}
        onClick={() => navigate('/products')}
      >
        Browse products
      </Button>
      {status === 'authenticated' && user ? (
        <Paper sx={{ p: 3 }}>
          <Typography>
            Signed in as {user.name} ({user.email}).
          </Typography>
          <Button sx={{ mt: 2 }} variant="contained" onClick={() => navigate('/orders')}>
            View orders
          </Button>
        </Paper>
      ) : (
        <Paper sx={{ p: 3 }}>
          <Typography>Sign in to place and review orders.</Typography>
          <Stack direction="row" spacing={2} sx={{ mt: 2 }}>
            <Button variant="contained" onClick={() => navigate('/login')}>
              Sign in
            </Button>
            <Button onClick={() => navigate('/register')}>Create account</Button>
          </Stack>
        </Paper>
      )}
    </Stack>
  );
}
