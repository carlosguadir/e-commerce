import { zodResolver } from '@hookform/resolvers/zod';
import { Button, Paper, Stack, TextField, Typography } from '@mui/material';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router-dom';
import { useAppDispatch } from '../app/hooks';
import ErrorState from '../shared/components/ErrorState';
import { useChangePasswordMutation } from '../features/auth/authApi';
import {
  changePasswordSchema,
  type ChangePasswordValues,
} from '../features/auth/authSchemas';
import { clearCredentials } from '../features/auth/authSlice';

export default function ChangePasswordPage() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const [changePassword, { isLoading }] = useChangePasswordMutation();
  const [apiError, setApiError] = useState<unknown>(null);

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<ChangePasswordValues>({
    resolver: zodResolver(changePasswordSchema),
    defaultValues: {
      currentPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
  });

  const onSubmit = handleSubmit(async (values) => {
    setApiError(null);
    try {
      await changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      }).unwrap();
      dispatch(clearCredentials());
      navigate('/login', { replace: true });
    } catch (error) {
      setApiError(error);
    }
  });

  return (
    <Paper sx={{ p: 4, maxWidth: 460, mx: 'auto' }}>
      <Stack
        component="form"
        aria-label="Change password form"
        data-testid="change-password-form"
        spacing={2}
        onSubmit={onSubmit}
        noValidate
      >
        <Typography component="h1" variant="h5">
          Change password
        </Typography>
        <Typography color="text.secondary">
          Set a new password before continuing.
        </Typography>
        <ErrorState error={apiError} />
        <TextField
          label="Current password"
          type="password"
          autoComplete="current-password"
          fullWidth
          {...register('currentPassword')}
          error={Boolean(errors.currentPassword)}
          helperText={errors.currentPassword?.message}
        />
        <TextField
          label="New password"
          type="password"
          autoComplete="new-password"
          fullWidth
          {...register('newPassword')}
          error={Boolean(errors.newPassword)}
          helperText={errors.newPassword?.message}
        />
        <TextField
          label="Confirm new password"
          type="password"
          autoComplete="new-password"
          fullWidth
          {...register('confirmPassword')}
          error={Boolean(errors.confirmPassword)}
          helperText={errors.confirmPassword?.message}
        />
        <Button type="submit" variant="contained" disabled={isLoading}>
          {isLoading ? 'Updating…' : 'Update password'}
        </Button>
      </Stack>
    </Paper>
  );
}
