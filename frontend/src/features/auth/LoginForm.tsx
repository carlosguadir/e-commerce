import { zodResolver } from '@hookform/resolvers/zod';
import { Button, Stack, TextField, Typography } from '@mui/material';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAppDispatch } from '../../app/hooks';
import ErrorState from '../../shared/components/ErrorState';
import { useLoginMutation } from './authApi';
import { loginSchema, type LoginValues } from './authSchemas';
import { setCredentials } from './authSlice';
import { safeReturnTo } from './returnTo';

export default function LoginForm() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [login, { isLoading }] = useLoginMutation();
  const [apiError, setApiError] = useState<unknown>(null);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
  });

  const onSubmit = handleSubmit(async (values) => {
    setApiError(null);
    try {
      const auth = await login(values).unwrap();
      dispatch(setCredentials({ accessToken: auth.accessToken, user: auth.user }));
      if (auth.user.mustChangePassword) {
        navigate('/change-password', { replace: true });
      } else {
        navigate(safeReturnTo(searchParams.get('returnTo')), { replace: true });
      }
    } catch (error) {
      setApiError(error);
    }
  });

  return (
    <Stack
      component="form"
      aria-label="Sign in form"
      data-testid="login-form"
      spacing={2}
      onSubmit={onSubmit}
      noValidate
    >
      <Typography component="h1" variant="h5">
        Sign in
      </Typography>
      <ErrorState error={apiError} />
      <TextField
        label="Email"
        type="email"
        autoComplete="email"
        fullWidth
        {...register('email')}
        error={Boolean(errors.email)}
        helperText={errors.email?.message}
      />
      <TextField
        label="Password"
        type="password"
        autoComplete="current-password"
        fullWidth
        {...register('password')}
        error={Boolean(errors.password)}
        helperText={errors.password?.message}
      />
      <Button type="submit" variant="contained" disabled={isLoading}>
        {isLoading ? 'Signing in…' : 'Sign in'}
      </Button>
      <Button type="button" onClick={() => navigate('/register')}>
        Create an account
      </Button>
    </Stack>
  );
}
