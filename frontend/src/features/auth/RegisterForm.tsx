import { zodResolver } from '@hookform/resolvers/zod';
import {
  Button,
  Checkbox,
  FormControl,
  FormControlLabel,
  FormHelperText,
  Link,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router-dom';
import { useAppDispatch } from '../../app/hooks';
import ErrorState from '../../shared/components/ErrorState';
import { useRegisterMutation } from './authApi';
import { registerSchema, type RegisterValues } from './authSchemas';
import { setCredentials } from './authSlice';
import { safeReturnTo } from './returnTo';

export default function RegisterForm() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [registerUser, { isLoading }] = useRegisterMutation();
  const [apiError, setApiError] = useState<unknown>(null);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<RegisterValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      name: '',
      email: '',
      password: '',
      confirmPassword: '',
      acceptedPrivacyPolicy: false,
    },
  });

  const onSubmit = handleSubmit(async (values) => {
    setApiError(null);
    try {
      const auth = await registerUser({
        name: values.name,
        email: values.email,
        password: values.password,
        acceptedPrivacyPolicy: values.acceptedPrivacyPolicy,
      }).unwrap();
      dispatch(setCredentials({ accessToken: auth.accessToken, user: auth.user }));
      navigate(safeReturnTo(searchParams.get('returnTo')), { replace: true });
    } catch (error) {
      setApiError(error);
    }
  });

  return (
    <Stack
      component="form"
      aria-label="Create account form"
      data-testid="register-form"
      spacing={2}
      onSubmit={onSubmit}
      noValidate
    >
      <Typography component="h1" variant="h5">
        Create account
      </Typography>
      <ErrorState error={apiError} />
      <TextField
        label="Name"
        autoComplete="name"
        fullWidth
        {...register('name')}
        error={Boolean(errors.name)}
        helperText={errors.name?.message}
      />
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
        autoComplete="new-password"
        fullWidth
        {...register('password')}
        error={Boolean(errors.password)}
        helperText={errors.password?.message}
      />
      <TextField
        label="Confirm password"
        type="password"
        autoComplete="new-password"
        fullWidth
        {...register('confirmPassword')}
        error={Boolean(errors.confirmPassword)}
        helperText={errors.confirmPassword?.message}
      />
      <FormControl error={Boolean(errors.acceptedPrivacyPolicy)}>
        <FormControlLabel
          control={<Checkbox {...register('acceptedPrivacyPolicy')} />}
          label={
            <>
              I accept the{' '}
              <Link component={RouterLink} to="/privacy-policy" underline="hover">
                privacy policy
              </Link>
            </>
          }
        />
        {errors.acceptedPrivacyPolicy && (
          <FormHelperText>{errors.acceptedPrivacyPolicy.message}</FormHelperText>
        )}
      </FormControl>
      <Button type="submit" variant="contained" disabled={isLoading}>
        {isLoading ? 'Creating account…' : 'Create account'}
      </Button>
      <Button type="button" onClick={() => navigate('/login')}>
        Already have an account? Sign in
      </Button>
    </Stack>
  );
}
