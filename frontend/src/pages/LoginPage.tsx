import { Paper } from '@mui/material';
import { Navigate } from 'react-router-dom';
import { useAppSelector } from '../app/hooks';
import LoginForm from '../features/auth/LoginForm';

export default function LoginPage() {
  const status = useAppSelector((state) => state.auth.status);
  if (status === 'authenticated') {
    return <Navigate to="/" replace />;
  }
  return (
    <Paper sx={{ p: 4, maxWidth: 460, mx: 'auto' }}>
      <LoginForm />
    </Paper>
  );
}
