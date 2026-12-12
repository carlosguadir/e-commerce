import {
  Button,
  Chip,
  Divider,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAppDispatch, useAppSelector } from '../app/hooks';
import { useUpdatePrivacyConsentMutation } from '../features/auth/authApi';
import { updateUser } from '../features/auth/authSlice';
import ErrorState from '../shared/components/ErrorState';

export default function AccountPage() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const user = useAppSelector((state) => state.auth.user);
  const [updatePrivacyConsent, { isLoading }] =
    useUpdatePrivacyConsentMutation();
  const [error, setError] = useState<unknown>(null);

  if (!user) {
    return null;
  }

  const toggleConsent = async () => {
    setError(null);
    try {
      const updated = await updatePrivacyConsent({
        accepted: !user.privacyConsent,
      }).unwrap();
      dispatch(updateUser(updated));
    } catch (failure) {
      setError(failure);
    }
  };

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h4">
        Account
      </Typography>

      <Paper sx={{ p: 3 }}>
        <Stack spacing={2}>
          <Stack spacing={0.5}>
            <Typography variant="h6">{user.name}</Typography>
            <Typography color="text.secondary">{user.email}</Typography>
            <Chip
              size="small"
              label={user.role}
              sx={{ alignSelf: 'flex-start' }}
            />
          </Stack>
          <Divider />
          <Button
            variant="outlined"
            sx={{ alignSelf: 'flex-start' }}
            onClick={() => navigate('/change-password')}
          >
            Change password
          </Button>
        </Stack>
      </Paper>

      <Paper sx={{ p: 3 }} data-testid="privacy-consent">
        <Stack spacing={2} alignItems="flex-start">
          <Typography component="h2" variant="h6">
            Privacy consent
          </Typography>
          <Typography color="text.secondary">
            You can withdraw your consent to the privacy policy at any time.
            Withdrawal is recorded immediately.
          </Typography>
          <Chip
            label={user.privacyConsent ? 'Accepted' : 'Not accepted'}
            color={user.privacyConsent ? 'success' : 'default'}
          />
          <ErrorState error={error} />
          <Button
            variant={user.privacyConsent ? 'outlined' : 'contained'}
            color={user.privacyConsent ? 'error' : 'primary'}
            disabled={isLoading}
            onClick={toggleConsent}
          >
            {isLoading
              ? 'Saving…'
              : user.privacyConsent
                ? 'Revoke consent'
                : 'Accept privacy policy'}
          </Button>
        </Stack>
      </Paper>
    </Stack>
  );
}
