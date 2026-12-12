import { Paper } from '@mui/material';
import { Navigate } from 'react-router-dom';
import { useAppSelector } from '../app/hooks';
import LoginForm from '../features/auth/LoginForm';

export default function LoginPage() {
  const status = useAppSelector((state) => state.auth.status);
  const user = useAppSelector((state) => state.auth.user);
  if (status === 'authenticated') {
    return (
      <Navigate to={user?.mustChangePassword ? '/change-password' : '/'} replace />
    );
  }
  return (
    <Paper sx={{ p: 4, maxWidth: 460, mx: 'auto' }}>
      <LoginForm />
    </Paper>
  );
}
