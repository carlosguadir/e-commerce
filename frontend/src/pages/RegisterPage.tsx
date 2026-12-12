import { Paper } from '@mui/material';
import { Navigate } from 'react-router-dom';
import { useAppSelector } from '../app/hooks';
import RegisterForm from '../features/auth/RegisterForm';

export default function RegisterPage() {
  const status = useAppSelector((state) => state.auth.status);
  if (status === 'authenticated') {
    return <Navigate to="/" replace />;
  }
  return (
    <Paper sx={{ p: 4, maxWidth: 480, mx: 'auto' }}>
      <RegisterForm />
    </Paper>
  );
}
